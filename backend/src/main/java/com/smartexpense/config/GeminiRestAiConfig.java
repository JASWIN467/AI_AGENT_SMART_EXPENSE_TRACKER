package com.smartexpense.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.model.function.FunctionCallback;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Fallback ChatModel and EmbeddingModel using Google Gemini REST API
 * when no Spring AI ChatModel/EmbeddingModel starter bean is present.
 */
@Configuration
@Slf4j
public class GeminiRestAiConfig {

    private static final int MAX_TOOL_ROUNDS = 6;
    private static final int EMBEDDING_DIMENSIONS = 768;

    @Value("${spring.ai.google.genai.api-key:}")
    private String apiKey;

    @Value("${spring.ai.google.genai.chat.options.model:gemini-1.5-flash}")
    private String chatModelName;

    @Value("${spring.ai.google.genai.embedding.options.model:text-embedding-004}")
    private String embeddingModelName;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Bean
    @ConditionalOnMissingBean(ChatModel.class)
    public ChatModel geminiRestChatModel() {
        return new ChatModel() {
            @Override
            public ChatOptions getDefaultOptions() {
                return ToolCallingChatOptions.builder().build();
            }

            @Override
            public ChatResponse call(Prompt prompt) {
                if (isMissingApiKey()) {
                    return textResponse("GEMINI_API_KEY is not configured in .env. Please set a valid Gemini API key and restart the backend.");
                }
                try {
                    return executeWithTools(prompt);
                } catch (Exception e) {
                    log.error("Gemini REST call failed: {}", e.getMessage(), e);
                    return textResponse("I encountered an error communicating with Gemini: " + e.getMessage());
                }
            }
        };
    }

    @Bean
    @ConditionalOnMissingBean(EmbeddingModel.class)
    public EmbeddingModel geminiRestEmbeddingModel() {
        return new EmbeddingModel() {
            @Override
            public EmbeddingResponse call(EmbeddingRequest request) {
                List<Embedding> embeddings = new ArrayList<>();
                List<String> inputs = request.getInstructions();
                for (int i = 0; i < inputs.size(); i++) {
                    embeddings.add(new Embedding(embedText(inputs.get(i)), i));
                }
                return new EmbeddingResponse(embeddings);
            }

            @Override
            public float[] embed(Document document) {
                return embedText(document.getText());
            }
        };
    }

    private ChatResponse executeWithTools(Prompt prompt) throws Exception {
        ObjectNode root = objectMapper.createObjectNode();
        ArrayNode contents = objectMapper.createArrayNode();

        StringBuilder systemText = new StringBuilder();
        for (Message msg : prompt.getInstructions()) {
            if (msg.getMessageType() == MessageType.SYSTEM) {
                if (!systemText.isEmpty()) systemText.append("\n");
                systemText.append(msg.getText());
            } else {
                ObjectNode content = objectMapper.createObjectNode();
                content.put("role", msg.getMessageType() == MessageType.ASSISTANT ? "model" : "user");
                ArrayNode parts = objectMapper.createArrayNode();
                parts.add(objectMapper.createObjectNode().put("text", msg.getText()));
                content.set("parts", parts);
                contents.add(content);
            }
        }

        if (!systemText.isEmpty()) {
            ObjectNode sys = objectMapper.createObjectNode();
            ArrayNode sysParts = objectMapper.createArrayNode();
            sysParts.add(objectMapper.createObjectNode().put("text", systemText.toString()));
            sys.set("parts", sysParts);
            root.set("systemInstruction", sys);
        }

        Map<String, FunctionCallback> callbackMap = new LinkedHashMap<>();
        if (prompt.getOptions() instanceof ToolCallingChatOptions toolOptions && toolOptions.getToolCallbacks() != null) {
            ArrayNode declarations = objectMapper.createArrayNode();
            for (FunctionCallback cb : toolOptions.getToolCallbacks()) {
                callbackMap.put(cb.getName(), cb);
                ObjectNode decl = objectMapper.createObjectNode();
                decl.put("name", cb.getName());
                decl.put("description", cb.getDescription() != null ? cb.getDescription() : cb.getName());
                if (cb.getInputTypeSchema() != null && !cb.getInputTypeSchema().isBlank()) {
                    JsonNode schema = objectMapper.readTree(cb.getInputTypeSchema());
                    decl.set("parameters", sanitizeSchema(schema));
                }
                declarations.add(decl);
            }
            if (!declarations.isEmpty()) {
                ObjectNode toolObj = objectMapper.createObjectNode();
                toolObj.set("functionDeclarations", declarations);
                ArrayNode toolsArr = objectMapper.createArrayNode();
                toolsArr.add(toolObj);
                root.set("tools", toolsArr);
                log.info("Gemini tools payload: {}", toolsArr);
            }
        }

        root.set("contents", contents);

        for (int round = 0; round < MAX_TOOL_ROUNDS; round++) {
            JsonNode responseJson = postGemini("models/" + chatModelName + ":generateContent", root);
            log.info("Gemini round {} response: {}", round, responseJson);
            JsonNode candidateContent = responseJson.path("candidates").path(0).path("content");
            JsonNode parts = candidateContent.path("parts");

            List<JsonNode> functionCalls = new ArrayList<>();
            StringBuilder textOut = new StringBuilder();
            for (JsonNode part : parts) {
                if (part.has("functionCall")) {
                    functionCalls.add(part.get("functionCall"));
                } else if (part.has("text")) {
                    textOut.append(part.get("text").asText());
                }
            }

            if (functionCalls.isEmpty() || callbackMap.isEmpty()) {
                String finalText = textOut.toString().trim();
                return textResponse(finalText.isEmpty() ? "Information not found." : finalText);
            }

            contents.add(candidateContent);
            ObjectNode functionResponseTurn = objectMapper.createObjectNode();
            functionResponseTurn.put("role", "user");
            ArrayNode responseParts = objectMapper.createArrayNode();

            for (JsonNode fc : functionCalls) {
                String fnName = fc.path("name").asText();
                String argsJson = fc.has("args") ? objectMapper.writeValueAsString(fc.get("args")) : "{}";
                FunctionCallback cb = callbackMap.get(fnName);
                String resultStr;
                if (cb == null) {
                    resultStr = "{\"error\":\"Unknown tool: " + fnName + "\"}";
                } else {
                    try {
                        resultStr = cb.call(argsJson);
                    } catch (Exception ex) {
                        resultStr = "{\"error\":\"" + ex.getMessage().replace("\"", "'") + "\"}";
                    }
                }

                ObjectNode respPart = objectMapper.createObjectNode();
                ObjectNode fnResp = objectMapper.createObjectNode();
                fnResp.put("name", fnName);
                ObjectNode payload = objectMapper.createObjectNode();
                payload.put("result", resultStr);
                fnResp.set("response", payload);
                respPart.set("functionResponse", fnResp);
                responseParts.add(respPart);
            }

            functionResponseTurn.set("parts", responseParts);
            contents.add(functionResponseTurn);
        }

        return textResponse("Reached maximum tool execution steps. Please try a more specific request.");
    }

    private JsonNode sanitizeSchema(JsonNode node) {
        if (!node.isObject()) return node;
        ObjectNode obj = ((ObjectNode) node).deepCopy();
        obj.remove("$schema");
        obj.remove("additionalProperties");
        obj.remove("title");
        obj.remove("default");
        if (obj.has("type") && obj.get("type").isArray()) {
            for (JsonNode t : obj.get("type")) {
                if (!"null".equals(t.asText())) {
                    obj.put("type", t.asText());
                    break;
                }
            }
        }
        if (obj.has("properties") && obj.get("properties").isObject()) {
            ObjectNode props = (ObjectNode) obj.get("properties");
            props.fieldNames().forEachRemaining(k -> props.set(k, sanitizeSchema(props.get(k))));
        }
        if (obj.has("items")) {
            obj.set("items", sanitizeSchema(obj.get("items")));
        }
        return obj;
    }

    private float[] embedText(String text) {
        if (isMissingApiKey()) {
            return fallbackVector(text);
        }
        try {
            ObjectNode body = objectMapper.createObjectNode();
            ObjectNode content = objectMapper.createObjectNode();
            ArrayNode parts = objectMapper.createArrayNode();
            parts.add(objectMapper.createObjectNode().put("text", text));
            content.set("parts", parts);
            body.set("content", content);

            JsonNode res = postGemini("models/" + embeddingModelName + ":embedContent", body);
            JsonNode values = res.path("embedding").path("values");
            if (values.isArray() && values.size() > 0) {
                float[] vec = new float[values.size()];
                for (int i = 0; i < values.size(); i++) {
                    vec[i] = (float) values.get(i).asDouble();
                }
                return vec;
            }
        } catch (Exception e) {
            log.warn("Gemini embedding fallback used: {}", e.getMessage());
        }
        return fallbackVector(text);
    }

    private JsonNode postGemini(String path, ObjectNode body) throws Exception {
        String url = "https://generativelanguage.googleapis.com/v1beta/" + path + "?key=" + apiKey;
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() >= 400) {
            throw new IllegalStateException("Gemini API HTTP " + resp.statusCode() + ": " + resp.body());
        }
        return objectMapper.readTree(resp.body());
    }

    private boolean isMissingApiKey() {
        return apiKey == null || apiKey.isBlank() || apiKey.startsWith("your-");
    }

    private float[] fallbackVector(String text) {
        float[] vec = new float[EMBEDDING_DIMENSIONS];
        if (text != null) {
            int hash = text.hashCode();
            for (int i = 0; i < EMBEDDING_DIMENSIONS; i++) {
                vec[i] = ((hash >> (i % 24)) & 0xFF) / 255.0f;
            }
        }
        return vec;
    }

    private ChatResponse textResponse(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }
}

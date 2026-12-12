package com.smartexpense.controller;

import com.smartexpense.agent.AgentService;
import com.smartexpense.dto.Dtos.*;
import com.smartexpense.entity.ChatConversation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;

    @PostMapping("/chat")
    public ResponseEntity<ApiResponse<AgentChatResponse>> chat(
            @AuthenticationPrincipal UserDetails user,
            @Valid @RequestBody ChatRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(agentService.chat(user.getUsername(), request)));
    }

    @PostMapping("/confirm")
    public ResponseEntity<ApiResponse<AgentChatResponse>> confirm(
            @AuthenticationPrincipal UserDetails user,
            @Valid @RequestBody AgentConfirmRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(agentService.confirmAction(user.getUsername(), request)));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> history(
            @AuthenticationPrincipal UserDetails user) {
        List<ChatConversation> conversations = agentService.getHistory(user.getUsername());
        List<Map<String, Object>> result = conversations.stream().map(c -> Map.of(
                "id", (Object) c.getId(),
                "title", c.getTitle(),
                "createdAt", c.getCreatedAt(),
                "messages", c.getMessages().stream().map(m -> Map.of(
                        "id", (Object) m.getId(),
                        "role", m.getRole(),
                        "content", m.getContent(),
                        "sources", m.getSources() != null ? m.getSources() : "",
                        "createdAt", m.getCreatedAt()
                )).collect(Collectors.toList())
        )).collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.ok(result));
    }
}

package com.smartexpense.rag;

import com.smartexpense.entity.FinancialDocument;
import com.smartexpense.entity.User;
import com.smartexpense.exception.ResourceNotFoundException;
import com.smartexpense.repository.FinancialDocumentRepository;
import com.smartexpense.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentProcessingService {

    private final VectorStore vectorStore;
    private final FinancialDocumentRepository documentRepository;
    private final UserRepository userRepository;

    @Value("${app.upload.dir}")
    private String uploadDir;

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "application/pdf", "text/plain", "text/csv",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
    private static final long MAX_SIZE = 10 * 1024 * 1024;

    public FinancialDocument saveAndProcess(String email, MultipartFile file) throws IOException {
        validateFile(file);
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Path dir = Paths.get(uploadDir, String.valueOf(user.getId()));
        Files.createDirectories(dir);
        String fileName = UUID.randomUUID() + "_" + file.getOriginalFilename();
        Path filePath = dir.resolve(fileName);
        Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

        FinancialDocument doc = FinancialDocument.builder()
                .user(user)
                .fileName(file.getOriginalFilename())
                .fileType(file.getContentType())
                .fileSize(file.getSize())
                .filePath(filePath.toString())
                .status(FinancialDocument.ProcessingStatus.PENDING)
                .build();
        FinancialDocument saved = documentRepository.save(doc);
        processAsync(saved.getId());
        return saved;
    }

    @Async
    public void processAsync(Long documentId) {
        FinancialDocument doc = documentRepository.findById(documentId).orElse(null);
        if (doc == null) return;
        try {
            doc.setStatus(FinancialDocument.ProcessingStatus.PROCESSING);
            documentRepository.save(doc);

            List<Document> chunks = extractAndChunk(doc);
            vectorStore.add(chunks);

            doc.setStatus(FinancialDocument.ProcessingStatus.COMPLETED);
            doc.setChunkCount(chunks.size());
        } catch (Exception e) {
            log.error("Document processing failed for id={}", documentId, e);
            doc.setStatus(FinancialDocument.ProcessingStatus.FAILED);
            doc.setErrorMessage(e.getMessage());
        }
        documentRepository.save(doc);
    }

    private List<Document> extractAndChunk(FinancialDocument doc) throws IOException {
        String text = extractText(doc);
        TokenTextSplitter splitter = new TokenTextSplitter(512, 64, 5, 10000, true);
        Map<String, Object> metadata = Map.of(
                "documentId", doc.getId().toString(),
                "userId", doc.getUser().getId().toString(),
                "fileName", doc.getFileName(),
                "fileType", doc.getFileType()
        );
        List<Document> rawDocs = List.of(new Document(text, metadata));
        return splitter.apply(rawDocs);
    }

    private String extractText(FinancialDocument doc) throws IOException {
        String type = doc.getFileType();
        File file = new File(doc.getFilePath());
        if ("application/pdf".equals(type)) {
            PagePdfDocumentReader reader = new PagePdfDocumentReader(new FileSystemResource(file));
            return reader.get().stream().map(Document::getText).reduce("", (a, b) -> a + "\n" + b);
        } else if ("application/vnd.openxmlformats-officedocument.wordprocessingml.document".equals(type)) {
            try (XWPFDocument docx = new XWPFDocument(new FileInputStream(file))) {
                StringBuilder sb = new StringBuilder();
                docx.getParagraphs().forEach(p -> sb.append(p.getText()).append("\n"));
                return sb.toString();
            }
        } else {
            return Files.readString(file.toPath());
        }
    }

    public void deleteDocument(String email, Long documentId) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        FinancialDocument doc = documentRepository.findByIdAndUserId(documentId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));

        // Remove vectors with matching documentId metadata
        vectorStore.delete(List.of(documentId.toString()));

        try { Files.deleteIfExists(Paths.get(doc.getFilePath())); } catch (IOException ignored) {}
        documentRepository.delete(doc);
    }

    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) throw new IllegalArgumentException("File is empty");
        if (file.getSize() > MAX_SIZE) throw new IllegalArgumentException("File exceeds 10MB limit");
        if (!ALLOWED_TYPES.contains(file.getContentType()))
            throw new IllegalArgumentException("Unsupported file type: " + file.getContentType());
    }
}

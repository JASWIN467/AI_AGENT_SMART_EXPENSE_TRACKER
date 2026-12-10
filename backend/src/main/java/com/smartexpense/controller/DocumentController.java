package com.smartexpense.controller;

import com.smartexpense.dto.Dtos.*;
import com.smartexpense.entity.FinancialDocument;
import com.smartexpense.entity.User;
import com.smartexpense.exception.ResourceNotFoundException;
import com.smartexpense.rag.DocumentProcessingService;
import com.smartexpense.repository.FinancialDocumentRepository;
import com.smartexpense.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentProcessingService documentService;
    private final FinancialDocumentRepository documentRepository;
    private final UserRepository userRepository;

    @PostMapping("/upload")
    public ResponseEntity<ApiResponse<DocumentResponse>> upload(
            @AuthenticationPrincipal UserDetails user,
            @RequestParam("file") MultipartFile file) throws IOException {
        FinancialDocument doc = documentService.saveAndProcess(user.getUsername(), file);
        return ResponseEntity.ok(ApiResponse.ok(toDto(doc)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<DocumentResponse>>> getAll(
            @AuthenticationPrincipal UserDetails user) {
        User u = getUser(user.getUsername());
        List<DocumentResponse> docs = documentRepository
                .findByUserIdOrderByUploadedAtDesc(u.getId())
                .stream().map(this::toDto).toList();
        return ResponseEntity.ok(ApiResponse.ok(docs));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long id) {
        documentService.deleteDocument(user.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.ok("Document deleted", null));
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private DocumentResponse toDto(FinancialDocument doc) {
        DocumentResponse dto = new DocumentResponse();
        dto.setId(doc.getId());
        dto.setFileName(doc.getFileName());
        dto.setFileType(doc.getFileType());
        dto.setFileSize(doc.getFileSize());
        dto.setStatus(doc.getStatus().name());
        dto.setChunkCount(doc.getChunkCount());
        dto.setUploadedAt(doc.getUploadedAt());
        return dto;
    }
}

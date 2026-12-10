package com.smartexpense.repository;

import com.smartexpense.entity.FinancialDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FinancialDocumentRepository extends JpaRepository<FinancialDocument, Long> {
    List<FinancialDocument> findByUserIdOrderByUploadedAtDesc(Long userId);
    Optional<FinancialDocument> findByIdAndUserId(Long id, Long userId);
}

package com.exam.attendance.repo;

import com.exam.attendance.domain.SupportingDocument;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupportingDocumentRepository extends JpaRepository<SupportingDocument, Long> {
}

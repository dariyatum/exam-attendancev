package com.exam.attendance.repo;

import com.exam.attendance.domain.Enums.LateRequestStatus;
import com.exam.attendance.domain.LateRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDateTime;

public interface LateRequestRepository extends JpaRepository<LateRequest, Long>, JpaSpecificationExecutor<LateRequest> {
    long countByStatus(LateRequestStatus status);
    long countByStatusAndReviewedAtAfter(LateRequestStatus status, LocalDateTime after);
}

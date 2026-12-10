package com.exam.attendance.repo;

import com.exam.attendance.domain.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    @Query("""
        select a from AuditLog a
        where (:action is null or a.action = :action)
          and (:q is null or lower(a.actorUsername) like :q or lower(a.details) like :q)
        order by a.createdAt desc, a.id desc""")
    Page<AuditLog> search(String action, String q, Pageable pageable);
}

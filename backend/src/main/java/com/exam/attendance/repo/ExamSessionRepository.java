package com.exam.attendance.repo;

import com.exam.attendance.domain.Enums.SessionStatus;
import com.exam.attendance.domain.ExamSession;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface ExamSessionRepository extends JpaRepository<ExamSession, Long>, JpaSpecificationExecutor<ExamSession> {
    boolean existsByCheckInCode(String code);

    @EntityGraph(attributePaths = {"subject", "schoolClass", "supervisor", "supervisor.user"})
    List<ExamSession> findByStatus(SessionStatus status);

    long countByStatus(SessionStatus status);

    long countByExamDate(java.time.LocalDate date);

    /** Other sessions of the same class whose time overlaps [start, end) on that date. */
    @org.springframework.data.jpa.repository.Query("""
        select count(s) from ExamSession s where s.schoolClass.id = :classId and s.examDate = :date
          and s.startTime < :end and s.endTime > :start and (:excludeId is null or s.id <> :excludeId)""")
    long countOverlapping(Long classId, java.time.LocalDate date, java.time.LocalTime start, java.time.LocalTime end, Long excludeId);
}

package com.exam.attendance.repo;

import com.exam.attendance.domain.ExamRegistration;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ExamRegistrationRepository extends JpaRepository<ExamRegistration, Long>, JpaSpecificationExecutor<ExamRegistration> {
    Optional<ExamRegistration> findByStudentIdAndSessionId(Long studentId, Long sessionId);

    boolean existsByStudentIdAndSessionId(Long studentId, Long sessionId);

    @EntityGraph(attributePaths = {"student", "student.user", "student.schoolClass"})
    @Query("select r from ExamRegistration r where r.session.id = :sessionId order by r.student.user.fullName")
    List<ExamRegistration> findBySessionId(Long sessionId);

    @EntityGraph(attributePaths = {"session", "session.subject", "session.schoolClass", "session.supervisor", "session.supervisor.user"})
    @Query("select r from ExamRegistration r where r.student.id = :studentId order by r.session.examDate desc, r.session.startTime desc")
    List<ExamRegistration> findByStudentId(Long studentId);

    long countBySessionId(Long sessionId);

    @Query("select r.session.id, count(r) from ExamRegistration r where r.session.id in :ids group by r.session.id")
    List<Object[]> countBySessions(java.util.Collection<Long> ids);
}

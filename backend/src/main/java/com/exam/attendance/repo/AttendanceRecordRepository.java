package com.exam.attendance.repo;

import com.exam.attendance.domain.AttendanceRecord;
import com.exam.attendance.domain.Enums.AttendanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, Long>, JpaSpecificationExecutor<AttendanceRecord> {
    Optional<AttendanceRecord> findBySessionIdAndStudentId(Long sessionId, Long studentId);

    boolean existsBySessionIdAndStudentId(Long sessionId, Long studentId);

    List<AttendanceRecord> findBySessionId(Long sessionId);

    List<AttendanceRecord> findByRegistrationIdIn(Collection<Long> registrationIds);

    long countBySessionId(Long sessionId);

    @Query("select a.session.id, a.attendanceStatus, count(a) from AttendanceRecord a where a.session.id in :ids group by a.session.id, a.attendanceStatus")
    List<Object[]> countBySessionAndStatus(Collection<Long> ids);

    @Query("select count(a) from AttendanceRecord a where a.session.examDate = :date and a.attendanceStatus = :status")
    long countOnDate(LocalDate date, AttendanceStatus status);
}

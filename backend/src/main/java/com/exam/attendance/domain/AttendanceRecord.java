package com.exam.attendance.domain;

import com.exam.attendance.domain.Enums.AttendanceStatus;
import com.exam.attendance.domain.Enums.LateRequestStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * One student's attendance in one examination session.
 * Everything about the scan itself is written once (updatable = false), so a later approval or rejection
 * can only change {@link #lateRequestStatus}; the Late status and the original scan time are preserved.
 */
@Entity
@Table(name = "attendance_records")
@Getter @Setter
public class AttendanceRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", updatable = false)
    private ExamSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", updatable = false)
    private Student student;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registration_id", updatable = false)
    private ExamRegistration registration;

    @Enumerated(EnumType.STRING)
    @Column(name = "attendance_status", nullable = false, updatable = false, length = 10)
    private AttendanceStatus attendanceStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "late_request_status", nullable = false, length = 20)
    private LateRequestStatus lateRequestStatus;

    @Column(name = "scanned_at", updatable = false)
    private LocalDateTime scannedAt;

    @Column(name = "minutes_late", nullable = false, updatable = false)
    private int minutesLate;

    @Column(name = "scanned_card_uid", updatable = false, length = 64)
    private String scannedCardUid;

    @Column(name = "client_ip", updatable = false, length = 64)
    private String clientIp;

    @Column(name = "user_agent", updatable = false, length = 300)
    private String userAgent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by", updatable = false)
    private User recordedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @OneToOne(mappedBy = "attendanceRecord", fetch = FetchType.LAZY)
    private LateRequest lateRequest;
}

package com.exam.attendance.domain;

import com.exam.attendance.domain.Enums.SessionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "examination_sessions")
@Getter @Setter
public class ExamSession {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id")
    private Subject subject;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_id")
    private SchoolClass schoolClass;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supervisor_id")
    private Teacher supervisor;

    @Column(name = "exam_date", nullable = false)
    private LocalDate examDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "attendance_deadline", nullable = false)
    private LocalTime attendanceDeadline;

    @Column(name = "late_threshold_minutes", nullable = false)
    private int lateThresholdMinutes;

    @Column(name = "check_in_opens_minutes", nullable = false)
    private int checkInOpensMinutes;

    private String room;

    @Column(name = "check_in_code", nullable = false, unique = true, length = 10)
    private String checkInCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SessionStatus status = SessionStatus.SCHEDULED;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "activated_at")
    private LocalDateTime activatedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    public LocalDateTime startDateTime() { return examDate.atTime(startTime); }
    public LocalDateTime endDateTime() { return examDate.atTime(endTime); }
    public LocalDateTime deadlineDateTime() { return examDate.atTime(attendanceDeadline); }
    public LocalDateTime checkInOpensAt() { return startDateTime().minusMinutes(checkInOpensMinutes); }
}

package com.exam.attendance.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Institution-wide attendance configuration (single row, id = 1). */
@Entity
@Table(name = "attendance_rules")
@Getter @Setter
public class AttendanceRules {
    @Id
    private Long id;

    @Column(name = "late_threshold_minutes", nullable = false)
    private int lateThresholdMinutes;

    @Column(name = "check_in_opens_minutes", nullable = false)
    private int checkInOpensMinutes;

    @Column(name = "deadline_minutes_after_start", nullable = false)
    private int deadlineMinutesAfterStart;

    /** Students must also enter the code shown by the supervisor in the exam room. */
    @Column(name = "require_check_in_code", nullable = false)
    private boolean requireCheckInCode;

    /** Off by default: approval belongs to the Academic Administration Office. */
    @Column(name = "teachers_can_approve", nullable = false)
    private boolean teachersCanApprove;

    @Column(name = "auto_close_at_end", nullable = false)
    private boolean autoCloseAtEnd;

    @Column(name = "max_upload_mb", nullable = false)
    private int maxUploadMb;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    private User updatedBy;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}

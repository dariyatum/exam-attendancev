package com.exam.attendance.domain;

import com.exam.attendance.domain.Enums.LateRequestStatus;
import com.exam.attendance.domain.Enums.SubmissionChannel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "late_attendance_requests")
@Getter @Setter
public class LateRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attendance_record_id", unique = true, updatable = false)
    private AttendanceRecord attendanceRecord;

    @Column(nullable = false, length = 2000)
    private String explanation;

    @Enumerated(EnumType.STRING)
    @Column(name = "submission_channel", nullable = false, length = 20)
    private SubmissionChannel submissionChannel;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submitted_by", updatable = false)
    private User submittedBy;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private LocalDateTime submittedAt = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LateRequestStatus status = LateRequestStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_comment", length = 1000)
    private String reviewComment;

    @OneToMany(mappedBy = "request", fetch = FetchType.LAZY)
    @OrderBy("uploadedAt ASC")
    private List<SupportingDocument> documents = new ArrayList<>();

    @OneToMany(mappedBy = "request", fetch = FetchType.LAZY)
    @OrderBy("createdAt ASC, id ASC")
    private List<ApprovalHistory> history = new ArrayList<>();
}

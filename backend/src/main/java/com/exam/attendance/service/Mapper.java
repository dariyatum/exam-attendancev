package com.exam.attendance.service;

import com.exam.attendance.domain.*;
import com.exam.attendance.dto.Dtos.*;

import java.util.List;

/** Entity → DTO conversion. Call inside a transaction (lazy associations are read). */
public final class Mapper {
    private Mapper() {}

    public static UserDto user(User u, Student s, Teacher t) {
        return new UserDto(u.getId(), u.getUsername(), u.getFullName(), u.getEmail(), u.roleName(), u.isActive(),
                u.getCreatedAt(), u.getLastLoginAt(),
                s == null ? null : s.getId(), s == null ? null : s.getStudentNumber(), s == null ? null : s.getCardUid(),
                s == null ? null : s.isCardActive(),
                s == null ? null : s.getSchoolClass().getId(), s == null ? null : s.getSchoolClass().getCode(),
                s == null ? null : s.getSchoolClass().getName(),
                t == null ? null : t.getId(), t == null ? null : t.getStaffNumber(), t == null ? null : t.getDepartment());
    }

    public static SubjectDto subject(Subject s) { return new SubjectDto(s.getId(), s.getCode(), s.getName()); }

    public static String supervisorName(ExamSession s) {
        return s.getSupervisor() == null ? null : s.getSupervisor().getUser().getFullName();
    }

    public static SessionDto session(ExamSession s, boolean includeCode, long[] counts) {
        // counts = {registered, present, late, absent}
        return new SessionDto(s.getId(), s.getSubject().getId(), s.getSubject().getCode(), s.getSubject().getName(),
                s.getSchoolClass().getId(), s.getSchoolClass().getCode(), s.getSchoolClass().getName(),
                s.getSupervisor() == null ? null : s.getSupervisor().getId(), supervisorName(s),
                s.getExamDate(), s.getStartTime(), s.getEndTime(), s.getAttendanceDeadline(),
                s.getLateThresholdMinutes(), s.getCheckInOpensMinutes(), s.getRoom(), s.getStatus(),
                includeCode ? s.getCheckInCode() : null, s.getActivatedAt(), s.getClosedAt(),
                counts[0], counts[1], counts[2], counts[3]);
    }

    public static AttendanceDto attendance(AttendanceRecord a) {
        if (a == null) return null;
        LateRequest r = a.getLateRequest();
        return new AttendanceDto(a.getId(), a.getSession().getId(), a.getAttendanceStatus(), a.getLateRequestStatus(),
                a.getScannedAt(), a.getMinutesLate(), r == null ? null : r.getId());
    }

    public static ReportRow row(ExamRegistration reg, AttendanceRecord a) {
        ExamSession s = reg.getSession();
        Student st = reg.getStudent();
        LateRequest r = a == null ? null : a.getLateRequest();
        return new ReportRow(reg.getId(), a == null ? null : a.getId(), st.getId(), st.getUser().getFullName(), st.getStudentNumber(),
                st.getSchoolClass().getCode(), st.getSchoolClass().getName(), s.getSubject().getCode(), s.getSubject().getName(),
                s.getId(), s.getExamDate(), s.getStartTime(), s.getRoom(),
                a == null ? null : a.getScannedAt(),
                a == null ? "NOT_RECORDED" : a.getAttendanceStatus().name(),
                a == null ? 0 : a.getMinutesLate(),
                a == null ? null : a.getLateRequestStatus(),
                r == null ? null : r.getId(), r == null ? null : r.getExplanation(),
                r == null ? null : r.getSubmissionChannel(), r == null ? null : r.getSubmittedAt(),
                r == null || r.getReviewedBy() == null ? null : r.getReviewedBy().getFullName(),
                r == null ? null : r.getReviewedAt(), r == null ? null : r.getReviewComment());
    }

    public static DocumentDto document(SupportingDocument d) {
        return new DocumentDto(d.getId(), d.getOriginalFilename(), d.getContentType(), d.getSizeBytes(), d.isPhysicalCopy(),
                d.getUploadedBy().getFullName(), d.getUploadedAt());
    }

    public static HistoryDto history(ApprovalHistory h) {
        return new HistoryDto(h.getId(), h.getAction(), h.getFromStatus(), h.getToStatus(), h.getComment(),
                h.getActor().getFullName(), h.getActor().roleName(), h.getCreatedAt());
    }

    public static LateRequestDto lateRequest(LateRequest r, boolean withDetails) {
        AttendanceRecord a = r.getAttendanceRecord();
        ExamSession s = a.getSession();
        Student st = a.getStudent();
        List<DocumentDto> docs = withDetails ? r.getDocuments().stream().map(Mapper::document).toList() : List.of();
        List<HistoryDto> hist = withDetails ? r.getHistory().stream().map(Mapper::history).toList() : List.of();
        return new LateRequestDto(r.getId(), a.getId(), st.getId(), st.getUser().getFullName(), st.getStudentNumber(),
                st.getSchoolClass().getCode(), st.getSchoolClass().getName(), s.getSubject().getCode(), s.getSubject().getName(),
                s.getId(), s.getExamDate(), s.getStartTime(), s.getRoom(), supervisorName(s),
                a.getScannedAt(), a.getMinutesLate(), a.getAttendanceStatus(),
                r.getExplanation(), r.getSubmissionChannel(), r.getSubmittedAt(), r.getSubmittedBy().getFullName(),
                r.getStatus(), r.getReviewedBy() == null ? null : r.getReviewedBy().getFullName(), r.getReviewedAt(), r.getReviewComment(),
                docs, hist);
    }

    public static NotificationDto notification(Notification n) {
        return new NotificationDto(n.getId(), n.getTitle(), n.getMessage(), n.getLink(), n.getCreatedAt(), n.getReadAt() != null);
    }

    public static AuditDto audit(AuditLog a) {
        return new AuditDto(a.getId(), a.getActorUsername(), a.getAction(), a.getEntityType(), a.getEntityId(), a.getDetails(),
                a.getIpAddress(), a.getCreatedAt());
    }
}

package com.exam.attendance.service;

import com.exam.attendance.domain.*;
import com.exam.attendance.domain.Enums.RoleName;
import com.exam.attendance.dto.Dtos.ReportFilter;
import com.exam.attendance.dto.Dtos.ReportRow;
import com.exam.attendance.repo.AttendanceRecordRepository;
import com.exam.attendance.repo.ExamRegistrationRepository;
import com.exam.attendance.security.UserPrincipal;
import jakarta.persistence.criteria.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Attendance and late attendance reports: one row per registered student per examination session. */
@Service
@RequiredArgsConstructor
public class ReportService {
    private final ExamRegistrationRepository registrations;
    private final AttendanceRecordRepository records;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<ReportRow> rows(UserPrincipal p, ReportFilter f) {
        Specification<ExamRegistration> spec = (root, q, cb) -> {
            Join<ExamRegistration, ExamSession> s = root.join("session");
            Join<ExamRegistration, Student> st = root.join("student");
            if (q.getResultType() != Long.class && q.getResultType() != long.class) {
                root.fetch("session").fetch("subject");
                root.fetch("student").fetch("user");
            }
            List<Predicate> ps = new ArrayList<>();
            if (f.classId() != null) ps.add(cb.equal(s.get("schoolClass").get("id"), f.classId()));
            if (f.subjectId() != null) ps.add(cb.equal(s.get("subject").get("id"), f.subjectId()));
            if (f.sessionId() != null) ps.add(cb.equal(s.get("id"), f.sessionId()));
            if (f.dateFrom() != null) ps.add(cb.greaterThanOrEqualTo(s.get("examDate"), f.dateFrom()));
            if (f.dateTo() != null) ps.add(cb.lessThanOrEqualTo(s.get("examDate"), f.dateTo()));
            if (f.q() != null && !f.q().isBlank()) {
                String like = "%" + f.q().trim().toLowerCase() + "%";
                ps.add(cb.or(cb.like(cb.lower(st.join("user").get("fullName")), like), cb.like(cb.lower(st.get("studentNumber")), like)));
            }
            if (p.is(RoleName.TEACHER)) {
                ps.add(cb.equal(s.join("supervisor", JoinType.LEFT).join("user", JoinType.LEFT).get("id"), p.id()));
            }
            return cb.and(ps.toArray(Predicate[]::new));
        };
        List<ExamRegistration> regs = registrations.findAll(spec,
                Sort.by(Sort.Order.desc("session.examDate"), Sort.Order.asc("session.startTime"), Sort.Order.asc("student.studentNumber")));
        Map<Long, AttendanceRecord> byReg = new HashMap<>();
        List<Long> ids = regs.stream().map(ExamRegistration::getId).toList();
        for (int i = 0; i < ids.size(); i += 500) {  // keep IN lists bounded
            records.findByRegistrationIdIn(ids.subList(i, Math.min(ids.size(), i + 500)))
                    .forEach(a -> byReg.put(a.getRegistration().getId(), a));
        }
        return regs.stream().map(r -> Mapper.row(r, byReg.get(r.getId())))
                .filter(r -> !f.lateOnly() || "LATE".equals(r.attendanceStatus()))
                .filter(r -> f.attendanceStatus() == null || f.attendanceStatus().isBlank() || f.attendanceStatus().equals(r.attendanceStatus()))
                .filter(r -> f.lateStatus() == null || f.lateStatus() == r.lateRequestStatus())
                .toList();
    }

    @Transactional
    public String csv(UserPrincipal p, ReportFilter f) {
        List<ReportRow> rows = rows(p, f);
        DateTimeFormatter ts = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        StringBuilder sb = new StringBuilder("﻿");  // so Excel opens UTF-8 correctly
        sb.append(String.join(",", "Student ID", "Student name", "Class", "Subject code", "Subject", "Exam date", "Start time", "Room",
                "Scanning time", "Attendance status", "Minutes late", "Late request status", "Late explanation", "Submission",
                "Submitted at", "Reviewed by", "Reviewed at", "Review comment")).append("\r\n");
        for (ReportRow r : rows) {
            sb.append(String.join(",", Arrays.asList(
                    c(r.studentNumber()), c(r.studentName()), c(r.classCode()), c(r.subjectCode()), c(r.subjectName()),
                    c(r.examDate()), c(r.startTime()), c(r.room()), c(r.scannedAt() == null ? null : r.scannedAt().format(ts)),
                    c(r.attendanceStatus()), c(r.minutesLate()), c(r.lateRequestStatus()), c(r.explanation()), c(r.submissionChannel()),
                    c(r.submittedAt() == null ? null : r.submittedAt().format(ts)), c(r.reviewerName()),
                    c(r.reviewedAt() == null ? null : r.reviewedAt().format(ts)), c(r.reviewComment())))).append("\r\n");
        }
        audit.log(f.lateOnly() ? "LATE_REPORT_EXPORTED" : "ATTENDANCE_REPORT_EXPORTED", "Report", null, rows.size() + " rows, filter " + f);
        return sb.toString();
    }

    /** CSV cell: quoted, and neutralised against spreadsheet formula injection. */
    private static String c(Object v) {
        if (v == null) return "";
        String s = v.toString();
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}

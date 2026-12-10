package com.exam.attendance.web;

import com.exam.attendance.domain.Enums.LateRequestStatus;
import com.exam.attendance.domain.Enums.SessionStatus;
import com.exam.attendance.dto.Dtos.*;
import com.exam.attendance.security.CurrentUser;
import com.exam.attendance.service.ReportService;
import com.exam.attendance.service.SessionService;
import com.exam.attendance.service.SessionService.SessionFilter;
import com.exam.attendance.service.UserAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/** Read access for staff: sessions (teachers see only their own), rosters, reports and lookups. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','OFFICE','TEACHER')")
public class SessionController {
    private final SessionService sessions;
    private final ReportService reports;
    private final UserAdminService catalog;

    @GetMapping("/sessions")
    public List<SessionDto> list(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
                                 @RequestParam(required = false) Long classId,
                                 @RequestParam(required = false) Long subjectId,
                                 @RequestParam(required = false) SessionStatus status) {
        return sessions.search(new SessionFilter(date, dateFrom, dateTo, classId, subjectId, status), CurrentUser.get());
    }

    @GetMapping("/sessions/{id}")
    public SessionDetail detail(@PathVariable Long id) { return sessions.detail(id, CurrentUser.get()); }

    @GetMapping("/reports/attendance")
    public List<ReportRow> report(@ModelAttribute ReportParams p) { return reports.rows(CurrentUser.get(), p.toFilter()); }

    @GetMapping("/reports/attendance.csv")
    public ResponseEntity<byte[]> reportCsv(@ModelAttribute ReportParams p) {
        ReportFilter f = p.toFilter();
        byte[] body = reports.csv(CurrentUser.get(), f).getBytes(StandardCharsets.UTF_8);
        String name = (f.lateOnly() ? "late-attendance-report-" : "attendance-report-") + LocalDate.now() + ".csv";
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .body(body);
    }

    @GetMapping("/lookups/classes")
    public List<ClassDto> classes() { return catalog.classes(); }

    @GetMapping("/lookups/subjects")
    public List<SubjectDto> subjects() { return catalog.subjects(); }

    @GetMapping("/lookups/teachers")
    public List<TeacherOption> teachers() { return catalog.teacherOptions(); }

    /** Query parameters of the report endpoints. */
    public record ReportParams(Long classId, Long subjectId, Long sessionId,
                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
                               String attendanceStatus, LateRequestStatus lateStatus, String q, Boolean lateOnly) {
        ReportFilter toFilter() {
            return new ReportFilter(classId, subjectId, sessionId, dateFrom, dateTo, attendanceStatus, lateStatus, q,
                    Boolean.TRUE.equals(lateOnly));
        }
    }
}

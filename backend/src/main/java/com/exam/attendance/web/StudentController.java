package com.exam.attendance.web;

import com.exam.attendance.domain.Enums.LateRequestStatus;
import com.exam.attendance.dto.Dtos.*;
import com.exam.attendance.security.CurrentUser;
import com.exam.attendance.service.LateRequestService;
import com.exam.attendance.service.StudentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** Student endpoints. Every call is limited to the logged-in student's own data. */
@RestController
@RequestMapping("/api/student")
@RequiredArgsConstructor
public class StudentController {
    private final StudentService students;
    private final LateRequestService lateRequests;

    @GetMapping("/exams")
    public List<StudentExamDto> exams() { return students.exams(CurrentUser.get()); }

    @GetMapping("/exams/{sessionId}")
    public StudentExamDto exam(@PathVariable Long sessionId) { return students.exam(CurrentUser.get(), sessionId); }

    @PostMapping("/scan")
    public AttendanceDto scan(@Valid @RequestBody ScanRequest req) { return students.scan(CurrentUser.get(), req); }

    @PostMapping(value = "/late-requests", consumes = "multipart/form-data")
    public LateRequestDto submit(@RequestParam Long attendanceId, @RequestParam String explanation,
                                 @RequestParam(required = false) MultipartFile file) {
        return lateRequests.submitByStudent(CurrentUser.get(), attendanceId, explanation, file);
    }

    @PostMapping(value = "/late-requests/{id}/documents", consumes = "multipart/form-data")
    public LateRequestDto addDocument(@PathVariable Long id, @RequestParam MultipartFile file) {
        return lateRequests.addDocument(CurrentUser.get(), id, file);
    }

    @GetMapping("/late-requests")
    public List<LateRequestDto> myRequests(@RequestParam(required = false) LateRequestStatus status) {
        return lateRequests.search(CurrentUser.get(), new LateRequestFilter(status, null, null, null, null, null, null, null));
    }
}

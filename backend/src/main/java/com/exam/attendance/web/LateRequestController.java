package com.exam.attendance.web;

import com.exam.attendance.domain.Enums.LateRequestStatus;
import com.exam.attendance.domain.SupportingDocument;
import com.exam.attendance.dto.Dtos.*;
import com.exam.attendance.security.CurrentUser;
import com.exam.attendance.service.FileStorageService;
import com.exam.attendance.service.LateRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/** Late arrival requests for staff: the office decides; teachers and admins can read. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class LateRequestController {
    private final LateRequestService service;
    private final FileStorageService files;

    @GetMapping("/late-requests")
    @PreAuthorize("hasAnyRole('OFFICE','TEACHER','ADMIN')")
    public List<LateRequestDto> search(@RequestParam(required = false) LateRequestStatus status,
                                       @RequestParam(required = false) Long classId,
                                       @RequestParam(required = false) Long subjectId,
                                       @RequestParam(required = false) Long sessionId,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
                                       @RequestParam(required = false) String q) {
        return service.search(CurrentUser.get(), new LateRequestFilter(status, classId, subjectId, sessionId, date, dateFrom, dateTo, q));
    }

    @GetMapping("/late-requests/{id}")
    public LateRequestDto get(@PathVariable Long id) { return service.get(CurrentUser.get(), id); }

    /** Office (or a supervising teacher when the rule allows it) approves or rejects. */
    @PostMapping("/late-requests/{id}/decision")
    @PreAuthorize("hasAnyRole('OFFICE','TEACHER')")
    public LateRequestDto decide(@PathVariable Long id, @Valid @RequestBody DecisionRequest req) {
        return service.decide(CurrentUser.get(), id, req);
    }

    @PostMapping(value = "/office/late-requests/{id}/documents", consumes = "multipart/form-data")
    public LateRequestDto officeAttach(@PathVariable Long id, @RequestParam MultipartFile file) {
        return service.addDocument(CurrentUser.get(), id, file);
    }

    /** Records a paper letter the student handed in, optionally with a scanned copy. */
    @PostMapping(value = "/office/physical-letters", consumes = "multipart/form-data")
    public LateRequestDto physical(@RequestParam Long attendanceId, @RequestParam String explanation,
                                   @RequestParam(required = false) MultipartFile file) {
        return service.recordPhysical(CurrentUser.get(), attendanceId, explanation, file);
    }

    @GetMapping("/office/awaiting-explanation")
    public List<ReportRow> awaiting(@RequestParam(required = false) String q) { return service.awaitingExplanation(q); }

    @GetMapping("/office/stats")
    public OfficeStats stats() { return service.officeStats(); }

    /** Streams a supporting document to anyone allowed to read its request. */
    @GetMapping("/documents/{id}")
    public ResponseEntity<Resource> document(@PathVariable Long id) {
        SupportingDocument d = service.document(CurrentUser.get(), id);
        Resource r = files.load(d.getStoredFilename());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(d.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(d.getOriginalFilename(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "sandbox; default-src 'none'; img-src 'self'; style-src 'unsafe-inline'")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(r);
    }
}

package com.exam.attendance.service;

import com.exam.attendance.domain.*;
import com.exam.attendance.domain.Enums.*;
import com.exam.attendance.dto.Dtos.*;
import com.exam.attendance.repo.*;
import com.exam.attendance.security.UserPrincipal;
import com.exam.attendance.web.ApiException;
import jakarta.persistence.criteria.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Late arrival explanations, supporting letters, and the Academic Administration Office decision. */
@Service
@RequiredArgsConstructor
public class LateRequestService {
    private final LateRequestRepository requests;
    private final AttendanceRecordRepository records;
    private final SupportingDocumentRepository documents;
    private final ApprovalHistoryRepository history;
    private final StudentRepository students;
    private final UserRepository users;
    private final FileStorageService files;
    private final NotificationService notifications;
    private final AuditService audit;
    private final RulesService rules;
    private final SessionService sessionService;

    // ------------------------------------------------------------------ submission
    @Transactional
    public LateRequestDto submitByStudent(UserPrincipal p, Long attendanceId, String explanation, MultipartFile file) {
        Student me = students.findByUserId(p.id()).orElseThrow(() -> ApiException.forbidden("NO_STUDENT_PROFILE", "No student profile."));
        AttendanceRecord a = records.findById(attendanceId)
                .filter(r -> r.getStudent().getId().equals(me.getId()))
                .orElseThrow(() -> ApiException.notFound("Attendance record not found."));
        LateRequest r = create(a, explanation, SubmissionChannel.ONLINE, users.getReferenceById(p.id()));
        if (file != null && !file.isEmpty()) attach(r, file, false, users.getReferenceById(p.id()), false);
        notifications.notifyRole(RoleName.OFFICE, "New late arrival request",
                me.getUser().getFullName() + " (" + me.getStudentNumber() + ", " + me.getSchoolClass().getCode() + ") was "
                        + a.getMinutesLate() + " min late for " + a.getSession().getSubject().getCode() + ".",
                "/office/requests/" + r.getId());
        return Mapper.lateRequest(reload(r.getId()), true);
    }

    /** Office staff record a paper letter handed in by the student (and attach a scanned copy when there is one). */
    @Transactional
    public LateRequestDto recordPhysical(UserPrincipal p, Long attendanceId, String explanation, MultipartFile file) {
        AttendanceRecord a = records.findById(attendanceId).orElseThrow(() -> ApiException.notFound("Attendance record not found."));
        User staff = users.getReferenceById(p.id());
        LateRequest r = a.getLateRequest();
        if (r == null) {
            r = create(a, explanation, SubmissionChannel.PHYSICAL, staff);
            notifications.notify(a.getStudent().getUser(), "Your late arrival letter was recorded",
                    "The Academic Administration Office recorded your letter for " + a.getSession().getSubject().getCode()
                            + ". It is now pending review.", "/student/requests");
        }
        if (file != null && !file.isEmpty()) attach(r, file, true, staff, true);
        return Mapper.lateRequest(reload(r.getId()), true);
    }

    private LateRequest create(AttendanceRecord a, String explanation, SubmissionChannel channel, User by) {
        if (a.getAttendanceStatus() != AttendanceStatus.LATE) {
            throw ApiException.badRequest("NOT_LATE", "A late arrival request is only needed when attendance was recorded as Late.");
        }
        if (a.getLateRequest() != null || a.getLateRequestStatus() != LateRequestStatus.NOT_SUBMITTED) {
            throw ApiException.conflict("ALREADY_SUBMITTED", "A late arrival request was already submitted for this examination.");
        }
        String text = explanation == null ? "" : explanation.trim();
        if (text.length() < 10) throw ApiException.badRequest("EXPLANATION_REQUIRED", "Please explain why you were late (at least 10 characters).");
        if (text.length() > 2000) throw ApiException.badRequest("EXPLANATION_TOO_LONG", "The explanation is limited to 2000 characters.");
        LateRequest r = new LateRequest();
        r.setAttendanceRecord(a);
        r.setExplanation(text);
        r.setSubmissionChannel(channel);
        r.setSubmittedBy(by);
        r.setStatus(LateRequestStatus.PENDING);
        requests.save(r);
        a.setLateRequestStatus(LateRequestStatus.PENDING);
        a.setLateRequest(r);
        addHistory(r, "SUBMITTED", LateRequestStatus.NOT_SUBMITTED, LateRequestStatus.PENDING,
                channel == SubmissionChannel.PHYSICAL ? "Paper letter recorded by the office" : null, by);
        audit.log("LATE_REQUEST_SUBMITTED", "LateRequest", r.getId(),
                a.getStudent().getStudentNumber() + " / " + a.getSession().getSubject().getCode() + " via " + channel);
        return r;
    }

    @Transactional
    public LateRequestDto addDocument(UserPrincipal p, Long requestId, MultipartFile file) {
        LateRequest r = load(requestId);
        boolean office = p.is(RoleName.OFFICE);
        if (!office) {
            if (!r.getAttendanceRecord().getStudent().getUser().getId().equals(p.id())) throw ApiException.notFound("Request not found.");
            if (r.getStatus() != LateRequestStatus.PENDING) {
                throw ApiException.conflict("ALREADY_DECIDED", "Documents can only be added while the request is pending.");
            }
        }
        attach(r, file, office, users.getReferenceById(p.id()), true);
        return Mapper.lateRequest(reload(requestId), true);
    }

    private void attach(LateRequest r, MultipartFile file, boolean physicalCopy, User by, boolean logHistory) {
        FileStorageService.Stored f = files.store(file);
        SupportingDocument d = new SupportingDocument();
        d.setRequest(r);
        d.setOriginalFilename(f.originalName());
        d.setStoredFilename(f.storedName());
        d.setContentType(f.contentType());
        d.setSizeBytes(f.size());
        d.setSha256(f.sha256());
        d.setPhysicalCopy(physicalCopy);
        d.setUploadedBy(by);
        documents.save(d);
        r.getDocuments().add(d);
        if (logHistory) addHistory(r, "DOCUMENT_ADDED", r.getStatus(), r.getStatus(), f.originalName(), by);
        audit.log("DOCUMENT_UPLOADED", "SupportingDocument", d.getId(), f.originalName() + " (" + f.contentType() + ", "
                + f.size() + " bytes, sha256 " + f.sha256() + ") for request " + r.getId());
    }

    // ------------------------------------------------------------------ decision
    @Transactional
    public LateRequestDto decide(UserPrincipal p, Long id, DecisionRequest req) {
        LateRequest r = load(id);
        ExamSession s = r.getAttendanceRecord().getSession();
        boolean office = p.is(RoleName.OFFICE);
        boolean teacherAllowed = p.is(RoleName.TEACHER) && rules.get().isTeachersCanApprove() && sessionService.isSupervisor(s, p);
        if (!office && !teacherAllowed) {
            throw ApiException.forbidden("NOT_AUTHORIZED_TO_APPROVE", "Only the Academic Administration Office can approve or reject late arrival requests.");
        }
        LateRequestStatus to = req.decision();
        if (to != LateRequestStatus.APPROVED && to != LateRequestStatus.REJECTED) {
            throw ApiException.badRequest("BAD_DECISION", "The decision must be APPROVED or REJECTED.");
        }
        String comment = req.comment() == null ? null : req.comment().trim();
        if (to == LateRequestStatus.REJECTED && (comment == null || comment.isEmpty())) {
            throw ApiException.badRequest("REASON_REQUIRED", "Please give a reason for the rejection.");
        }
        LateRequestStatus from = r.getStatus();
        if (from == to) throw ApiException.conflict("NO_CHANGE", "The request is already " + to.name().toLowerCase() + ".");
        if (from != LateRequestStatus.PENDING && (comment == null || comment.isEmpty())) {
            throw ApiException.badRequest("REASON_REQUIRED", "Changing an earlier decision requires a comment explaining why.");
        }
        if (from != LateRequestStatus.PENDING && !office) {
            throw ApiException.forbidden("NOT_AUTHORIZED", "Only the Academic Administration Office can change a decision.");
        }

        User reviewer = users.getReferenceById(p.id());
        r.setStatus(to);
        r.setReviewedBy(reviewer);
        r.setReviewedAt(LocalDateTime.now());
        r.setReviewComment(comment == null || comment.isEmpty() ? null : comment);
        // Only the request status changes. The attendance record keeps LATE and its original scan time.
        r.getAttendanceRecord().setLateRequestStatus(to);
        addHistory(r, to.name(), from, to, r.getReviewComment(), reviewer);

        AttendanceRecord a = r.getAttendanceRecord();
        String what = s.getSubject().getCode() + " examination on " + s.getExamDate();
        notifications.notify(a.getStudent().getUser(), "Late request " + to.name().toLowerCase(),
                "Your late arrival request for the " + what + " was " + to.name().toLowerCase()
                        + (r.getReviewComment() == null ? "." : ": " + r.getReviewComment()), "/student/requests");
        if (s.getSupervisor() != null) {
            notifications.notify(s.getSupervisor().getUser(), "Decision on a late request",
                    a.getStudent().getUser().getFullName() + "'s late request for the " + what + " was " + to.name().toLowerCase() + ".",
                    "/teacher/sessions/" + s.getId());
        }
        audit.log(to == LateRequestStatus.APPROVED ? "LATE_REQUEST_APPROVED" : "LATE_REQUEST_REJECTED", "LateRequest", id,
                a.getStudent().getStudentNumber() + " / " + s.getSubject().getCode() + ": " + from + " -> " + to
                        + (r.getReviewComment() == null ? "" : " (" + r.getReviewComment() + ")"));
        return Mapper.lateRequest(r, true);
    }

    private void addHistory(LateRequest r, String action, LateRequestStatus from, LateRequestStatus to, String comment, User actor) {
        ApprovalHistory h = new ApprovalHistory();
        h.setRequest(r);
        h.setAction(action);
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setComment(comment);
        h.setActor(actor);
        history.save(h);
        r.getHistory().add(h);
    }

    // ------------------------------------------------------------------ reading
    private LateRequest load(Long id) { return requests.findById(id).orElseThrow(() -> ApiException.notFound("Request not found.")); }

    private LateRequest reload(Long id) {
        requests.flush();
        return load(id);
    }

    @Transactional(readOnly = true)
    public LateRequestDto get(UserPrincipal p, Long id) {
        LateRequest r = load(id);
        checkRead(p, r);
        return Mapper.lateRequest(r, true);
    }

    public void checkRead(UserPrincipal p, LateRequest r) {
        AttendanceRecord a = r.getAttendanceRecord();
        switch (p.role()) {
            case OFFICE, ADMIN -> { }
            case TEACHER -> sessionService.checkStaffAccess(a.getSession(), p);
            case STUDENT -> {
                if (!a.getStudent().getUser().getId().equals(p.id())) throw ApiException.notFound("Request not found.");
            }
        }
    }

    @Transactional(readOnly = true)
    public List<LateRequestDto> search(UserPrincipal p, LateRequestFilter f) {
        Specification<LateRequest> spec = (root, q, cb) -> {
            Join<LateRequest, AttendanceRecord> a = root.join("attendanceRecord");
            Join<AttendanceRecord, ExamSession> s = a.join("session");
            Join<AttendanceRecord, Student> st = a.join("student");
            Join<Student, User> u = st.join("user");
            List<Predicate> ps = new ArrayList<>();
            if (f.status() != null) ps.add(cb.equal(root.get("status"), f.status()));
            if (f.classId() != null) ps.add(cb.equal(s.get("schoolClass").get("id"), f.classId()));
            if (f.subjectId() != null) ps.add(cb.equal(s.get("subject").get("id"), f.subjectId()));
            if (f.sessionId() != null) ps.add(cb.equal(s.get("id"), f.sessionId()));
            if (f.date() != null) ps.add(cb.equal(s.get("examDate"), f.date()));
            if (f.dateFrom() != null) ps.add(cb.greaterThanOrEqualTo(s.get("examDate"), f.dateFrom()));
            if (f.dateTo() != null) ps.add(cb.lessThanOrEqualTo(s.get("examDate"), f.dateTo()));
            if (f.q() != null && !f.q().isBlank()) {
                String like = "%" + f.q().trim().toLowerCase() + "%";
                ps.add(cb.or(cb.like(cb.lower(u.get("fullName")), like), cb.like(cb.lower(st.get("studentNumber")), like)));
            }
            switch (p.role()) {
                case TEACHER -> ps.add(cb.equal(s.join("supervisor", JoinType.LEFT).join("user", JoinType.LEFT).get("id"), p.id()));
                case STUDENT -> ps.add(cb.equal(u.get("id"), p.id()));
                default -> { }
            }
            return cb.and(ps.toArray(Predicate[]::new));
        };
        return requests.findAll(spec, Sort.by(Sort.Direction.DESC, "submittedAt"))
                .stream().map(r -> Mapper.lateRequest(r, p.is(RoleName.STUDENT))).toList();
    }

    @Transactional(readOnly = true)
    public SupportingDocument document(UserPrincipal p, Long docId) {
        SupportingDocument d = documents.findById(docId).orElseThrow(() -> ApiException.notFound("Document not found."));
        checkRead(p, d.getRequest());
        d.getOriginalFilename();
        return d;
    }

    /** Late records that do not have a request yet (for recording paper letters). */
    @Transactional(readOnly = true)
    public List<ReportRow> awaitingExplanation(String q) {
        Specification<AttendanceRecord> spec = (root, cq, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(cb.equal(root.get("lateRequestStatus"), LateRequestStatus.NOT_SUBMITTED));
            if (q != null && !q.isBlank()) {
                Join<AttendanceRecord, Student> st = root.join("student");
                String like = "%" + q.trim().toLowerCase() + "%";
                ps.add(cb.or(cb.like(cb.lower(st.join("user").get("fullName")), like), cb.like(cb.lower(st.get("studentNumber")), like)));
            }
            return cb.and(ps.toArray(Predicate[]::new));
        };
        return records.findAll(spec, Sort.by(Sort.Direction.DESC, "scannedAt")).stream()
                .map(a -> Mapper.row(a.getRegistration(), a)).toList();
    }

    @Transactional(readOnly = true)
    public OfficeStats officeStats() {
        LocalDateTime today = LocalDate.now().atStartOfDay();
        List<LateRequestDto> pending = requests.findAll((root, q, cb) -> cb.equal(root.get("status"), LateRequestStatus.PENDING),
                Sort.by(Sort.Direction.ASC, "submittedAt")).stream().limit(5).map(r -> Mapper.lateRequest(r, false)).toList();
        long notSubmitted = records.count((root, q, cb) -> cb.equal(root.get("lateRequestStatus"), LateRequestStatus.NOT_SUBMITTED));
        return new OfficeStats(requests.countByStatus(LateRequestStatus.PENDING),
                requests.countByStatusAndReviewedAtAfter(LateRequestStatus.APPROVED, today),
                requests.countByStatusAndReviewedAtAfter(LateRequestStatus.REJECTED, today),
                records.countOnDate(LocalDate.now(), AttendanceStatus.LATE), notSubmitted, pending);
    }
}

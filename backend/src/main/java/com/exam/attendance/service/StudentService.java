package com.exam.attendance.service;

import com.exam.attendance.domain.*;
import com.exam.attendance.domain.Enums.*;
import com.exam.attendance.dto.Dtos.*;
import com.exam.attendance.repo.*;
import com.exam.attendance.security.UserPrincipal;
import com.exam.attendance.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The student side: examination schedule and ID card scanning. */
@Service
@RequiredArgsConstructor
public class StudentService {
    private final StudentRepository students;
    private final ExamSessionRepository sessions;
    private final ExamRegistrationRepository registrations;
    private final AttendanceRecordRepository records;
    private final SessionService sessionService;
    private final RulesService rules;
    private final AuditService audit;

    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter HMS = DateTimeFormatter.ofPattern("HH:mm:ss");

    public Student me(UserPrincipal p) {
        return students.findByUserId(p.id()).orElseThrow(() -> ApiException.forbidden("NO_STUDENT_PROFILE", "No student profile is linked to this account."));
    }

    @Transactional(readOnly = true)
    public List<StudentExamDto> exams(UserPrincipal p) {
        Student st = me(p);
        List<ExamRegistration> regs = registrations.findByStudentId(st.getId());
        Map<Long, AttendanceRecord> byReg = records.findByRegistrationIdIn(regs.stream().map(ExamRegistration::getId).toList())
                .stream().collect(Collectors.toMap(a -> a.getRegistration().getId(), Function.identity()));
        Map<Long, long[]> counts = sessionService.counts(regs.stream().map(r -> r.getSession().getId()).toList());
        boolean codeRequired = rules.get().isRequireCheckInCode();
        LocalDateTime now = LocalDateTime.now();
        return regs.stream().map(r -> {
            ExamSession s = r.getSession();
            AttendanceRecord a = byReg.get(r.getId());
            String msg = a != null ? null : windowProblem(s, now);
            return new StudentExamDto(Mapper.session(s, false, counts.getOrDefault(s.getId(), new long[4])),
                    Mapper.attendance(a), a == null && msg == null, msg, s.checkInOpensAt(), s.deadlineDateTime(), codeRequired);
        }).toList();
    }

    @Transactional(readOnly = true)
    public StudentExamDto exam(UserPrincipal p, Long sessionId) {
        return exams(p).stream().filter(e -> e.session().id().equals(sessionId)).findFirst()
                .orElseThrow(() -> ApiException.forbidden("NOT_REGISTERED", "You are not registered for this examination."));
    }

    /** Null when scanning is allowed now, otherwise the reason it is not. */
    private static String windowProblem(ExamSession s, LocalDateTime now) {
        if (s.getStatus() == SessionStatus.CLOSED) return "This examination session is closed.";
        if (s.getStatus() == SessionStatus.SCHEDULED) return "Check-in has not been opened by the administration yet.";
        if (now.isBefore(s.checkInOpensAt())) return "Check-in opens at " + s.checkInOpensAt().format(HM) + ".";
        if (now.isAfter(s.deadlineDateTime())) return "The attendance deadline (" + s.getAttendanceDeadline().format(HM) + ") has passed.";
        return null;
    }

    /**
     * Verifies the card, the student, the class, the registration and the session window, then records attendance.
     * The order of the checks follows the specified scanning process.
     */
    @Transactional
    public AttendanceDto scan(UserPrincipal p, ScanRequest req) {
        LocalDateTime now = LocalDateTime.now();  // the original scan time, captured first
        Student me = me(p);
        String card = req.cardUid().trim();

        // 1. verify the student ID card
        Student holder = students.findByCardUidIgnoreCase(card).orElse(null);
        if (holder == null) {
            fail(me, req, "CARD_NOT_RECOGNISED");
            throw ApiException.badRequest("CARD_NOT_RECOGNISED", "This card is not a registered student ID card.");
        }
        if (!holder.getId().equals(me.getId())) {
            fail(me, req, "CARD_NOT_YOURS (card of " + holder.getStudentNumber() + ")");
            throw ApiException.forbidden("CARD_NOT_YOURS", "This ID card belongs to another student. You can only scan your own card.");
        }
        if (!holder.isCardActive()) {
            throw ApiException.forbidden("CARD_INACTIVE", "This ID card has been deactivated. Please contact the administration.");
        }

        // 2. check class and examination registration
        ExamSession s = sessions.findById(req.sessionId()).orElseThrow(() -> ApiException.notFound("Examination session not found."));
        if (!s.getSchoolClass().getId().equals(me.getSchoolClass().getId())) {
            fail(me, req, "WRONG_CLASS");
            throw ApiException.forbidden("WRONG_CLASS", "This examination is for class " + s.getSchoolClass().getCode()
                    + ". You are in class " + me.getSchoolClass().getCode() + " and cannot register attendance here.");
        }
        ExamRegistration reg = registrations.findByStudentIdAndSessionId(me.getId(), s.getId()).orElse(null);
        if (reg == null) {
            fail(me, req, "NOT_REGISTERED");
            throw ApiException.forbidden("NOT_REGISTERED", "You are not registered for the " + s.getSubject().getCode() + " examination.");
        }

        // duplicate scans are refused; the first scan is kept unchanged
        AttendanceRecord existing = records.findBySessionIdAndStudentId(s.getId(), me.getId()).orElse(null);
        if (existing != null) {
            throw ApiException.conflict("DUPLICATE_SCAN", existing.getScannedAt() == null
                    ? "Your attendance for this examination is already recorded as " + existing.getAttendanceStatus() + "."
                    : "Already recorded at " + existing.getScannedAt().format(HMS) + " as " + existing.getAttendanceStatus() + ".");
        }

        // 3. check the active session and its time window
        String problem = windowProblem(s, now);
        if (problem != null) throw ApiException.conflict("SESSION_NOT_OPEN", problem);
        if (rules.get().isRequireCheckInCode()
                && (req.checkInCode() == null || !req.checkInCode().trim().equalsIgnoreCase(s.getCheckInCode()))) {
            fail(me, req, "WRONG_CHECK_IN_CODE");
            throw ApiException.forbidden("WRONG_CHECK_IN_CODE", "The examination room code is wrong. Use the code shown by your supervisor.");
        }

        // 4. record Present or Late
        int minutesLate = (int) Math.max(0, Duration.between(s.startDateTime(), now).toMinutes());
        boolean late = minutesLate >= s.getLateThresholdMinutes();
        AttendanceRecord a = new AttendanceRecord();
        a.setSession(s);
        a.setStudent(me);
        a.setRegistration(reg);
        a.setAttendanceStatus(late ? AttendanceStatus.LATE : AttendanceStatus.PRESENT);
        a.setLateRequestStatus(late ? LateRequestStatus.NOT_SUBMITTED : LateRequestStatus.NOT_REQUIRED);
        a.setScannedAt(now);
        a.setCreatedAt(now);
        a.setMinutesLate(late ? minutesLate : 0);
        a.setScannedCardUid(card);
        a.setClientIp(AuditService.clientIp());
        a.setUserAgent(AuditService.userAgent());
        try {
            records.saveAndFlush(a);
        } catch (DataIntegrityViolationException e) {  // two scans at the same instant
            throw ApiException.conflict("DUPLICATE_SCAN", "Your attendance for this examination is already recorded.");
        }
        audit.log("ATTENDANCE_SCANNED", "AttendanceRecord", a.getId(),
                me.getStudentNumber() + " " + a.getAttendanceStatus() + " for " + s.getSubject().getCode() + " session " + s.getId()
                        + (late ? " (" + minutesLate + " min late)" : ""));
        return Mapper.attendance(a);
    }

    private void fail(Student me, ScanRequest req, String reason) {
        // Failed attempts are rolled back with the transaction, so log them in the application log instead.
        org.slf4j.LoggerFactory.getLogger(StudentService.class)
                .warn("Scan refused: student={} session={} reason={}", me.getStudentNumber(), req.sessionId(), reason);
    }
}

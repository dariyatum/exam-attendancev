package com.exam.attendance.service;

import com.exam.attendance.domain.*;
import com.exam.attendance.domain.Enums.*;
import com.exam.attendance.dto.Dtos.*;
import com.exam.attendance.repo.*;
import com.exam.attendance.security.CurrentUser;
import com.exam.attendance.security.UserPrincipal;
import com.exam.attendance.web.ApiException;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Examination sessions: scheduling, activation, closing, registrations and rosters. */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionService {
    private final ExamSessionRepository sessions;
    private final ExamRegistrationRepository registrations;
    private final AttendanceRecordRepository records;
    private final SubjectRepository subjects;
    private final SchoolClassRepository classes;
    private final TeacherRepository teachers;
    private final StudentRepository students;
    private final UserRepository users;
    private final RulesService rules;
    private final AuditService audit;
    private final NotificationService notifications;

    private static final SecureRandom RNG = new SecureRandom();
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    public record SessionFilter(LocalDate date, LocalDate dateFrom, LocalDate dateTo, Long classId, Long subjectId, SessionStatus status) {}

    // ------------------------------------------------------------------ reading
    public ExamSession find(Long id) {
        return sessions.findById(id).orElseThrow(() -> ApiException.notFound("Examination session not found."));
    }

    /** {registered, present, late, absent} for each session id. */
    public Map<Long, long[]> counts(Collection<Long> ids) {
        Map<Long, long[]> m = new HashMap<>();
        if (ids.isEmpty()) return m;
        for (Object[] r : registrations.countBySessions(ids)) m.computeIfAbsent((Long) r[0], k -> new long[4])[0] = (Long) r[1];
        for (Object[] r : records.countBySessionAndStatus(ids)) {
            long[] c = m.computeIfAbsent((Long) r[0], k -> new long[4]);
            switch ((AttendanceStatus) r[1]) {
                case PRESENT -> c[1] = (Long) r[2];
                case LATE -> c[2] = (Long) r[2];
                case ABSENT -> c[3] = (Long) r[2];
            }
        }
        return m;
    }

    public List<SessionDto> toDtos(List<ExamSession> list, boolean includeCode) {
        Map<Long, long[]> c = counts(list.stream().map(ExamSession::getId).toList());
        return list.stream().map(s -> Mapper.session(s, includeCode, c.getOrDefault(s.getId(), new long[4]))).toList();
    }

    public SessionDto toDto(ExamSession s, boolean includeCode) { return toDtos(List.of(s), includeCode).get(0); }

    public boolean isSupervisor(ExamSession s, UserPrincipal p) {
        return s.getSupervisor() != null && s.getSupervisor().getUser().getId().equals(p.id());
    }

    /** Admin and office see every session; a teacher only the sessions they supervise. */
    public void checkStaffAccess(ExamSession s, UserPrincipal p) {
        if (p.is(RoleName.ADMIN) || p.is(RoleName.OFFICE)) return;
        if (p.is(RoleName.TEACHER) && isSupervisor(s, p)) return;
        throw ApiException.forbidden("NOT_YOUR_SESSION", "You are not assigned to this examination session.");
    }

    @Transactional(readOnly = true)
    public List<SessionDto> search(SessionFilter f, UserPrincipal p) {
        Specification<ExamSession> spec = (root, q, cb) -> {
            if (q.getResultType() != Long.class && q.getResultType() != long.class) {
                root.fetch("subject");
                root.fetch("schoolClass");
                root.fetch("supervisor", JoinType.LEFT).fetch("user", JoinType.LEFT);
            }
            List<Predicate> ps = new ArrayList<>();
            if (f.date() != null) ps.add(cb.equal(root.get("examDate"), f.date()));
            if (f.dateFrom() != null) ps.add(cb.greaterThanOrEqualTo(root.get("examDate"), f.dateFrom()));
            if (f.dateTo() != null) ps.add(cb.lessThanOrEqualTo(root.get("examDate"), f.dateTo()));
            if (f.classId() != null) ps.add(cb.equal(root.get("schoolClass").get("id"), f.classId()));
            if (f.subjectId() != null) ps.add(cb.equal(root.get("subject").get("id"), f.subjectId()));
            if (f.status() != null) ps.add(cb.equal(root.get("status"), f.status()));
            if (p.is(RoleName.TEACHER)) {
                ps.add(cb.equal(root.join("supervisor", JoinType.LEFT).join("user", JoinType.LEFT).get("id"), p.id()));
            }
            return cb.and(ps.toArray(Predicate[]::new));
        };
        List<ExamSession> list = sessions.findAll(spec, Sort.by(Sort.Order.desc("examDate"), Sort.Order.asc("startTime")));
        return toDtos(list, true);
    }

    @Transactional(readOnly = true)
    public SessionDetail detail(Long id, UserPrincipal p) {
        ExamSession s = find(id);
        checkStaffAccess(s, p);
        return new SessionDetail(toDto(s, true), roster(s), LocalDateTime.now());
    }

    public List<ReportRow> roster(ExamSession s) {
        List<ExamRegistration> regs = registrations.findBySessionId(s.getId());
        Map<Long, AttendanceRecord> byReg = records.findByRegistrationIdIn(regs.stream().map(ExamRegistration::getId).toList())
                .stream().collect(Collectors.toMap(a -> a.getRegistration().getId(), Function.identity()));
        return regs.stream().map(r -> Mapper.row(r, byReg.get(r.getId()))).toList();
    }

    // ------------------------------------------------------------------ admin: create / update
    @Transactional
    public SessionDto create(SessionRequest req) {
        ExamSession s = new ExamSession();
        apply(s, req);
        if (s.endDateTime().isBefore(LocalDateTime.now())) {
            throw ApiException.badRequest("IN_PAST", "This examination would already be over. Check the date and times.");
        }
        s.setCheckInCode(newCode());
        s.setStatus(SessionStatus.SCHEDULED);
        s.setCreatedBy(users.getReferenceById(CurrentUser.get().id()));
        sessions.save(s);
        audit.log("SESSION_CREATED", "ExamSession", s.getId(), describe(s));
        return toDto(s, true);
    }

    @Transactional
    public SessionDto update(Long id, SessionRequest req) {
        ExamSession s = find(id);
        if (s.getStatus() != SessionStatus.SCHEDULED) {
            throw ApiException.conflict("NOT_EDITABLE", "Only scheduled examinations can be edited. This one is " + s.getStatus().name().toLowerCase() + ".");
        }
        if (!s.getSchoolClass().getId().equals(req.classId()) && registrations.countBySessionId(id) > 0) {
            throw ApiException.conflict("HAS_REGISTRATIONS", "Remove the registered students before changing the class.");
        }
        String before = describe(s);
        apply(s, req);
        audit.log("SESSION_UPDATED", "ExamSession", id, "Before: " + before + " | After: " + describe(s));
        return toDto(s, true);
    }

    private void apply(ExamSession s, SessionRequest req) {
        AttendanceRules r = rules.get();
        Subject subject = subjects.findById(req.subjectId()).orElseThrow(() -> ApiException.badRequest("BAD_SUBJECT", "Unknown subject."));
        SchoolClass cls = classes.findById(req.classId()).orElseThrow(() -> ApiException.badRequest("BAD_CLASS", "Unknown class."));
        Teacher sup = req.supervisorId() == null ? null
                : teachers.findById(req.supervisorId()).orElseThrow(() -> ApiException.badRequest("BAD_TEACHER", "Unknown supervisor."));
        if (!req.endTime().isAfter(req.startTime())) {
            throw ApiException.badRequest("BAD_TIMES", "The end time must be after the start time.");
        }
        LocalTime deadline = req.attendanceDeadline();
        if (deadline == null) {
            LocalTime d = req.startTime().plusMinutes(r.getDeadlineMinutesAfterStart());
            deadline = d.isAfter(req.endTime()) || d.isBefore(req.startTime()) ? req.endTime() : d;
        }
        if (deadline.isBefore(req.startTime()) || deadline.isAfter(req.endTime())) {
            throw ApiException.badRequest("BAD_DEADLINE", "The attendance deadline must be between the start and end times.");
        }
        int threshold = req.lateThresholdMinutes() == null ? r.getLateThresholdMinutes() : req.lateThresholdMinutes();
        int opens = req.checkInOpensMinutes() == null ? r.getCheckInOpensMinutes() : req.checkInOpensMinutes();
        if (sessions.countOverlapping(cls.getId(), req.examDate(), req.startTime(), req.endTime(), s.getId()) > 0) {
            throw ApiException.conflict("CLASS_BUSY", cls.getCode() + " already has an examination at that time on " + req.examDate() + ".");
        }
        s.setSubject(subject);
        s.setSchoolClass(cls);
        s.setSupervisor(sup);
        s.setExamDate(req.examDate());
        s.setStartTime(req.startTime());
        s.setEndTime(req.endTime());
        s.setAttendanceDeadline(deadline);
        s.setLateThresholdMinutes(threshold);
        s.setCheckInOpensMinutes(opens);
        s.setRoom(req.room() == null || req.room().isBlank() ? null : req.room().trim());
    }

    private String newCode() {
        for (int i = 0; i < 50; i++) {
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < 6; j++) sb.append(CODE_CHARS.charAt(RNG.nextInt(CODE_CHARS.length())));
            if (!sessions.existsByCheckInCode(sb.toString())) return sb.toString();
        }
        throw new IllegalStateException("Could not generate a unique check-in code");
    }

    public String newCodeForSeed() { return newCode(); }

    private static String describe(ExamSession s) {
        return s.getSubject().getCode() + " / " + s.getSchoolClass().getCode() + " on " + s.getExamDate() + " "
                + s.getStartTime() + "-" + s.getEndTime() + " (deadline " + s.getAttendanceDeadline() + ", late after "
                + s.getLateThresholdMinutes() + " min" + (s.getRoom() == null ? "" : ", room " + s.getRoom())
                + (s.getSupervisor() == null ? "" : ", supervisor " + s.getSupervisor().getUser().getFullName()) + ")";
    }

    // ------------------------------------------------------------------ admin: activate / close
    @Transactional
    public SessionDto activate(Long id) {
        ExamSession s = find(id);
        if (s.getStatus() != SessionStatus.SCHEDULED) {
            throw ApiException.conflict("BAD_STATUS", "Only a scheduled examination can be activated.");
        }
        if (s.endDateTime().isBefore(LocalDateTime.now())) {
            throw ApiException.conflict("ALREADY_ENDED", "This examination has already ended; it can only be closed.");
        }
        s.setStatus(SessionStatus.ACTIVE);
        s.setActivatedAt(LocalDateTime.now());
        audit.log("SESSION_ACTIVATED", "ExamSession", id, describe(s));
        for (ExamRegistration r : registrations.findBySessionId(id)) {
            notifications.notify(r.getStudent().getUser(), "Check-in open: " + s.getSubject().getName(),
                    "Scan your student ID card for the " + s.getSubject().getCode() + " examination on " + s.getExamDate()
                            + " at " + s.getStartTime() + (s.getRoom() == null ? "" : " in room " + s.getRoom()) + ".",
                    "/student/scan/" + id);
        }
        return toDto(s, true);
    }

    @Transactional
    public SessionDto close(Long id) {
        ExamSession s = find(id);
        int absent = closeInternal(s, users.getReferenceById(CurrentUser.get().id()));
        audit.log("SESSION_CLOSED", "ExamSession", id, describe(s) + " - " + absent + " student(s) marked Absent");
        return toDto(s, true);
    }

    /** Marks every registered student without a valid scan as Absent and closes the session. */
    private int closeInternal(ExamSession s, User actor) {
        if (s.getStatus() == SessionStatus.CLOSED) throw ApiException.conflict("BAD_STATUS", "This examination is already closed.");
        int absent = 0;
        List<ExamRegistration> regs = registrations.findBySessionId(s.getId());
        Set<Long> recorded = records.findByRegistrationIdIn(regs.stream().map(ExamRegistration::getId).toList())
                .stream().map(a -> a.getRegistration().getId()).collect(Collectors.toSet());
        for (ExamRegistration r : regs) {
            if (recorded.contains(r.getId())) continue;
            AttendanceRecord a = new AttendanceRecord();
            a.setSession(s);
            a.setStudent(r.getStudent());
            a.setRegistration(r);
            a.setAttendanceStatus(AttendanceStatus.ABSENT);
            a.setLateRequestStatus(LateRequestStatus.NOT_REQUIRED);
            a.setRecordedBy(actor);
            records.save(a);
            notifications.notify(r.getStudent().getUser(), "Marked absent: " + s.getSubject().getName(),
                    "You did not scan your ID card for the " + s.getSubject().getCode() + " examination on " + s.getExamDate()
                            + ", so you were recorded as Absent.", "/student/history");
            absent++;
        }
        s.setStatus(SessionStatus.CLOSED);
        s.setClosedAt(LocalDateTime.now());
        return absent;
    }

    /** Called by the scheduler: closes active sessions whose end time has passed (if the rule is on). */
    @Transactional
    public void closeExpired() {
        if (!rules.get().isAutoCloseAtEnd()) return;
        LocalDateTime now = LocalDateTime.now();
        for (ExamSession s : sessions.findByStatus(SessionStatus.ACTIVE)) {
            if (s.endDateTime().isBefore(now)) {
                int absent = closeInternal(s, null);
                audit.log("SESSION_AUTO_CLOSED", "ExamSession", s.getId(), describe(s) + " - " + absent + " student(s) marked Absent");
                log.info("Auto-closed session {} ({} absent)", s.getId(), absent);
            }
        }
    }

    // ------------------------------------------------------------------ registrations
    @Transactional(readOnly = true)
    public List<RegistrationDto> listRegistrations(Long sessionId) {
        ExamSession s = find(sessionId);
        List<ExamRegistration> regs = registrations.findBySessionId(s.getId());
        Map<Long, AttendanceStatus> st = records.findByRegistrationIdIn(regs.stream().map(ExamRegistration::getId).toList())
                .stream().collect(Collectors.toMap(a -> a.getRegistration().getId(), AttendanceRecord::getAttendanceStatus));
        return regs.stream().map(r -> new RegistrationDto(r.getId(), r.getStudent().getId(), r.getStudent().getUser().getFullName(),
                r.getStudent().getStudentNumber(), r.getStudent().getSchoolClass().getCode(), r.getRegisteredAt(), st.get(r.getId()))).toList();
    }

    @Transactional
    public List<RegistrationDto> register(Long sessionId, RegistrationRequest req) {
        ExamSession s = find(sessionId);
        if (s.getStatus() == SessionStatus.CLOSED) throw ApiException.conflict("CLOSED", "This examination is closed.");
        List<Student> list = req.wholeClass() ? students.findAllByClass(s.getSchoolClass().getId())
                : students.findAllById(req.studentIds() == null ? List.of() : req.studentIds());
        if (list.isEmpty()) throw ApiException.badRequest("NO_STUDENTS", "Choose at least one student.");
        User actor = users.getReferenceById(CurrentUser.get().id());
        int added = 0;
        for (Student st : list) {
            if (!st.getSchoolClass().getId().equals(s.getSchoolClass().getId())) {
                throw ApiException.badRequest("WRONG_CLASS", st.getUser().getFullName() + " is in " + st.getSchoolClass().getCode()
                        + ", but this examination is for " + s.getSchoolClass().getCode() + ".");
            }
            if (registrations.existsByStudentIdAndSessionId(st.getId(), s.getId())) continue;
            ExamRegistration r = new ExamRegistration();
            r.setStudent(st);
            r.setSession(s);
            r.setRegisteredBy(actor);
            registrations.save(r);
            added++;
        }
        audit.log("STUDENTS_REGISTERED", "ExamSession", sessionId, added + " student(s) registered for " + describe(s));
        return listRegistrations(sessionId);
    }

    @Transactional
    public void unregister(Long sessionId, Long registrationId) {
        ExamRegistration r = registrations.findById(registrationId)
                .filter(x -> x.getSession().getId().equals(sessionId))
                .orElseThrow(() -> ApiException.notFound("Registration not found."));
        if (r.getSession().getStatus() == SessionStatus.CLOSED || records.existsBySessionIdAndStudentId(sessionId, r.getStudent().getId())) {
            throw ApiException.conflict("HAS_ATTENDANCE", "This student already has an attendance record for this examination.");
        }
        registrations.delete(r);
        audit.log("STUDENT_UNREGISTERED", "ExamSession", sessionId,
                r.getStudent().getStudentNumber() + " removed from " + describe(r.getSession()));
    }
}

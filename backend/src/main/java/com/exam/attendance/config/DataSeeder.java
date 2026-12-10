package com.exam.attendance.config;

import com.exam.attendance.domain.*;
import com.exam.attendance.domain.Enums.*;
import com.exam.attendance.repo.*;
import com.exam.attendance.service.SessionService;
import com.exam.attendance.service.UserAdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Fills an empty database with demo accounts, classes, subjects and examinations so the system can be tried at once.
 * Runs only when there are no users. Disable with SEED_DEMO_DATA=false.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements ApplicationRunner {
    private final UserRepository users;
    private final RoleRepository roles;
    private final StudentRepository students;
    private final TeacherRepository teachers;
    private final SchoolClassRepository classes;
    private final SubjectRepository subjects;
    private final ExamSessionRepository sessions;
    private final ExamRegistrationRepository registrations;
    private final AttendanceRecordRepository records;
    private final LateRequestRepository requests;
    private final ApprovalHistoryRepository history;
    private final PasswordEncoder encoder;
    private final SessionService sessionService;
    private final UserAdminService userAdmin;

    @Value("${app.seed-demo-data}")
    private boolean enabled;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled || users.count() > 0) return;
        log.info("Seeding demo data");

        User admin = user("admin", "System Administrator", RoleName.ADMIN, "Admin@123");
        User office = user("office", "Academic Office (Ms. Sreymom Chea)", RoleName.OFFICE, "Office@123");
        Teacher t1 = teacher("teacher1", "Mr. Vannak Sok", "T-001", "Computer Science");
        Teacher t2 = teacher("teacher2", "Ms. Bopha Lim", "T-002", "Mathematics");

        SchoolClass a = schoolClass("CS-Y2-A", "Computer Science Year 2 - Group A");
        SchoolClass b = schoolClass("CS-Y2-B", "Computer Science Year 2 - Group B");

        Subject db = subject("DB201", "Database Systems");
        Subject se = subject("SE202", "Software Engineering");
        Subject net = subject("CN203", "Computer Networks");
        Subject math = subject("MA204", "Discrete Mathematics");

        String[] namesA = {"Dara Chan", "Sokha Heng", "Vanna Keo", "Rithy Phan", "Malis Ouk", "Sovann Meas"};
        String[] namesB = {"Pisey Seng", "Kunthea Tep", "Vibol Yim", "Rotha Chea", "Nary Kim", "Sophal Ly"};
        List<Student> classA = new ArrayList<>(), classB = new ArrayList<>();
        for (int i = 0; i < namesA.length; i++) classA.add(student(String.format("s2a%02d", i + 1), namesA[i], String.format("STU-2026-A%03d", i + 1), a));
        for (int i = 0; i < namesB.length; i++) classB.add(student(String.format("s2b%02d", i + 1), namesB[i], String.format("STU-2026-B%03d", i + 1), b));

        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        LocalDate today = now.toLocalDate();

        // Yesterday (closed): shows Present, Late + Pending, Late + Approved, Late + not submitted, and Absent.
        ExamSession past = session(math, a, t2, today.minusDays(1), LocalTime.of(8, 0), LocalTime.of(10, 0), "B-201", admin);
        List<ExamRegistration> pastRegs = registerAll(past, classA, admin);
        LocalDateTime start = past.startDateTime();
        AttendanceRecord p1 = record(past, pastRegs.get(0), AttendanceStatus.PRESENT, start.minusMinutes(10), 0);
        record(past, pastRegs.get(1), AttendanceStatus.PRESENT, start.plusMinutes(3), 0);
        AttendanceRecord late1 = record(past, pastRegs.get(2), AttendanceStatus.LATE, start.plusMinutes(22), 22);
        AttendanceRecord late2 = record(past, pastRegs.get(3), AttendanceStatus.LATE, start.plusMinutes(31), 31);
        record(past, pastRegs.get(4), AttendanceStatus.LATE, start.plusMinutes(17), 17);
        record(past, pastRegs.get(5), AttendanceStatus.ABSENT, null, 0);
        lateRequest(late1, "My motorbike had a flat tyre on the way to campus. I have a receipt from the repair shop.", null, null);
        lateRequest(late2, "I was at the hospital with my mother this morning; the doctor's letter is attached at the office.",
                office, "Hospital letter checked and confirmed.");
        past.setStatus(SessionStatus.CLOSED);
        past.setActivatedAt(start.minusMinutes(30));
        past.setClosedAt(past.endDateTime());
        p1.getId();

        // Today, class A: started 20 minutes ago, so a scan now is Late (needs an explanation).
        ExamSession lateNow = session(db, a, t1, today, now.minusMinutes(20).toLocalTime(), now.plusMinutes(100).toLocalTime(), "A-105", admin);
        registerAll(lateNow, classA, admin);
        activate(lateNow, now.minusMinutes(40));

        // Today, class B: starts in 5 minutes, so a scan now is Present.
        ExamSession onTime = session(net, b, t1, today, now.plusMinutes(5).toLocalTime(), now.plusMinutes(125).toLocalTime(), "A-106", admin);
        registerAll(onTime, classB, admin);
        activate(onTime, now.minusMinutes(10));

        // Tomorrow, both classes, still scheduled.
        ExamSession tomorrowA = session(se, a, t2, today.plusDays(1), LocalTime.of(8, 0), LocalTime.of(10, 0), "B-202", admin);
        registerAll(tomorrowA, classA, admin);
        ExamSession tomorrowB = session(se, b, t2, today.plusDays(1), LocalTime.of(13, 30), LocalTime.of(15, 30), "B-202", admin);
        registerAll(tomorrowB, classB, admin);

        log.info("Demo data ready: admin/Admin@123, office/Office@123, teacher1/Teacher@123, s2a01/Student@123 (class A), s2b01/Student@123 (class B)");
    }

    // ------------------------------------------------------------------ helpers
    private User user(String username, String name, RoleName role, String password) {
        User u = new User();
        u.setUsername(username);
        u.setFullName(name);
        u.setRole(roles.findByName(role).orElseThrow());
        u.setPasswordHash(encoder.encode(password));
        return users.save(u);
    }

    private Teacher teacher(String username, String name, String staffNo, String dept) {
        Teacher t = new Teacher();
        t.setUser(user(username, name, RoleName.TEACHER, "Teacher@123"));
        t.setStaffNumber(staffNo);
        t.setDepartment(dept);
        return teachers.save(t);
    }

    private Student student(String username, String name, String number, SchoolClass c) {
        Student s = new Student();
        s.setUser(user(username, name, RoleName.STUDENT, "Student@123"));
        s.setStudentNumber(number);
        s.setCardUid(userAdmin.newCardUid());
        s.setSchoolClass(c);
        return students.save(s);
    }

    private SchoolClass schoolClass(String code, String name) {
        SchoolClass c = new SchoolClass();
        c.setCode(code);
        c.setName(name);
        c.setAcademicYear("2026-2027");
        return classes.save(c);
    }

    private Subject subject(String code, String name) {
        Subject s = new Subject();
        s.setCode(code);
        s.setName(name);
        return subjects.save(s);
    }

    private ExamSession session(Subject subject, SchoolClass c, Teacher sup, LocalDate date, LocalTime start, LocalTime end, String room, User by) {
        if (!end.isAfter(start)) end = LocalTime.of(23, 59);  // demo sessions created close to midnight
        ExamSession s = new ExamSession();
        s.setSubject(subject);
        s.setSchoolClass(c);
        s.setSupervisor(sup);
        s.setExamDate(date);
        s.setStartTime(start);
        s.setEndTime(end);
        LocalTime deadline = start.plusMinutes(60);
        s.setAttendanceDeadline(deadline.isAfter(end) || deadline.isBefore(start) ? end : deadline);
        s.setLateThresholdMinutes(15);
        s.setCheckInOpensMinutes(30);
        s.setRoom(room);
        s.setCheckInCode(sessionService.newCodeForSeed());
        s.setCreatedBy(by);
        return sessions.saveAndFlush(s);
    }

    private void activate(ExamSession s, LocalDateTime at) {
        s.setStatus(SessionStatus.ACTIVE);
        s.setActivatedAt(at);
    }

    private List<ExamRegistration> registerAll(ExamSession s, List<Student> list, User by) {
        List<ExamRegistration> out = new ArrayList<>();
        for (Student st : list) {
            ExamRegistration r = new ExamRegistration();
            r.setStudent(st);
            r.setSession(s);
            r.setRegisteredBy(by);
            out.add(registrations.save(r));
        }
        return out;
    }

    private AttendanceRecord record(ExamSession s, ExamRegistration reg, AttendanceStatus status, LocalDateTime at, int minutesLate) {
        AttendanceRecord a = new AttendanceRecord();
        a.setSession(s);
        a.setStudent(reg.getStudent());
        a.setRegistration(reg);
        a.setAttendanceStatus(status);
        a.setLateRequestStatus(status == AttendanceStatus.LATE ? LateRequestStatus.NOT_SUBMITTED : LateRequestStatus.NOT_REQUIRED);
        a.setScannedAt(at);
        a.setMinutesLate(minutesLate);
        a.setScannedCardUid(at == null ? null : reg.getStudent().getCardUid());
        if (at != null) a.setCreatedAt(at);
        return records.save(a);
    }

    private void lateRequest(AttendanceRecord a, String explanation, User reviewer, String comment) {
        User student = a.getStudent().getUser();
        LateRequest r = new LateRequest();
        r.setAttendanceRecord(a);
        r.setExplanation(explanation);
        r.setSubmissionChannel(SubmissionChannel.ONLINE);
        r.setSubmittedBy(student);
        r.setSubmittedAt(a.getScannedAt().plusMinutes(2));
        r.setStatus(LateRequestStatus.PENDING);
        requests.save(r);
        hist(r, "SUBMITTED", LateRequestStatus.NOT_SUBMITTED, LateRequestStatus.PENDING, null, student, r.getSubmittedAt());
        a.setLateRequestStatus(LateRequestStatus.PENDING);
        if (reviewer != null) {
            r.setStatus(LateRequestStatus.APPROVED);
            r.setReviewedBy(reviewer);
            r.setReviewedAt(r.getSubmittedAt().plusHours(3));
            r.setReviewComment(comment);
            a.setLateRequestStatus(LateRequestStatus.APPROVED);
            hist(r, "APPROVED", LateRequestStatus.PENDING, LateRequestStatus.APPROVED, comment, reviewer, r.getReviewedAt());
        }
    }

    private void hist(LateRequest r, String action, LateRequestStatus from, LateRequestStatus to, String comment, User actor, LocalDateTime at) {
        ApprovalHistory h = new ApprovalHistory();
        h.setRequest(r);
        h.setAction(action);
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setComment(comment);
        h.setActor(actor);
        h.setCreatedAt(at);
        history.save(h);
    }
}

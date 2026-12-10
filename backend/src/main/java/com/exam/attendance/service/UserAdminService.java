package com.exam.attendance.service;

import com.exam.attendance.domain.*;
import com.exam.attendance.domain.Enums.RoleName;
import com.exam.attendance.dto.Dtos.*;
import com.exam.attendance.repo.*;
import com.exam.attendance.security.CurrentUser;
import com.exam.attendance.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;

/** System administrator: accounts, roles, students, teachers, classes and subjects. */
@Service
@RequiredArgsConstructor
public class UserAdminService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final StudentRepository students;
    private final TeacherRepository teachers;
    private final SchoolClassRepository classes;
    private final SubjectRepository subjects;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    private static final SecureRandom RNG = new SecureRandom();

    public UserDto dto(User u) {
        Student s = u.roleName() == RoleName.STUDENT ? students.findByUserId(u.getId()).orElse(null) : null;
        Teacher t = u.roleName() == RoleName.TEACHER ? teachers.findByUserId(u.getId()).orElse(null) : null;
        return Mapper.user(u, s, t);
    }

    @Transactional(readOnly = true)
    public List<UserDto> list(RoleName role, String q, Long classId) {
        String like = q == null ? "" : q.trim().toLowerCase();
        return users.findAllByRoleOrdered(role).stream()
                .filter(u -> like.isEmpty() || u.getFullName().toLowerCase().contains(like) || u.getUsername().toLowerCase().contains(like))
                .map(this::dto)
                .filter(d -> classId == null || classId.equals(d.classId()))
                .filter(d -> like.isEmpty() || d.studentNumber() == null || true)
                .toList();
    }

    @Transactional
    public UserDto create(CreateUserRequest req) {
        String username = req.username().trim().toLowerCase();
        if (users.existsByUsernameIgnoreCase(username)) throw ApiException.conflict("USERNAME_TAKEN", "That username is already taken.");
        User u = new User();
        u.setUsername(username);
        u.setFullName(req.fullName().trim());
        u.setEmail(blank(req.email()));
        u.setRole(roles.findByName(req.role()).orElseThrow());
        u.setPasswordHash(encoder.encode(req.password()));
        users.save(u);
        if (req.role() == RoleName.STUDENT) {
            if (req.studentNumber() == null || req.studentNumber().isBlank() || req.classId() == null) {
                throw ApiException.badRequest("STUDENT_FIELDS", "A student needs a student ID number and a class.");
            }
            if (students.existsByStudentNumberIgnoreCase(req.studentNumber().trim())) {
                throw ApiException.conflict("STUDENT_NUMBER_TAKEN", "That student ID number is already used.");
            }
            Student s = new Student();
            s.setUser(u);
            s.setStudentNumber(req.studentNumber().trim().toUpperCase());
            s.setSchoolClass(classes.findById(req.classId()).orElseThrow(() -> ApiException.badRequest("BAD_CLASS", "Unknown class.")));
            s.setCardUid(newCardUid());
            students.save(s);
        } else if (req.role() == RoleName.TEACHER) {
            if (req.staffNumber() == null || req.staffNumber().isBlank()) throw ApiException.badRequest("TEACHER_FIELDS", "A teacher needs a staff number.");
            if (teachers.existsByStaffNumberIgnoreCase(req.staffNumber().trim())) throw ApiException.conflict("STAFF_NUMBER_TAKEN", "That staff number is already used.");
            Teacher t = new Teacher();
            t.setUser(u);
            t.setStaffNumber(req.staffNumber().trim().toUpperCase());
            t.setDepartment(blank(req.department()));
            teachers.save(t);
        }
        audit.log("USER_CREATED", "User", u.getId(), username + " as " + req.role());
        return dto(u);
    }

    @Transactional
    public UserDto update(Long id, UpdateUserRequest req) {
        User u = find(id);
        if (u.getId().equals(CurrentUser.get().id()) && !req.active()) {
            throw ApiException.badRequest("SELF_DEACTIVATE", "You cannot deactivate your own account.");
        }
        StringBuilder changes = new StringBuilder();
        if (!u.getFullName().equals(req.fullName().trim())) changes.append("name; ");
        if (u.isActive() != req.active()) changes.append(req.active() ? "activated; " : "deactivated; ");
        u.setFullName(req.fullName().trim());
        u.setEmail(blank(req.email()));
        u.setActive(req.active());
        if (u.roleName() == RoleName.STUDENT && req.classId() != null) {
            Student s = students.findByUserId(id).orElseThrow();
            if (!s.getSchoolClass().getId().equals(req.classId())) {
                s.setSchoolClass(classes.findById(req.classId()).orElseThrow(() -> ApiException.badRequest("BAD_CLASS", "Unknown class.")));
                changes.append("class -> ").append(s.getSchoolClass().getCode()).append("; ");
            }
        }
        if (u.roleName() == RoleName.TEACHER) teachers.findByUserId(id).ifPresent(t -> t.setDepartment(blank(req.department())));
        audit.log("USER_UPDATED", "User", id, u.getUsername() + ": " + changes);
        return dto(u);
    }

    @Transactional
    public void resetPassword(Long id, String newPassword) {
        User u = find(id);
        u.setPasswordHash(encoder.encode(newPassword));
        audit.log("PASSWORD_RESET", "User", id, "Password reset for " + u.getUsername());
    }

    /** Issues a replacement ID card. The old card value stops working immediately. */
    @Transactional
    public UserDto newCard(Long userId) {
        Student s = students.findByUserId(userId).orElseThrow(() -> ApiException.badRequest("NOT_STUDENT", "This account is not a student."));
        String old = s.getCardUid();
        s.setCardUid(newCardUid());
        s.setCardActive(true);
        audit.log("CARD_REISSUED", "Student", s.getId(), s.getStudentNumber() + ": " + old + " -> " + s.getCardUid());
        return dto(s.getUser());
    }

    @Transactional
    public UserDto setCardActive(Long userId, boolean active) {
        Student s = students.findByUserId(userId).orElseThrow(() -> ApiException.badRequest("NOT_STUDENT", "This account is not a student."));
        s.setCardActive(active);
        audit.log(active ? "CARD_ACTIVATED" : "CARD_DEACTIVATED", "Student", s.getId(), s.getStudentNumber());
        return dto(s.getUser());
    }

    public String newCardUid() {
        while (true) {
            byte[] b = new byte[5];
            RNG.nextBytes(b);
            String uid = "CARD-" + HexFormat.of().withUpperCase().formatHex(b);
            if (!students.existsByCardUid(uid)) return uid;
        }
    }

    private User find(Long id) { return users.findById(id).orElseThrow(() -> ApiException.notFound("User not found.")); }

    private static String blank(String s) { return s == null || s.isBlank() ? null : s.trim(); }

    // ------------------------------------------------------------------ classes & subjects
    @Transactional(readOnly = true)
    public List<ClassDto> classes() {
        return classes.findAllByOrderByCodeAsc().stream()
                .map(c -> new ClassDto(c.getId(), c.getCode(), c.getName(), c.getAcademicYear(), students.countBySchoolClassId(c.getId()))).toList();
    }

    @Transactional
    public ClassDto saveClass(Long id, ClassRequest req) {
        SchoolClass c = id == null ? new SchoolClass() : classes.findById(id).orElseThrow(() -> ApiException.notFound("Class not found."));
        String code = req.code().trim().toUpperCase();
        if ((id == null || !c.getCode().equalsIgnoreCase(code)) && classes.existsByCodeIgnoreCase(code)) {
            throw ApiException.conflict("CODE_TAKEN", "A class with that code already exists.");
        }
        c.setCode(code);
        c.setName(req.name().trim());
        c.setAcademicYear(blank(req.academicYear()));
        classes.save(c);
        audit.log(id == null ? "CLASS_CREATED" : "CLASS_UPDATED", "SchoolClass", c.getId(), code + " " + c.getName());
        return new ClassDto(c.getId(), c.getCode(), c.getName(), c.getAcademicYear(), id == null ? 0 : students.countBySchoolClassId(id));
    }

    @Transactional(readOnly = true)
    public List<SubjectDto> subjects() { return subjects.findAllByOrderByCodeAsc().stream().map(Mapper::subject).toList(); }

    @Transactional
    public SubjectDto saveSubject(Long id, SubjectRequest req) {
        Subject s = id == null ? new Subject() : subjects.findById(id).orElseThrow(() -> ApiException.notFound("Subject not found."));
        String code = req.code().trim().toUpperCase();
        if ((id == null || !s.getCode().equalsIgnoreCase(code)) && subjects.existsByCodeIgnoreCase(code)) {
            throw ApiException.conflict("CODE_TAKEN", "A subject with that code already exists.");
        }
        s.setCode(code);
        s.setName(req.name().trim());
        subjects.save(s);
        audit.log(id == null ? "SUBJECT_CREATED" : "SUBJECT_UPDATED", "Subject", s.getId(), code + " " + s.getName());
        return Mapper.subject(s);
    }

    @Transactional(readOnly = true)
    public List<TeacherOption> teacherOptions() {
        return teachers.findAllOrdered().stream().filter(t -> t.getUser().isActive())
                .map(t -> new TeacherOption(t.getId(), t.getUser().getFullName(), t.getStaffNumber(), t.getDepartment())).toList();
    }

    @Transactional(readOnly = true)
    public List<StudentOption> studentOptions(Long classId) {
        return students.findAllByClass(classId).stream()
                .map(s -> new StudentOption(s.getId(), s.getUser().getFullName(), s.getStudentNumber(), s.getSchoolClass().getId(), s.getSchoolClass().getCode())).toList();
    }
}

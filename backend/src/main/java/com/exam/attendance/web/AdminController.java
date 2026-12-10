package com.exam.attendance.web;

import com.exam.attendance.domain.Enums.LateRequestStatus;
import com.exam.attendance.domain.Enums.RoleName;
import com.exam.attendance.domain.Enums.SessionStatus;
import com.exam.attendance.dto.Dtos.*;
import com.exam.attendance.repo.*;
import com.exam.attendance.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** System administrator endpoints (the whole /api/admin path requires the ADMIN role). */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {
    private final UserAdminService users;
    private final SessionService sessions;
    private final RulesService rules;
    private final AuditService audit;
    private final UserRepository userRepo;
    private final SchoolClassRepository classRepo;
    private final SubjectRepository subjectRepo;
    private final ExamSessionRepository sessionRepo;
    private final LateRequestRepository requestRepo;

    @GetMapping("/stats")
    @Transactional(readOnly = true)
    public AdminStats stats() {
        return new AdminStats(userRepo.findActiveByRole(RoleName.STUDENT).size(), userRepo.findActiveByRole(RoleName.TEACHER).size(),
                userRepo.findActiveByRole(RoleName.OFFICE).size(), classRepo.count(), subjectRepo.count(),
                sessionRepo.countByExamDate(LocalDate.now()), sessionRepo.countByStatus(SessionStatus.ACTIVE),
                requestRepo.countByStatus(LateRequestStatus.PENDING));
    }

    // users
    @GetMapping("/users")
    public List<UserDto> users(@RequestParam(required = false) RoleName role, @RequestParam(required = false) String q,
                               @RequestParam(required = false) Long classId) {
        return users.list(role, q, classId);
    }

    @PostMapping("/users")
    public UserDto create(@Valid @RequestBody CreateUserRequest req) { return users.create(req); }

    @PutMapping("/users/{id}")
    public UserDto update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest req) { return users.update(id, req); }

    @PostMapping("/users/{id}/password")
    public Map<String, Boolean> resetPassword(@PathVariable Long id, @Valid @RequestBody ResetPasswordRequest req) {
        users.resetPassword(id, req.newPassword());
        return Map.of("ok", true);
    }

    @PostMapping("/users/{id}/new-card")
    public UserDto newCard(@PathVariable Long id) { return users.newCard(id); }

    @PostMapping("/users/{id}/card-active")
    public UserDto cardActive(@PathVariable Long id, @RequestParam boolean active) { return users.setCardActive(id, active); }

    @GetMapping("/students")
    public List<StudentOption> students(@RequestParam(required = false) Long classId) { return users.studentOptions(classId); }

    // classes & subjects
    @GetMapping("/classes")
    public List<ClassDto> classes() { return users.classes(); }

    @PostMapping("/classes")
    public ClassDto createClass(@Valid @RequestBody ClassRequest req) { return users.saveClass(null, req); }

    @PutMapping("/classes/{id}")
    public ClassDto updateClass(@PathVariable Long id, @Valid @RequestBody ClassRequest req) { return users.saveClass(id, req); }

    @GetMapping("/subjects")
    public List<SubjectDto> subjects() { return users.subjects(); }

    @PostMapping("/subjects")
    public SubjectDto createSubject(@Valid @RequestBody SubjectRequest req) { return users.saveSubject(null, req); }

    @PutMapping("/subjects/{id}")
    public SubjectDto updateSubject(@PathVariable Long id, @Valid @RequestBody SubjectRequest req) { return users.saveSubject(id, req); }

    // examination sessions
    @PostMapping("/sessions")
    public SessionDto createSession(@Valid @RequestBody SessionRequest req) { return sessions.create(req); }

    @PutMapping("/sessions/{id}")
    public SessionDto updateSession(@PathVariable Long id, @Valid @RequestBody SessionRequest req) { return sessions.update(id, req); }

    @PostMapping("/sessions/{id}/activate")
    public SessionDto activate(@PathVariable Long id) { return sessions.activate(id); }

    @PostMapping("/sessions/{id}/close")
    public SessionDto close(@PathVariable Long id) { return sessions.close(id); }

    @GetMapping("/sessions/{id}/registrations")
    public List<RegistrationDto> registrations(@PathVariable Long id) { return sessions.listRegistrations(id); }

    @PostMapping("/sessions/{id}/registrations")
    public List<RegistrationDto> register(@PathVariable Long id, @RequestBody RegistrationRequest req) { return sessions.register(id, req); }

    @DeleteMapping("/sessions/{id}/registrations/{regId}")
    public Map<String, Boolean> unregister(@PathVariable Long id, @PathVariable Long regId) {
        sessions.unregister(id, regId);
        return Map.of("ok", true);
    }

    // rules & audit
    @GetMapping("/rules")
    public RulesDto rules() { return rules.dto(); }

    @PutMapping("/rules")
    public RulesDto updateRules(@Valid @RequestBody RulesDto req) { return rules.update(req); }

    @GetMapping("/audit-logs")
    public PageDto<AuditDto> audit(@RequestParam(required = false) String action, @RequestParam(required = false) String q,
                                   @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return audit.search(action, q, page, size);
    }
}

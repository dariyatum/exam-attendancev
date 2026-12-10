package com.exam.attendance.web;

import com.exam.attendance.dto.Dtos.*;
import com.exam.attendance.security.CurrentUser;
import com.exam.attendance.service.AuthService;
import com.exam.attendance.service.NotificationService;
import com.exam.attendance.service.RulesService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService auth;
    private final NotificationService notifications;
    private final RulesService rules;

    @GetMapping("/health")
    public Map<String, String> health() { return Map.of("status", "ok"); }

    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) { return auth.login(req); }

    @GetMapping("/me")
    public UserDto me() { return auth.me(CurrentUser.get()); }

    @PostMapping("/me/password")
    public Map<String, Boolean> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        auth.changePassword(CurrentUser.get(), req);
        return Map.of("ok", true);
    }

    /** The rules every logged-in user may know (used by the UI). */
    @GetMapping("/settings")
    public Map<String, Object> settings() {
        var r = rules.get();
        return Map.of("lateThresholdMinutes", r.getLateThresholdMinutes(), "requireCheckInCode", r.isRequireCheckInCode(),
                "teachersCanApprove", r.isTeachersCanApprove(), "maxUploadMb", r.getMaxUploadMb());
    }

    @GetMapping("/notifications")
    public NotificationList notifications() { return notifications.list(CurrentUser.get().id()); }

    @PostMapping("/notifications/{id}/read")
    public Map<String, Boolean> read(@PathVariable Long id) {
        notifications.markRead(CurrentUser.get().id(), id);
        return Map.of("ok", true);
    }

    @PostMapping("/notifications/read-all")
    public Map<String, Boolean> readAll() {
        notifications.markAllRead(CurrentUser.get().id());
        return Map.of("ok", true);
    }
}

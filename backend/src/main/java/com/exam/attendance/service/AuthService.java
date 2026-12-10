package com.exam.attendance.service;

import com.exam.attendance.domain.User;
import com.exam.attendance.dto.Dtos.*;
import com.exam.attendance.repo.UserRepository;
import com.exam.attendance.security.JwtService;
import com.exam.attendance.security.UserPrincipal;
import com.exam.attendance.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final AuditService audit;
    private final UserAdminService userAdmin;

    /** Simple brute-force brake: 5 failed attempts per username lock it for 5 minutes. */
    private final Map<String, long[]> failures = new ConcurrentHashMap<>();

    @Transactional
    public LoginResponse login(LoginRequest req) {
        String username = req.username().trim().toLowerCase();
        long[] f = failures.get(username);
        if (f != null && f[0] >= 5 && System.currentTimeMillis() - f[1] < 5 * 60_000) {
            throw new ApiException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS, "LOCKED",
                    "Too many failed attempts. Try again in a few minutes.");
        }
        User u = users.findByUsernameIgnoreCase(username).orElse(null);
        if (u == null || !encoder.matches(req.password(), u.getPasswordHash())) {
            failures.merge(username, new long[]{1, System.currentTimeMillis()}, (a, b) -> new long[]{a[0] + 1, b[1]});
            audit.logAs(u, username, "LOGIN_FAILED", "User", u == null ? null : u.getId(), null);
            throw ApiException.unauthorized("Wrong username or password.");
        }
        if (!u.isActive()) throw ApiException.forbidden("ACCOUNT_DISABLED", "This account has been deactivated.");
        failures.remove(username);
        u.setLastLoginAt(LocalDateTime.now());
        audit.logAs(u, u.getUsername(), "LOGIN", "User", u.getId(), u.roleName().name());
        return new LoginResponse(jwt.issue(u), userAdmin.dto(u));
    }

    @Transactional(readOnly = true)
    public UserDto me(UserPrincipal p) {
        return userAdmin.dto(users.findById(p.id()).orElseThrow(() -> ApiException.unauthorized("Please log in.")));
    }

    @Transactional
    public void changePassword(UserPrincipal p, ChangePasswordRequest req) {
        User u = users.findById(p.id()).orElseThrow();
        if (!encoder.matches(req.currentPassword(), u.getPasswordHash())) {
            throw ApiException.badRequest("WRONG_PASSWORD", "Your current password is wrong.");
        }
        u.setPasswordHash(encoder.encode(req.newPassword()));
        audit.log("PASSWORD_CHANGED", "User", u.getId(), null);
    }
}

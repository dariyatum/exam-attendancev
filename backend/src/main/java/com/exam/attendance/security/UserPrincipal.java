package com.exam.attendance.security;

import com.exam.attendance.domain.Enums.RoleName;

/** The authenticated user, as stored in the security context. */
public record UserPrincipal(Long id, String username, String fullName, RoleName role) {
    public boolean is(RoleName r) { return role == r; }
}

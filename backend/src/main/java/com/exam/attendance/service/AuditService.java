package com.exam.attendance.service;

import com.exam.attendance.domain.AuditLog;
import com.exam.attendance.domain.User;
import com.exam.attendance.dto.Dtos.AuditDto;
import com.exam.attendance.dto.Dtos.PageDto;
import com.exam.attendance.repo.AuditLogRepository;
import com.exam.attendance.repo.UserRepository;
import com.exam.attendance.security.CurrentUser;
import com.exam.attendance.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Records important actions (who, what, when, from where) in the audit log. */
@Service
@RequiredArgsConstructor
public class AuditService {
    private final AuditLogRepository repo;
    private final UserRepository users;

    public void log(String action, String entityType, Long entityId, String details) {
        UserPrincipal p = CurrentUser.orNull();
        save(p == null ? null : users.getReferenceById(p.id()), p == null ? "system" : p.username(), action, entityType, entityId, details);
    }

    public void logAs(User actor, String username, String action, String entityType, Long entityId, String details) {
        save(actor, username, action, entityType, entityId, details);
    }

    private void save(User actor, String username, String action, String entityType, Long entityId, String details) {
        AuditLog a = new AuditLog();
        a.setActor(actor);
        a.setActorUsername(username);
        a.setAction(action);
        a.setEntityType(entityType);
        a.setEntityId(entityId);
        a.setDetails(details != null && details.length() > 2000 ? details.substring(0, 2000) : details);
        a.setIpAddress(clientIp());
        repo.save(a);
    }

    @Transactional(readOnly = true)
    public PageDto<AuditDto> search(String action, String q, int page, int size) {
        String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase() + "%";
        Page<AuditDto> p = repo.search(action == null || action.isBlank() ? null : action, like,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200))).map(Mapper::audit);
        return new PageDto<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements());
    }

    public static String clientIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes s) {
            return s.getRequest().getRemoteAddr();
        }
        return null;
    }

    public static String userAgent() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes s) {
            String ua = s.getRequest().getHeader("User-Agent");
            return ua == null ? null : ua.length() > 300 ? ua.substring(0, 300) : ua;
        }
        return null;
    }
}

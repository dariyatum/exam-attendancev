package com.exam.attendance.service;

import com.exam.attendance.domain.Enums.RoleName;
import com.exam.attendance.domain.Notification;
import com.exam.attendance.domain.User;
import com.exam.attendance.dto.Dtos.NotificationList;
import com.exam.attendance.repo.NotificationRepository;
import com.exam.attendance.repo.UserRepository;
import com.exam.attendance.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository repo;
    private final UserRepository users;

    public void notify(User user, String title, String message, String link) {
        if (user == null) return;
        Notification n = new Notification();
        n.setUser(user);
        n.setTitle(title);
        n.setMessage(message.length() > 1000 ? message.substring(0, 1000) : message);
        n.setLink(link);
        repo.save(n);
    }

    public void notifyRole(RoleName role, String title, String message, String link) {
        users.findActiveByRole(role).forEach(u -> notify(u, title, message, link));
    }

    @Transactional(readOnly = true)
    public NotificationList list(Long userId) {
        return new NotificationList(repo.countByUserIdAndReadAtIsNull(userId),
                repo.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, 30)).stream().map(Mapper::notification).toList());
    }

    @Transactional
    public void markRead(Long userId, Long id) {
        Notification n = repo.findById(id).filter(x -> x.getUser().getId().equals(userId))
                .orElseThrow(() -> ApiException.notFound("Notification not found."));
        if (n.getReadAt() == null) n.setReadAt(LocalDateTime.now());
    }

    @Transactional
    public void markAllRead(Long userId) { repo.markAllRead(userId, LocalDateTime.now()); }
}

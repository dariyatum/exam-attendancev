package com.exam.attendance.config;

import com.exam.attendance.service.SessionService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Closes active examination sessions after their end time, marking non-scanners Absent. */
@Component
@RequiredArgsConstructor
public class SessionScheduler {
    private final SessionService sessions;

    @Scheduled(fixedDelay = 60_000, initialDelay = 20_000)
    public void closeExpired() { sessions.closeExpired(); }
}

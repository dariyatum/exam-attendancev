package com.exam.attendance.service;

import com.exam.attendance.domain.AttendanceRules;
import com.exam.attendance.dto.Dtos.RulesDto;
import com.exam.attendance.repo.AttendanceRulesRepository;
import com.exam.attendance.repo.UserRepository;
import com.exam.attendance.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class RulesService {
    private final AttendanceRulesRepository repo;
    private final UserRepository users;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public AttendanceRules get() {
        return repo.findById(1L).orElseThrow(() -> new IllegalStateException("attendance_rules row is missing"));
    }

    @Transactional(readOnly = true)
    public RulesDto dto() { return toDto(get()); }

    @Transactional
    public RulesDto update(RulesDto in) {
        AttendanceRules r = get();
        String before = toDto(r).toString();
        r.setLateThresholdMinutes(in.lateThresholdMinutes());
        r.setCheckInOpensMinutes(in.checkInOpensMinutes());
        r.setDeadlineMinutesAfterStart(in.deadlineMinutesAfterStart());
        r.setRequireCheckInCode(in.requireCheckInCode());
        r.setTeachersCanApprove(in.teachersCanApprove());
        r.setAutoCloseAtEnd(in.autoCloseAtEnd());
        r.setMaxUploadMb(in.maxUploadMb());
        r.setUpdatedBy(users.getReferenceById(CurrentUser.get().id()));
        r.setUpdatedAt(LocalDateTime.now());
        repo.save(r);
        audit.log("RULES_UPDATED", "AttendanceRules", 1L, "Before: " + before + " | After: " + in);
        return toDto(r);
    }

    private RulesDto toDto(AttendanceRules r) {
        return new RulesDto(r.getLateThresholdMinutes(), r.getCheckInOpensMinutes(), r.getDeadlineMinutesAfterStart(),
                r.isRequireCheckInCode(), r.isTeachersCanApprove(), r.isAutoCloseAtEnd(), r.getMaxUploadMb(),
                r.getUpdatedBy() == null ? null : r.getUpdatedBy().getFullName(), r.getUpdatedAt());
    }
}

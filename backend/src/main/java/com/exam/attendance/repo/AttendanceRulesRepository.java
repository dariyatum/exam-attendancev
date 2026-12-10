package com.exam.attendance.repo;

import com.exam.attendance.domain.AttendanceRules;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceRulesRepository extends JpaRepository<AttendanceRules, Long> {
}

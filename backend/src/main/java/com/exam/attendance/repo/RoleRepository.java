package com.exam.attendance.repo;

import com.exam.attendance.domain.Enums.RoleName;
import com.exam.attendance.domain.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByName(RoleName name);
}

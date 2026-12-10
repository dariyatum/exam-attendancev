package com.exam.attendance.repo;

import com.exam.attendance.domain.Enums.RoleName;
import com.exam.attendance.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsernameIgnoreCase(String username);
    boolean existsByUsernameIgnoreCase(String username);

    @Query("select u from User u where u.role.name = :role and u.active = true")
    List<User> findActiveByRole(RoleName role);

    @Query("select u from User u where (:role is null or u.role.name = :role) order by u.role.name, u.fullName")
    List<User> findAllByRoleOrdered(RoleName role);
}

package com.exam.attendance.repo;

import com.exam.attendance.domain.Teacher;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface TeacherRepository extends JpaRepository<Teacher, Long> {
    @EntityGraph(attributePaths = {"user"})
    Optional<Teacher> findByUserId(Long userId);

    boolean existsByStaffNumberIgnoreCase(String staffNumber);

    @EntityGraph(attributePaths = {"user"})
    @Query("select t from Teacher t order by t.user.fullName")
    List<Teacher> findAllOrdered();
}

package com.exam.attendance.repo;

import com.exam.attendance.domain.Subject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubjectRepository extends JpaRepository<Subject, Long> {
    boolean existsByCodeIgnoreCase(String code);
    List<Subject> findAllByOrderByCodeAsc();
}

package com.exam.attendance.repo;

import com.exam.attendance.domain.SchoolClass;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SchoolClassRepository extends JpaRepository<SchoolClass, Long> {
    boolean existsByCodeIgnoreCase(String code);
    List<SchoolClass> findAllByOrderByCodeAsc();
}

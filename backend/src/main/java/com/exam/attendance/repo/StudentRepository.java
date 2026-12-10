package com.exam.attendance.repo;

import com.exam.attendance.domain.Student;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    @EntityGraph(attributePaths = {"user", "schoolClass"})
    Optional<Student> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"user", "schoolClass"})
    Optional<Student> findByCardUidIgnoreCase(String cardUid);

    boolean existsByStudentNumberIgnoreCase(String studentNumber);
    boolean existsByCardUid(String cardUid);

    @EntityGraph(attributePaths = {"user", "schoolClass"})
    @Query("select s from Student s where (:classId is null or s.schoolClass.id = :classId) order by s.schoolClass.code, s.user.fullName")
    List<Student> findAllByClass(Long classId);

    long countBySchoolClassId(Long classId);
}

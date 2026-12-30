package com.hms.student.repository;

import com.hms.student.entity.ResidenceStatus;
import com.hms.student.entity.StudentProfile;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentProfileRepository extends JpaRepository<StudentProfile, Long> {

    Optional<StudentProfile> findByUserId(Long userId);

    boolean existsByRollNumberIgnoreCaseAndUserIdNot(String rollNumber, Long userId);

    long countByResidenceStatus(ResidenceStatus status);

    @Query("""
        SELECT s FROM StudentProfile s
        WHERE (:status IS NULL OR s.residenceStatus = :status)
          AND (:course IS NULL OR LOWER(s.course) LIKE LOWER(CONCAT('%', :course, '%')))
          AND (:query IS NULL
               OR LOWER(s.fullName) LIKE LOWER(CONCAT('%', :query, '%'))
               OR LOWER(s.email) LIKE LOWER(CONCAT('%', :query, '%'))
               OR LOWER(s.rollNumber) LIKE LOWER(CONCAT('%', :query, '%')))
        """)
    Page<StudentProfile> searchProfiles(
        @Param("status") ResidenceStatus status,
        @Param("course") String course,
        @Param("query") String query,
        Pageable pageable
    );
}

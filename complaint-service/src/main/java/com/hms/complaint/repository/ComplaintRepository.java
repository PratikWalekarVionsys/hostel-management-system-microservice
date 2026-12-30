package com.hms.complaint.repository;

import com.hms.complaint.entity.Complaint;
import com.hms.complaint.entity.ComplaintCategory;
import com.hms.complaint.entity.ComplaintStatus;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    @Query("""
        SELECT c FROM Complaint c
        WHERE (:studentId IS NULL OR c.studentId = :studentId)
          AND (:status IS NULL OR c.status = :status)
          AND (:category IS NULL OR c.category = :category)
        ORDER BY c.createdAt DESC
        """)
    Page<Complaint> searchComplaints(
        @Param("studentId") Long studentId,
        @Param("status") ComplaintStatus status,
        @Param("category") ComplaintCategory category,
        Pageable pageable
    );

    long countByStatus(ComplaintStatus status);

    long countByStudentId(Long studentId);

    long countByStudentIdAndStatus(Long studentId, ComplaintStatus status);

    @Query("SELECT c.category, COUNT(c) FROM Complaint c GROUP BY c.category")
    List<Object[]> countByCategory();
}

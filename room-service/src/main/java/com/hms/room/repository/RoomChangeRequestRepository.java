package com.hms.room.repository;

import com.hms.room.entity.ChangeRequestStatus;
import com.hms.room.entity.RoomChangeRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoomChangeRequestRepository extends JpaRepository<RoomChangeRequest, Long> {

    boolean existsByStudentIdAndStatus(Long studentId, ChangeRequestStatus status);

    long countByStatus(ChangeRequestStatus status);

    long countByStudentIdAndStatus(Long studentId, ChangeRequestStatus status);

    Page<RoomChangeRequest> findByStudentIdOrderByCreatedAtDesc(Long studentId, Pageable pageable);

    @Query("""
        SELECT r FROM RoomChangeRequest r
        WHERE (:status IS NULL OR r.status = :status)
        ORDER BY r.createdAt DESC
        """)
    Page<RoomChangeRequest> searchRequests(@Param("status") ChangeRequestStatus status, Pageable pageable);
}

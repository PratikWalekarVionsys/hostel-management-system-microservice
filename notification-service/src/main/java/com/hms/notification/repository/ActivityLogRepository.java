package com.hms.notification.repository;

import com.hms.notification.entity.ActivityLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {

    boolean existsByEventId(String eventId);

    @Query("""
        SELECT a FROM ActivityLog a
        WHERE (:userEmail IS NULL OR LOWER(a.userEmail) = LOWER(:userEmail))
          AND (:method IS NULL OR UPPER(a.method) = UPPER(:method))
        ORDER BY a.timestamp DESC
        """)
    Page<ActivityLog> searchLogs(
        @Param("userEmail") String userEmail,
        @Param("method") String method,
        Pageable pageable
    );
}

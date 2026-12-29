package com.hms.notification.repository;

import com.hms.notification.entity.NotificationLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    boolean existsByEventIdAndRecipientEmail(String eventId, String recipientEmail);

    Page<NotificationLog> findByRecipientEmailOrderByCreatedAtDesc(String recipientEmail, Pageable pageable);
}

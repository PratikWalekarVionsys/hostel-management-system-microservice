package com.hms.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.notification.dto.FeePaidEvent;
import com.hms.notification.dto.RoomAllocatedEvent;
import com.hms.notification.entity.NotificationLog;
import com.hms.notification.entity.NotificationStatus;
import com.hms.notification.repository.NotificationLogRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class EmailNotificationServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private NotificationLogRepository logRepository;

    @Test
    void handleRoomAllocated_shouldNotifyStudentWardenAndAdmin_whenMailEnabled() {
        EmailNotificationService service = new EmailNotificationService(
            mailSender,
            logRepository,
            true,
            "noreply@hms.com",
            List.of("admin@hms.com"),
            List.of("warden@hms.com")
        );

        RoomAllocatedEvent event = new RoomAllocatedEvent(
            "evt-1", 7L, "john@hms.com", 1L, "Boys Hostel A", "101", "B1",
            new BigDecimal("5000.00"), Instant.now()
        );
        when(logRepository.existsByEventIdAndRecipientEmail(any(), any())).thenReturn(false);

        service.handleRoomAllocated(event);

        verify(mailSender, times(3)).send(any(SimpleMailMessage.class));
        ArgumentCaptor<NotificationLog> captor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(logRepository, times(3)).save(captor.capture());
        assertThat(captor.getAllValues())
            .extracting(NotificationLog::getRecipientEmail)
            .containsExactly("john@hms.com", "warden@hms.com", "admin@hms.com");
        assertThat(captor.getAllValues())
            .allMatch(log -> log.getStatus() == NotificationStatus.SENT);
    }

    @Test
    void handleFeePaid_shouldLogOnly_whenMailDisabled() {
        EmailNotificationService service = new EmailNotificationService(
            mailSender,
            logRepository,
            false,
            "noreply@hms.com",
            List.of("admin@hms.com"),
            List.of("warden@hms.com")
        );

        FeePaidEvent event = new FeePaidEvent(
            "evt-2", 10L, 7L, "john@hms.com", 1L, "101", "B1", "2026-12",
            new BigDecimal("5000.00"), "UPI", "TXN-123", Instant.now()
        );
        when(logRepository.existsByEventIdAndRecipientEmail(any(), any())).thenReturn(false);

        service.handleFeePaid(event);

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
        ArgumentCaptor<NotificationLog> captor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(logRepository, times(3)).save(captor.capture());
        assertThat(captor.getAllValues())
            .allMatch(log -> log.getStatus() == NotificationStatus.LOGGED_ONLY);
    }

    @Test
    void handleFeePaid_shouldSkipDuplicate_whenEventAlreadyProcessed() {
        EmailNotificationService service = new EmailNotificationService(
            mailSender,
            logRepository,
            true,
            "noreply@hms.com",
            List.of("admin@hms.com"),
            List.of("warden@hms.com")
        );

        FeePaidEvent event = new FeePaidEvent(
            "evt-dup", 10L, 7L, "john@hms.com", 1L, "101", "B1", "2026-12",
            new BigDecimal("5000.00"), "UPI", "TXN-123", Instant.now()
        );
        when(logRepository.existsByEventIdAndRecipientEmail(any(), any())).thenReturn(true);

        service.handleFeePaid(event);

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
        verify(logRepository, never()).save(any());
    }

    @Test
    void handleFeePaid_shouldSaveFailedStatus_whenMailSenderThrows() {
        EmailNotificationService service = new EmailNotificationService(
            mailSender,
            logRepository,
            true,
            "noreply@hms.com",
            List.of("admin@hms.com"),
            List.of("warden@hms.com")
        );

        FeePaidEvent event = new FeePaidEvent(
            "evt-fail", 10L, 7L, "john@hms.com", 1L, "101", "B1", "2026-12",
            new BigDecimal("5000.00"), "UPI", "TXN-123", Instant.now()
        );
        when(logRepository.existsByEventIdAndRecipientEmail(any(), any())).thenReturn(false);
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(SimpleMailMessage.class));

        service.handleFeePaid(event);

        ArgumentCaptor<NotificationLog> captor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(logRepository, times(3)).save(captor.capture());
        assertThat(captor.getAllValues())
            .allMatch(log -> log.getStatus() == NotificationStatus.FAILED);
    }
}

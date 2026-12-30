package com.hms.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.notification.dto.ActivityLogEvent;
import com.hms.notification.entity.ActivityLog;
import com.hms.notification.repository.ActivityLogRepository;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ActivityLogListenerTest {

    @Mock
    private ActivityLogRepository activityLogRepository;

    @InjectMocks
    private ActivityLogListener listener;

    @Test
    void onActivityLog_shouldPersistActivityLog_whenNewEvent() {
        ActivityLogEvent event = new ActivityLogEvent(
            "evt-100", "req-100", "7", "john@hms.com", "STUDENT",
            "POST", "/api/fees/1/pay", 200, "127.0.0.1", 18L, Instant.now()
        );
        when(activityLogRepository.existsByEventId("evt-100")).thenReturn(false);

        listener.onActivityLog(event);

        ArgumentCaptor<ActivityLog> captor = ArgumentCaptor.forClass(ActivityLog.class);
        verify(activityLogRepository).save(captor.capture());
        assertThat(captor.getValue().getRequestId()).isEqualTo("req-100");
        assertThat(captor.getValue().getUserEmail()).isEqualTo("john@hms.com");
        assertThat(captor.getValue().getPath()).isEqualTo("/api/fees/1/pay");
        assertThat(captor.getValue().getStatusCode()).isEqualTo(200);
    }

    @Test
    void onActivityLog_shouldSkipDuplicate_whenEventIdExists() {
        ActivityLogEvent event = new ActivityLogEvent(
            "evt-dup", "req-101", "7", "john@hms.com", "STUDENT",
            "GET", "/api/rooms", 200, "127.0.0.1", 5L, Instant.now()
        );
        when(activityLogRepository.existsByEventId("evt-dup")).thenReturn(true);

        listener.onActivityLog(event);

        verify(activityLogRepository, never()).save(any());
    }
}

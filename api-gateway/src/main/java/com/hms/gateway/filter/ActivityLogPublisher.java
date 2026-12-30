package com.hms.gateway.filter;

import com.hms.gateway.dto.ActivityLogEvent;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class ActivityLogPublisher {

    public static final String TOPIC_ACTIVITY_LOGS = "hms.activity.logs";
    private static final int MAX_RECENT_EVENTS = 100;
    private static final Logger log = LoggerFactory.getLogger(ActivityLogPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final Deque<ActivityLogEvent> recentEvents = new ConcurrentLinkedDeque<>();

    public ActivityLogPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(ActivityLogEvent event) {
        if (event != null && event.path() != null && !event.path().startsWith("/api/dashboard")) {
            recentEvents.addFirst(event);
            while (recentEvents.size() > MAX_RECENT_EVENTS) {
                recentEvents.pollLast();
            }
        }
        try {
            String key = event.userId() != null && !event.userId().isBlank()
                ? event.userId()
                : event.clientIp();
            kafkaTemplate.send(TOPIC_ACTIVITY_LOGS, key, event);
        } catch (Exception ex) {
            log.warn("Failed to publish ActivityLogEvent requestId={}: {}", event.requestId(), ex.getMessage());
        }
    }

    public List<ActivityLogEvent> getRecentActivities(int limit) {
        List<ActivityLogEvent> result = new ArrayList<>();
        for (ActivityLogEvent event : recentEvents) {
            result.add(event);
            if (result.size() >= limit) {
                break;
            }
        }
        return result;
    }

    public List<ActivityLogEvent> getRecentActivitiesForUser(String userEmail, int limit) {
        if (userEmail == null || userEmail.isBlank()) {
            return List.of();
        }
        List<ActivityLogEvent> result = new ArrayList<>();
        for (ActivityLogEvent event : recentEvents) {
            if (userEmail.equalsIgnoreCase(event.userEmail())) {
                result.add(event);
                if (result.size() >= limit) {
                    break;
                }
            }
        }
        return result;
    }
}

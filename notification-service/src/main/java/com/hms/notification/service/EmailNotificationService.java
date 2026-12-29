package com.hms.notification.service;

import com.hms.notification.dto.FeePaidEvent;
import com.hms.notification.dto.RoomAllocatedEvent;
import com.hms.notification.entity.NotificationLog;
import com.hms.notification.entity.NotificationStatus;
import com.hms.notification.repository.NotificationLogRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailNotificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationService.class);

    private final JavaMailSender mailSender;
    private final NotificationLogRepository logRepository;
    private final boolean mailEnabled;
    private final String fromAddress;
    private final List<String> adminEmails;
    private final List<String> wardenEmails;

    public EmailNotificationService(
            JavaMailSender mailSender,
            NotificationLogRepository logRepository,
            @Value("${app.mail.enabled:false}") boolean mailEnabled,
            @Value("${app.mail.from:noreply@hms.com}") String fromAddress,
            @Value("${app.notification.admin-emails:admin@hms.com}") List<String> adminEmails,
            @Value("${app.notification.warden-emails:warden@hms.com}") List<String> wardenEmails) {
        this.mailSender = mailSender;
        this.logRepository = logRepository;
        this.mailEnabled = mailEnabled;
        this.fromAddress = fromAddress;
        this.adminEmails = adminEmails;
        this.wardenEmails = wardenEmails;
    }

    @Transactional
    public void handleRoomAllocated(RoomAllocatedEvent event) {
        String studentSubject = "Room Allocated: " + event.hostelName() + " - Room " + event.roomNumber();
        String studentBody = String.format(
                "Hello,%n%nYour hostel room has been allocated.%nHostel: %s%nRoom: %s%nBed: %s%nMonthly Fee: %s%n%nRegards,%nHostel Management System",
                event.hostelName(), event.roomNumber(), event.bedNumber(), event.monthlyFee());
        sendAndLog(event.eventId(), "ROOM_ALLOCATED", event.studentEmail(), "STUDENT", studentSubject, studentBody);

        String staffSubject = "[HMS] Room Allocated - Room " + event.roomNumber() + " (" + event.bedNumber() + ")";
        String staffBody = String.format(
                "Student %s (ID: %d) has selected Bed %s in Room %s (%s).",
                event.studentEmail(), event.studentId(), event.bedNumber(), event.roomNumber(), event.hostelName());
        notifyStaff(event.eventId(), "ROOM_ALLOCATED", staffSubject, staffBody);
    }

    @Transactional
    public void handleFeePaid(FeePaidEvent event) {
        String studentSubject = "Fee Payment Receipt - " + event.billingMonth() + " (" + event.transactionReference()
                + ")";
        String studentBody = String.format(
                "Hello,%n%nWe received your hostel fee payment.%nRoom: %s (Bed %s)%nMonth: %s%nAmount: %s%nMethod: %s%nTransaction Ref: %s%n%nRegards,%nHostel Management System",
                event.roomNumber(), event.bedNumber(), event.billingMonth(), event.amount(),
                event.paymentMethod(), event.transactionReference());
        sendAndLog(event.eventId(), "FEE_PAID", event.studentEmail(), "STUDENT", studentSubject, studentBody);

        String staffSubject = "[HMS] Fee Paid by " + event.studentEmail() + " - " + event.billingMonth();
        String staffBody = String.format(
                "Student %s (ID: %d) paid %s for Room %s (Bed %s), Month %s via %s. Ref: %s",
                event.studentEmail(), event.studentId(), event.amount(), event.roomNumber(),
                event.bedNumber(), event.billingMonth(), event.paymentMethod(), event.transactionReference());
        notifyStaff(event.eventId(), "FEE_PAID", staffSubject, staffBody);
    }

    private void notifyStaff(String eventId, String eventType, String subject, String body) {
        for (String email : wardenEmails) {
            if (email != null && !email.isBlank()) {
                sendAndLog(eventId, eventType, email.trim(), "WARDEN", subject, body);
            }
        }
        for (String email : adminEmails) {
            if (email != null && !email.isBlank()) {
                sendAndLog(eventId, eventType, email.trim(), "ADMIN", subject, body);
            }
        }
    }

    private void sendAndLog(
            String eventId,
            String eventType,
            String recipientEmail,
            String recipientRole,
            String subject,
            String body) {
        if (logRepository.existsByEventIdAndRecipientEmail(eventId, recipientEmail)) {
            log.debug("Skipping duplicate notification eventId={} recipient={}", eventId, recipientEmail);
            return;
        }

        NotificationLog entry = new NotificationLog();
        entry.setEventId(eventId);
        entry.setEventType(eventType);
        entry.setRecipientEmail(recipientEmail);
        entry.setRecipientRole(recipientRole);
        entry.setSubject(subject);
        entry.setBody(body);

        if (!mailEnabled) {
            entry.setStatus(NotificationStatus.LOGGED_ONLY);
            logRepository.save(entry);
            log.info("[MAIL-LOG] To={} ({}) | Subject={}", recipientEmail, recipientRole, subject);
            return;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(recipientEmail);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);

            entry.setStatus(NotificationStatus.SENT);
            log.info("Sent email to={} ({}) eventType={}", recipientEmail, recipientRole, eventType);
        } catch (Exception ex) {
            entry.setStatus(NotificationStatus.FAILED);
            entry.setErrorMessage(ex.getMessage());
            log.error("Failed to send email to={}: {}", recipientEmail, ex.getMessage());
        }
        logRepository.save(entry);
    }
}

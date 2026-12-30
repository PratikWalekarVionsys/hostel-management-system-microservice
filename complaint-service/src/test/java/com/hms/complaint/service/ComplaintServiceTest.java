package com.hms.complaint.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.hms.complaint.dto.ComplaintResponse;
import com.hms.complaint.dto.CreateComplaintRequest;
import com.hms.complaint.dto.UpdateComplaintStatusRequest;
import com.hms.complaint.entity.Complaint;
import com.hms.complaint.entity.ComplaintCategory;
import com.hms.complaint.entity.ComplaintPriority;
import com.hms.complaint.entity.ComplaintStatus;
import com.hms.complaint.repository.ComplaintRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ComplaintServiceTest {

    @Mock
    private ComplaintRepository complaintRepository;

    @InjectMocks
    private ComplaintService complaintService;

    @Test
    void createComplaint_shouldSaveOpenComplaint() {
        CreateComplaintRequest request = new CreateComplaintRequest(
            "101", "Wi-Fi not working", "No internet since morning",
            ComplaintCategory.WIFI, ComplaintPriority.HIGH
        );
        when(complaintRepository.save(any(Complaint.class))).thenAnswer(inv -> {
            Complaint saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        ComplaintResponse response = complaintService.createComplaint(7L, "john@hms.com", request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.status()).isEqualTo(ComplaintStatus.OPEN);
        assertThat(response.priority()).isEqualTo(ComplaintPriority.HIGH);
    }

    @Test
    void updateStatus_shouldSetResolvedAt_whenResolved() {
        Complaint complaint = new Complaint();
        ReflectionTestUtils.setField(complaint, "id", 1L);
        complaint.setStatus(ComplaintStatus.IN_PROGRESS);
        when(complaintRepository.findById(1L)).thenReturn(Optional.of(complaint));
        when(complaintRepository.save(any(Complaint.class))).thenAnswer(inv -> inv.getArgument(0));

        ComplaintResponse response = complaintService.updateStatus(
            1L, "warden@hms.com", new UpdateComplaintStatusRequest(ComplaintStatus.RESOLVED, "Router restarted")
        );

        assertThat(response.status()).isEqualTo(ComplaintStatus.RESOLVED);
        assertThat(response.resolvedAt()).isNotNull();
        assertThat(response.handledByEmail()).isEqualTo("warden@hms.com");
    }

    @Test
    void updateStatus_shouldThrowConflict_whenAlreadyClosed() {
        Complaint complaint = new Complaint();
        complaint.setStatus(ComplaintStatus.RESOLVED);
        when(complaintRepository.findById(1L)).thenReturn(Optional.of(complaint));

        assertThatThrownBy(() -> complaintService.updateStatus(
            1L, "warden@hms.com", new UpdateComplaintStatusRequest(ComplaintStatus.IN_PROGRESS, null)
        ))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void updateStatus_shouldThrowNotFound_whenMissing() {
        when(complaintRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> complaintService.updateStatus(
            99L, "warden@hms.com", new UpdateComplaintStatusRequest(ComplaintStatus.RESOLVED, null)
        ))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.NOT_FOUND);
    }
}

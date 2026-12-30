package com.hms.complaint.controller;

import com.hms.complaint.config.AuthenticatedUser;
import com.hms.complaint.dto.ComplaintResponse;
import com.hms.complaint.dto.CreateComplaintRequest;
import com.hms.complaint.dto.UpdateComplaintStatusRequest;
import com.hms.complaint.entity.ComplaintCategory;
import com.hms.complaint.entity.ComplaintStatus;
import com.hms.complaint.service.ComplaintService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/complaints")
public class ComplaintController {

    private final ComplaintService complaintService;

    public ComplaintController(ComplaintService complaintService) {
        this.complaintService = complaintService;
    }

    @PostMapping
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<ComplaintResponse> createComplaint(
        @Valid @RequestBody CreateComplaintRequest request,
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(complaintService.createComplaint(currentUser.userId(), currentUser.email(), request));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Page<ComplaintResponse>> listMyComplaints(
        @RequestParam(required = false) ComplaintStatus status,
        @RequestParam(required = false) ComplaintCategory category,
        @PageableDefault(size = 10) Pageable pageable,
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(
            complaintService.searchComplaints(currentUser.userId(), status, category, pageable)
        );
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<Page<ComplaintResponse>> listAllComplaints(
        @RequestParam(required = false) Long studentId,
        @RequestParam(required = false) ComplaintStatus status,
        @RequestParam(required = false) ComplaintCategory category,
        @PageableDefault(size = 10) Pageable pageable
    ) {
        return ResponseEntity.ok(
            complaintService.searchComplaints(studentId, status, category, pageable)
        );
    }

    @PatchMapping("/{complaintId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ComplaintResponse> updateStatus(
        @PathVariable Long complaintId,
        @Valid @RequestBody UpdateComplaintStatusRequest request,
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(
            complaintService.updateStatus(complaintId, currentUser.email(), request)
        );
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("service", "complaint-service", "status", "UP"));
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<Map<String, Object>> getSummary() {
        return ResponseEntity.ok(complaintService.getSummary());
    }

    @GetMapping("/my-summary")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Map<String, Object>> getMySummary(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(complaintService.getMySummary(currentUser.userId()));
    }
}

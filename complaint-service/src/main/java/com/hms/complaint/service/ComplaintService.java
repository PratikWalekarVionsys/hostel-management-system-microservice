package com.hms.complaint.service;

import com.hms.complaint.dto.ComplaintResponse;
import com.hms.complaint.dto.CreateComplaintRequest;
import com.hms.complaint.dto.UpdateComplaintStatusRequest;
import com.hms.complaint.entity.Complaint;
import com.hms.complaint.entity.ComplaintCategory;
import com.hms.complaint.entity.ComplaintPriority;
import com.hms.complaint.entity.ComplaintStatus;
import com.hms.complaint.repository.ComplaintRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ComplaintService {

    private final ComplaintRepository complaintRepository;

    public ComplaintService(ComplaintRepository complaintRepository) {
        this.complaintRepository = complaintRepository;
    }

    @Transactional
    public ComplaintResponse createComplaint(
        Long studentId,
        String studentEmail,
        CreateComplaintRequest request
    ) {
        Complaint complaint = new Complaint();
        complaint.setStudentId(studentId);
        complaint.setStudentEmail(studentEmail);
        complaint.setRoomNumber(request.roomNumber() != null ? request.roomNumber().trim() : null);
        complaint.setTitle(request.title().trim());
        complaint.setDescription(request.description().trim());
        complaint.setCategory(request.category());
        complaint.setPriority(request.priority() != null ? request.priority() : ComplaintPriority.MEDIUM);
        complaint.setStatus(ComplaintStatus.OPEN);

        return toResponse(complaintRepository.save(complaint));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getSummary() {
        long totalComplaints = complaintRepository.count();
        long openCount = complaintRepository.countByStatus(ComplaintStatus.OPEN);
        long inProgressCount = complaintRepository.countByStatus(ComplaintStatus.IN_PROGRESS);
        long resolvedCount = complaintRepository.countByStatus(ComplaintStatus.RESOLVED);
        long rejectedCount = complaintRepository.countByStatus(ComplaintStatus.REJECTED);

        List<Map<String, Object>> categoryBreakdown = complaintRepository.countByCategory().stream()
            .map(row -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("label", String.valueOf(row[0]));
                item.put("count", ((Number) row[1]).longValue());
                return item;
            })
            .toList();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalComplaints", totalComplaints);
        summary.put("openCount", openCount);
        summary.put("inProgressCount", inProgressCount);
        summary.put("resolvedCount", resolvedCount);
        summary.put("rejectedCount", rejectedCount);
        summary.put("categoryBreakdown", categoryBreakdown);
        return summary;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getMySummary(Long studentId) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalComplaints", complaintRepository.countByStudentId(studentId));
        summary.put("openCount", complaintRepository.countByStudentIdAndStatus(studentId, ComplaintStatus.OPEN));
        summary.put("inProgressCount", complaintRepository.countByStudentIdAndStatus(studentId, ComplaintStatus.IN_PROGRESS));
        summary.put("resolvedCount", complaintRepository.countByStudentIdAndStatus(studentId, ComplaintStatus.RESOLVED));
        summary.put("rejectedCount", complaintRepository.countByStudentIdAndStatus(studentId, ComplaintStatus.REJECTED));
        return summary;
    }

    @Transactional(readOnly = true)
    public Page<ComplaintResponse> searchComplaints(
        Long studentId,
        ComplaintStatus status,
        ComplaintCategory category,
        Pageable pageable
    ) {
        return complaintRepository.searchComplaints(studentId, status, category, pageable)
            .map(this::toResponse);
    }

    @Transactional
    public ComplaintResponse updateStatus(
        Long complaintId,
        String handlerEmail,
        UpdateComplaintStatusRequest request
    ) {
        Complaint complaint = complaintRepository.findById(complaintId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Complaint not found"));

        if (complaint.getStatus() == ComplaintStatus.RESOLVED || complaint.getStatus() == ComplaintStatus.REJECTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Complaint is already closed");
        }

        complaint.setStatus(request.status());
        complaint.setHandledByEmail(handlerEmail);
        if (request.resolutionNotes() != null) {
            complaint.setResolutionNotes(request.resolutionNotes().trim());
        }
        if (request.status() == ComplaintStatus.RESOLVED || request.status() == ComplaintStatus.REJECTED) {
            complaint.setResolvedAt(Instant.now());
        }

        return toResponse(complaintRepository.save(complaint));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getSummary() {
        long totalComplaints = complaintRepository.count();
        long openCount = complaintRepository.countByStatus(ComplaintStatus.OPEN);
        long inProgressCount = complaintRepository.countByStatus(ComplaintStatus.IN_PROGRESS);
        long resolvedCount = complaintRepository.countByStatus(ComplaintStatus.RESOLVED);
        long rejectedCount = complaintRepository.countByStatus(ComplaintStatus.REJECTED);

        List<Map<String, Object>> categoryBreakdown = complaintRepository.countByCategory().stream()
            .map(row -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("label", String.valueOf(row[0]));
                item.put("count", ((Number) row[1]).longValue());
                return item;
            })
            .toList();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalComplaints", totalComplaints);
        summary.put("openCount", openCount);
        summary.put("inProgressCount", inProgressCount);
        summary.put("resolvedCount", resolvedCount);
        summary.put("rejectedCount", rejectedCount);
        summary.put("categoryBreakdown", categoryBreakdown);
        return summary;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getMySummary(Long studentId) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalComplaints", complaintRepository.countByStudentId(studentId));
        summary.put("openCount", complaintRepository.countByStudentIdAndStatus(studentId, ComplaintStatus.OPEN));
        summary.put("inProgressCount", complaintRepository.countByStudentIdAndStatus(studentId, ComplaintStatus.IN_PROGRESS));
        summary.put("resolvedCount", complaintRepository.countByStudentIdAndStatus(studentId, ComplaintStatus.RESOLVED));
        summary.put("rejectedCount", complaintRepository.countByStudentIdAndStatus(studentId, ComplaintStatus.REJECTED));
        return summary;
    }

    private ComplaintResponse toResponse(Complaint complaint) {
        return new ComplaintResponse(
            complaint.getId(),
            complaint.getStudentId(),
            complaint.getStudentEmail(),
            complaint.getRoomNumber(),
            complaint.getTitle(),
            complaint.getDescription(),
            complaint.getCategory(),
            complaint.getPriority(),
            complaint.getStatus(),
            complaint.getResolutionNotes(),
            complaint.getHandledByEmail(),
            complaint.getResolvedAt(),
            complaint.getCreatedAt(),
            complaint.getUpdatedAt()
        );
    }
}

package com.hms.complaint.dto;

import com.hms.complaint.entity.ComplaintCategory;
import com.hms.complaint.entity.ComplaintPriority;
import com.hms.complaint.entity.ComplaintStatus;
import java.time.Instant;

public record ComplaintResponse(
    Long id,
    Long studentId,
    String studentEmail,
    String roomNumber,
    String title,
    String description,
    ComplaintCategory category,
    ComplaintPriority priority,
    ComplaintStatus status,
    String resolutionNotes,
    String handledByEmail,
    Instant resolvedAt,
    Instant createdAt,
    Instant updatedAt
) {
}

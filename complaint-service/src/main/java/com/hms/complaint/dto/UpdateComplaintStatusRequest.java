package com.hms.complaint.dto;

import com.hms.complaint.entity.ComplaintStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateComplaintStatusRequest(
    @NotNull(message = "Status is required")
    ComplaintStatus status,

    @Size(max = 500)
    String resolutionNotes
) {
}

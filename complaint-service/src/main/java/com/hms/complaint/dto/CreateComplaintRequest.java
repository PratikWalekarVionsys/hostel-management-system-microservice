package com.hms.complaint.dto;

import com.hms.complaint.entity.ComplaintCategory;
import com.hms.complaint.entity.ComplaintPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateComplaintRequest(
    @Size(max = 30)
    String roomNumber,

    @NotBlank(message = "Title is required")
    @Size(max = 150)
    String title,

    @NotBlank(message = "Description is required")
    @Size(max = 1000)
    String description,

    @NotNull(message = "Category is required")
    ComplaintCategory category,

    ComplaintPriority priority
) {
}

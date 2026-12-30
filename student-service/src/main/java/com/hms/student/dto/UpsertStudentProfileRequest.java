package com.hms.student.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpsertStudentProfileRequest(
    @NotBlank(message = "Full name is required")
    @Size(max = 120)
    String fullName,

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^[0-9+\\-\\s]{7,20}$", message = "Invalid phone number")
    String phone,

    @NotBlank(message = "Roll number is required")
    @Size(max = 50)
    String rollNumber,

    @NotBlank(message = "Course is required")
    @Size(max = 100)
    String course,

    @NotNull(message = "Academic year is required")
    @Min(value = 1, message = "Academic year must be between 1 and 6")
    @Max(value = 6, message = "Academic year must be between 1 and 6")
    Integer academicYear,

    @NotBlank(message = "Guardian name is required")
    @Size(max = 120)
    String guardianName,

    @NotBlank(message = "Guardian phone is required")
    @Pattern(regexp = "^[0-9+\\-\\s]{7,20}$", message = "Invalid guardian phone number")
    String guardianPhone,

    @Size(max = 20)
    String emergencyContact,

    @Size(max = 300)
    String address
) {
}

package com.hms.student.dto;

import com.hms.student.entity.ResidenceStatus;
import java.time.Instant;

public record StudentProfileResponse(
    Long id,
    Long userId,
    String email,
    String fullName,
    String phone,
    String rollNumber,
    String course,
    Integer academicYear,
    String guardianName,
    String guardianPhone,
    String emergencyContact,
    String address,
    ResidenceStatus residenceStatus,
    Instant checkedInAt,
    Instant checkedOutAt,
    Instant createdAt,
    Instant updatedAt
) {
}

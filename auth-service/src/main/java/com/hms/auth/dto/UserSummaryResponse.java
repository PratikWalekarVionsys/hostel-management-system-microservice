package com.hms.auth.dto;

import com.hms.auth.entity.Role;
import java.time.Instant;

public record UserSummaryResponse(
    Long id,
    String fullName,
    String email,
    Role role,
    boolean suspended,
    Instant createdAt
) {
}

package com.hms.auth.dto;

import com.hms.auth.entity.Role;

public record AuthResponse(
    String token,
    Long userId,
    String fullName,
    String email,
    Role role
) {
}

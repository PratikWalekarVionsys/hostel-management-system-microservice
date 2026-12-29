package com.hms.fee.config;

public record AuthenticatedUser(
    Long userId,
    String email,
    String role
) {
}

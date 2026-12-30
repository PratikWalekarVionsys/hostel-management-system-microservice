package com.hms.complaint.config;

public record AuthenticatedUser(
    Long userId,
    String email,
    String role
) {
}

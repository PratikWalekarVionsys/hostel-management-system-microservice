package com.hms.student.config;

public record AuthenticatedUser(
    Long userId,
    String email,
    String role
) {
}

package com.hms.room.config;

public record AuthenticatedUser(
    Long userId,
    String email,
    String role
) {
}

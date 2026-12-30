package com.hms.gateway.dto;

import java.time.Instant;

public record LiveEvent(
    String domain,
    String action,
    String targetUserEmail,
    String path,
    Instant timestamp
) {}

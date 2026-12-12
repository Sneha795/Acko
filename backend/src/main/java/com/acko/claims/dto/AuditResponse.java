package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.LocalDateTime;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AuditResponse(
        Long id,
        String claimId,
        String actor,
        String action,
        String oldStatus,
        String newStatus,
        Object detail,
        LocalDateTime createdAt) {
}

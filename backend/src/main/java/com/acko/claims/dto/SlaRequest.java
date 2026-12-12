package com.acko.claims.dto;

import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import java.time.LocalDateTime;
import java.util.List;

/** Body for POST /api/admin/run-sla: {"now": "2026-12-12T18:00:00"} (optional). */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SlaRequest(LocalDateTime now) {
}

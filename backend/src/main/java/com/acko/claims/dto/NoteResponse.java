package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.LocalDateTime;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record NoteResponse(
        Long id,
        String claimId,
        String author,
        String body,
        Boolean visibleToCustomer,
        LocalDateTime createdAt) {
}

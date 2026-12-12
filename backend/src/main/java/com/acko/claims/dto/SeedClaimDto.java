package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** A seed_claims.json entry: filing fields plus the persisted workflow state. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SeedClaimDto(
        String claimId,
        String policyNo,
        String claimType,
        LocalDate incidentDate,
        LocalDateTime reportedAt,
        String garageId,
        String description,
        DeclarationsDto declarations,
        List<String> documentsSubmitted,
        List<EstimateLineDto> estimate,
        String status,
        LocalDateTime statusUpdatedAt,
        Integer remindersSent,
        LocalDateTime lastReminderAt,
        Integer approvedAmountInr) {
}

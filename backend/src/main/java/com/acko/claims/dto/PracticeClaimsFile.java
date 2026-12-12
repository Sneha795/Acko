package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** practice_claims.json wrapper (test data only — never seeded). */
public record PracticeClaimsFile(List<PracticeClaim> claims) {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record PracticeClaim(
            String claimId,
            String policyNo,
            String claimType,
            LocalDate incidentDate,
            LocalDateTime reportedAt,
            String garageId,
            String description,
            DeclarationsDto declarations,
            List<String> documentsSubmitted,
            List<EstimateLineDto> estimate) {
    }
}

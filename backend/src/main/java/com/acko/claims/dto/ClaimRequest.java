package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Filing request, in the same shape as practice_claims.json / seed_claims.json entries.
 * claim_id is optional: the server generates one (CL-nnnn) when absent.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ClaimRequest(
        String claimId,
        String policyNo,
        /** Vehicle registration number; required for customer-filed claims (privacy gate). */
        String regNo,
        String claimType,
        LocalDate incidentDate,
        LocalDateTime reportedAt,
        String garageId,
        String description,
        DeclarationsDto declarations,
        List<String> documentsSubmitted,
        List<EstimateLineDto> estimate) {
}

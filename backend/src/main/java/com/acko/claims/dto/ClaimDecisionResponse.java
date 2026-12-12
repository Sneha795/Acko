package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/**
 * Part C exact response contract for POST /api/claims:
 * {claim_id, status, flags, estimated_payable_inr, missing_documents, notifications}.
 * Field names and order must not change.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ClaimDecisionResponse(
        String claimId,
        String status,
        List<String> flags,
        Integer estimatedPayableInr,
        List<String> missingDocuments,
        List<String> notifications) {
}

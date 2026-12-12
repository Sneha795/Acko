package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Full claim detail as returned by the API. Includes the computed missing_documents
 * (B1 checklist minus submitted), the required checklist itself, the joined policy
 * and garage, plus the Level 2 fields (flags, estimated_payable_inr) which stay
 * null/empty until automation is switched on.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ClaimDetail(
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
        Integer estimatedPayableInr,
        Integer approvedAmountInr,
        List<String> flags,
        List<String> missingDocuments,
        List<String> requiredDocuments,
        Integer remindersSent,
        LocalDateTime lastReminderAt,
        PolicyDto policy,
        GarageDto garage,
        BreakdownDto breakdown,
        List<String> notifications,
        /** Previous claims that are the evidence behind the risk flags (display-only). */
        List<RelatedClaimDto> relatedClaims,
        List<String> allowedActions,
        LocalDateTime createdAt) {
}

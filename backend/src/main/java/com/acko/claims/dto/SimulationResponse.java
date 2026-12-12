package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * Pre-submission financial simulator result: the estimated cost of claiming
 * (payout, depreciation, deductible, lost NCB) versus paying for the repairs
 * yourself. Uses the exact same payout and NCB logic as the rules engine —
 * it is advice only; it never changes any triage outcome.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SimulationResponse(
        int repairCostInr,
        int totalDepreciationInr,
        int deductibleInr,
        int estimatedPayoutInr,
        boolean zeroDepApplied,
        int ncbPercent,
        /** Discount on next year's premium the customer loses if the claim is paid. */
        int ncbStakeInr,
        /** Estimated payout minus the NCB you would lose — the true value of claiming. */
        int netBenefitOfClaimingInr,
        /** CLAIM when claiming saves money, PAY_YOURSELF when it costs more, NEUTRAL at break-even. */
        String recommendation) {
}

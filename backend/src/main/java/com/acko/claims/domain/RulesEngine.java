package com.acko.claims.domain;

import com.acko.claims.dto.BreakdownDto;
import com.acko.claims.dto.DeclarationsDto;
import com.acko.claims.dto.EstimateLineDto;
import com.acko.claims.entity.Claim;
import com.acko.claims.entity.Garage;
import com.acko.claims.entity.Policy;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Level 2 rules engine.
 *
 * <p>B2 — flags: EVERY triggered flag is kept on the claim, even though only
 * the first matching triage rule decides the status.
 *
 * <p>B3 — triage rules R1–R8, evaluated strictly in order, first match wins:
 * <ol>
 *   <li>R1 EXCLUSION (alcohol / no licence / commercial use / excluded cause)
 *            → REJECT_RECOMMENDED (a human must confirm; never auto-rejected)</li>
 *   <li>R2 POLICY_INACTIVE (incident date outside the policy period)
 *            → REJECT_RECOMMENDED</li>
 *   <li>R3 DOCS_MISSING (B1 checklist incomplete) → DOCS_PENDING</li>
 *   <li>R4 theft / total loss → SENIOR_REVIEW</li>
 *   <li>R5 HIGH_VALUE (estimated payable ≥ Rs. 50,000) → SENIOR_REVIEW</li>
 *   <li>R6 NCB_ADVISORY (estimated payable &lt; NCB stake — customer should
 *            confirm, since a paid claim resets NCB) → CUSTOMER_CONFIRMATION_PENDING</li>
 *   <li>R7 FAST_TRACK (no risk flags and estimated payable ≤ Rs. 20,000)
 *            → FAST_TRACK_APPROVED</li>
 *   <li>R8 everything else → MANUAL_REVIEW</li>
 * </ol>
 */
public final class RulesEngine {

    public static final Set<String> EXCLUDED_CAUSES =
            Set.of("mechanical_breakdown", "electrical_breakdown", "wear_and_tear");
    /** Claims excluded from duplicate detection / zero-dep counting. */
    public static final Set<String> NOT_COUNTED = Set.of("REJECTED", "AUTO_CLOSED");
    /** Statuses that count as "approved" for the zero-dep add-on quota. */
    public static final Set<String> APPROVED_STATUSES =
            Set.of("FAST_TRACK_APPROVED", "APPROVED", "SETTLED");

    public static final int LATE_INTIMATION_DAYS = 7;
    public static final int DUPLICATE_WINDOW_DAYS = 3;
    public static final int ZERO_DEP_CLAIMS_PER_YEAR = 2;
    public static final int HIGH_VALUE_THRESHOLD_INR = 50_000;
    public static final int FAST_TRACK_LIMIT_INR = 20_000;

    /** Everything the engine needs to decide one claim. */
    public record Ctx(
            Policy policy,
            Garage garage,
            String claimType,
            LocalDate incidentDate,
            LocalDateTime reportedAt,
            DeclarationsDto declarations,
            List<String> documentsSubmitted,
            List<EstimateLineDto> estimate,
            /** Other claims of the same policy already in the system. */
            List<Claim> priorClaims) {
    }

    /** The engine verdict for one claim. */
    public record Decision(
            String status,
            List<String> flags,
            List<String> notifications,
            BreakdownDto breakdown,
            int estimatedPayableInr,
            List<String> missingDocuments) {
    }

    private RulesEngine() {
    }

    /**
     * Approved claims of this policy inside the policy year containing the
     * incident date — the claims that consume the zero-dep quota.
     */
    public static long approvedThisYear(Policy policy, List<Claim> priorClaims, LocalDate incidentDate) {
        long count = 0;
        if (incidentDate == null || policy == null || policy.getStartDate() == null
                || priorClaims == null) {
            return 0;
        }
        for (Claim other : priorClaims) {
            if (!APPROVED_STATUSES.contains(other.getStatus()) || other.getIncidentDate() == null) {
                continue;
            }
            boolean inYear = !other.getIncidentDate().isBefore(policy.getStartDate())
                    && !other.getIncidentDate().isAfter(policy.getEndDate());
            if (inYear) {
                count++;
            }
        }
        return count;
    }

    /** True while the zero-dep add-on still covers this claim (quota not exhausted). */
    public static boolean zeroDepApplies(Policy policy, List<Claim> priorClaims, LocalDate incidentDate) {
        return policy != null && Boolean.TRUE.equals(policy.getZeroDepAddon())
                && approvedThisYear(policy, priorClaims, incidentDate) < ZERO_DEP_CLAIMS_PER_YEAR;
    }

    /** The NCB discount the customer would lose at renewal if this claim is paid. */
    public static int ncbStake(Policy policy) {
        if (policy == null) {
            return 0;
        }
        return (policy.getNcbPercent() == null ? 0 : policy.getNcbPercent())
                * (policy.getBaseOdPremiumInr() == null ? 0 : policy.getBaseOdPremiumInr()) / 100;
    }

    public static Decision evaluate(Ctx ctx) {
        Policy policy = ctx.policy();
        DeclarationsDto decl = ctx.declarations() == null
                ? new DeclarationsDto(true, false, false, null) : ctx.declarations();

        // ---------------------------------------------------------- B1 documents
        List<String> missing = RequiredDocuments.missing(ctx.claimType(), ctx.documentsSubmitted());

        // ---------------------------------------------------------- B2 flags
        boolean theft = ctx.claimType() != null && ctx.claimType().equalsIgnoreCase("theft");
        // Driver-conduct declarations (licence / alcohol / commercial use) only
        // apply when a driver was involved — never to a stolen-vehicle claim.
        boolean exclusion = (decl.cause() != null && EXCLUDED_CAUSES.contains(decl.cause().toLowerCase()))
                || (!theft
                    && (Boolean.TRUE.equals(decl.alcoholInvolved())
                        || !Boolean.TRUE.equals(decl.driverHadValidLicence())
                        || Boolean.TRUE.equals(decl.commercialUse())));

        boolean policyActive = ctx.incidentDate() != null && policy != null
                && !ctx.incidentDate().isBefore(policy.getStartDate())
                && !ctx.incidentDate().isAfter(policy.getEndDate());

        boolean lateIntimation = ctx.incidentDate() != null && ctx.reportedAt() != null
                && ChronoUnit.DAYS.between(ctx.incidentDate().atStartOfDay(), ctx.reportedAt())
                        > LATE_INTIMATION_DAYS;

        boolean duplicate = false;
        if (ctx.incidentDate() != null) {
            for (Claim other : ctx.priorClaims() == null ? List.<Claim>of() : ctx.priorClaims()) {
                if (NOT_COUNTED.contains(other.getStatus()) || other.getIncidentDate() == null) {
                    continue;
                }
                long gap = Math.abs(ChronoUnit.DAYS.between(
                        other.getIncidentDate(), ctx.incidentDate()));
                if (gap <= DUPLICATE_WINDOW_DAYS) {
                    duplicate = true;
                    break;
                }
            }
        }

        long approvedThisYear = approvedThisYear(policy, ctx.priorClaims(), ctx.incidentDate());
        boolean hasZeroDep = policy != null && Boolean.TRUE.equals(policy.getZeroDepAddon());
        boolean zeroDepApplies = zeroDepApplies(policy, ctx.priorClaims(), ctx.incidentDate());
        boolean zeroDepExhausted = hasZeroDep && !zeroDepApplies;

        // ------------------------------------------------- total loss (R4 input)
        boolean totalLoss = theft;
        if (ctx.estimate() != null) {
            for (EstimateLineDto l : ctx.estimate()) {
                if ("total".equalsIgnoreCase(l.partType() == null ? "" : l.partType())) {
                    totalLoss = true;
                }
            }
        }

        // ---------------------------------------------------------- payout (M-rules)
        // A stolen vehicle is a total loss: with no garage estimate available,
        // the claim amount is the insured declared value of the vehicle.
        List<EstimateLineDto> estimate = ctx.estimate();
        if (totalLoss && (estimate == null || estimate.isEmpty())
                && policy != null && policy.getIdvInr() != null) {
            estimate = List.of(new EstimateLineDto("Vehicle (total loss)", "total", policy.getIdvInr()));
        }
        BreakdownDto breakdown = exclusion || !policyActive
                ? null
                : PayoutEngine.compute(policy, ctx.incidentDate(), estimate, zeroDepApplies);
        int payable = breakdown == null ? 0 : breakdown.payableInr();

        boolean highValue = payable >= HIGH_VALUE_THRESHOLD_INR;
        int stake = ncbStake(policy);
        // The NCB advisory is only triggered once triage reaches R6 — an
        // excluded or doc-incomplete claim has no NCB decision to advise.
        boolean reachesNcbRule = !exclusion && policyActive && missing.isEmpty()
                && !totalLoss && !highValue;
        boolean ncbAdvisory = reachesNcbRule && stake > 0 && payable < stake;

        // All triggered flags are kept (B2), in a stable order.
        List<String> flags = new ArrayList<>();
        if (exclusion) flags.add("EXCLUSION");
        if (!policyActive) flags.add("POLICY_INACTIVE");
        if (lateIntimation) flags.add("LATE_INTIMATION");
        if (duplicate) flags.add("DUPLICATE_CLAIM");
        if (zeroDepExhausted) flags.add("ZERO_DEP_EXHAUSTED");
        if (highValue) flags.add("HIGH_VALUE");
        if (ncbAdvisory) flags.add("NCB_ADVISORY");

        // ---------------------------------------------------------- B3 triage R1-R8
        String status;
        if (exclusion) {                                   // R1
            status = WorkflowRules.REJECT_RECOMMENDED;
        } else if (!policyActive) {                        // R2
            status = WorkflowRules.REJECT_RECOMMENDED;
        } else if (!missing.isEmpty()) {                   // R3
            status = WorkflowRules.DOCS_PENDING;
        } else if (totalLoss) {                            // R4
            status = WorkflowRules.SENIOR_REVIEW;
        } else if (highValue) {                            // R5
            status = WorkflowRules.SENIOR_REVIEW;
        } else if (ncbAdvisory) {                          // R6
            status = WorkflowRules.CUSTOMER_CONFIRMATION_PENDING;
        } else if (flags.isEmpty() && payable <= FAST_TRACK_LIMIT_INR) { // R7
            status = WorkflowRules.FAST_TRACK_APPROVED;
        } else {                                           // R8
            status = WorkflowRules.MANUAL_REVIEW;
        }

        // ---------------------------------------------------------- B4 notifications
        List<String> notifications = new ArrayList<>(List.of("ACK"));
        if (WorkflowRules.DOCS_PENDING.equals(status)) {
            notifications.add("DOCS_MISSING");
        } else if (WorkflowRules.FAST_TRACK_APPROVED.equals(status)) {
            notifications.add("APPROVED");
        } else if (WorkflowRules.CUSTOMER_CONFIRMATION_PENDING.equals(status)) {
            notifications.add("NCB_ADVISORY");
        }
        // REJECT_RECOMMENDED deliberately sends nothing beyond ACK: a human
        // must confirm before the customer is told anything.

        return new Decision(status, flags, notifications, breakdown, payable, missing);
    }
}

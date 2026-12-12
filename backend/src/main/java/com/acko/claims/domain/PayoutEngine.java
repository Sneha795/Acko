package com.acko.claims.domain;

import com.acko.claims.dto.BreakdownDto;
import com.acko.claims.dto.EstimateLineDto;
import com.acko.claims.entity.Policy;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;

/**
 * Level 2 payout engine — the M-rules.
 *
 * <ul>
 *   <li>M-2/M-3: the payable amount is capped at the policy IDV.</li>
 *   <li>M-4: depreciation by part type — plastic/rubber 50%, paint 25%,
 *            glass 0%, fibreglass 30%, labour 0%.</li>
 *   <li>M-5: metal parts depreciate by vehicle age, measured in FULL months
 *            between first registration and the incident date.</li>
 *   <li>Zero-dep add-on: no part depreciation applies while the add-on is
 *            active (first 2 approved claims of the policy year).</li>
 *   <li>M-?: compulsory deductible of Rs. 1,000 on every payable claim.</li>
 * </ul>
 */
public final class PayoutEngine {

    public static final int DEDUCTIBLE_INR = 1000;

    private PayoutEngine() {
    }

    /**
     * Metal depreciation by vehicle age in full months (M-5).
     * Verified against the practice set: 14 months -&gt; 10%, 46 -&gt; 25%, 79 -&gt; 40%.
     */
    public static int metalDepreciationPercent(long ageInMonths) {
        if (ageInMonths < 6) return 0;
        if (ageInMonths < 12) return 5;
        if (ageInMonths < 24) return 10;
        if (ageInMonths < 36) return 20;
        if (ageInMonths < 48) return 25;
        if (ageInMonths < 60) return 30;
        if (ageInMonths < 72) return 35;
        if (ageInMonths < 84) return 40;
        if (ageInMonths < 96) return 45;
        return 50;
    }

    /** Full months between first registration and the incident date. */
    public static long ageInFullMonths(LocalDate firstRegistration, LocalDate incidentDate) {
        if (firstRegistration == null || incidentDate == null
                || incidentDate.isBefore(firstRegistration)) {
            return 0;
        }
        return Period.between(firstRegistration, incidentDate).toTotalMonths();
    }

    /** Depreciation percent for a part type (M-4). */
    public static int depreciationPercent(String partType, LocalDate firstRegistration,
                                          LocalDate incidentDate, boolean zeroDepApplies) {
        if (zeroDepApplies) {
            return 0; // zero-dep: no depreciation on any part
        }
        String t = partType == null ? "" : partType.trim().toLowerCase();
        return switch (t) {
            case "metal" -> metalDepreciationPercent(
                    ageInFullMonths(firstRegistration, incidentDate));
            case "plastic", "rubber" -> 50;
            case "paint" -> 25;
            case "glass", "labour", "total" -> 0;
            case "fibreglass", "fiber", "fibre" -> 30;
            default -> 0;
        };
    }

    /**
     * Computes the full payout breakdown. The sum of depreciated line amounts
     * is capped at the IDV, then the compulsory deductible is subtracted.
     */
    public static BreakdownDto compute(Policy policy, LocalDate incidentDate,
                                       List<EstimateLineDto> estimate, boolean zeroDepApplies) {
        List<BreakdownDto.Line> lines = new ArrayList<>();
        int gross = 0;
        int totalDep = 0;
        int afterDep = 0;
        for (EstimateLineDto l : estimate == null ? List.<EstimateLineDto>of() : estimate) {
            int g = l.amountInr() == null ? 0 : l.amountInr();
            int pct = depreciationPercent(l.partType(), policy.getFirstRegistrationDate(),
                    incidentDate, zeroDepApplies);
            int dep = g * pct / 100;
            int amount = g - dep;
            gross += g;
            totalDep += dep;
            afterDep += amount;
            lines.add(new BreakdownDto.Line(l.item(), l.partType(), g, pct, dep, amount));
        }
        int idv = policy.getIdvInr() == null ? 0 : policy.getIdvInr();
        boolean capApplied = idv > 0 && afterDep > idv;
        int capped = capApplied ? idv : afterDep;
        int payable = Math.max(0, capped - DEDUCTIBLE_INR);
        String note = capApplied ? "IDV cap applied" : null;
        return new BreakdownDto(lines, zeroDepApplies, idv, capApplied,
                gross, totalDep, capped, DEDUCTIBLE_INR, payable, note);
    }
}

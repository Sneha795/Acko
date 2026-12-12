package com.acko.claims.engine;

import com.acko.claims.domain.RulesEngine;
import com.acko.claims.domain.SlaRules;
import com.acko.claims.dto.DeclarationsDto;
import com.acko.claims.dto.PoliciesFile;
import com.acko.claims.dto.PolicyDto;
import com.acko.claims.dto.PracticeClaimsFile;
import com.acko.claims.dto.PracticeExpectedFile;
import com.acko.claims.dto.SeedClaimDto;
import com.acko.claims.dto.SeedClaimsFile;
import com.acko.claims.entity.Claim;
import com.acko.claims.entity.Policy;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * The Level 2 oracle test: every practice claim from practice_claims.json,
 * evaluated on a freshly seeded database state, must produce exactly the
 * status / flags / estimated_payable / missing_documents / notifications
 * recorded in practice_expected.json.
 */
class PracticeEngineTest {

    private static final ObjectMapper MAPPER = new ObjectMapper().findAndRegisterModules();

    private static PoliciesFile policiesFile;
    private static SeedClaimsFile seedClaimsFile;
    private static List<PracticeClaimsFile.PracticeClaim> practiceClaims;
    private static List<PracticeExpectedFile.Expected> expected;

    @BeforeAll
    static void load() throws Exception {
        policiesFile = MAPPER.readValue(new File("seed/policies.json"), PoliciesFile.class);
        seedClaimsFile = MAPPER.readValue(new File("seed/seed_claims.json"), SeedClaimsFile.class);
        practiceClaims = MAPPER
                .readValue(new File("seed/practice_claims.json"), PracticeClaimsFile.class)
                .claims();
        expected = MAPPER
                .readValue(new File("seed/practice_expected.json"), PracticeExpectedFile.class)
                .expected();
    }

    @Test
    void allPracticeClaimsMatchExpectedOutcome() {
        assertEquals(expected.size(), practiceClaims.size(), "practice files out of sync");
        int failures = 0;
        StringBuilder report = new StringBuilder();
        for (PracticeClaimsFile.PracticeClaim pc : practiceClaims) {
            PracticeExpectedFile.Expected exp = expected.stream()
                    .filter(e -> e.claimId().equals(pc.claimId())).findFirst().orElseThrow();

            RulesEngine.Decision d = RulesEngine.evaluate(new RulesEngine.Ctx(
                    toPolicy(exp, policiesFile, pc.policyNo()),
                    null, // garage is not part of the decision
                    pc.claimType(), pc.incidentDate(), pc.reportedAt(),
                    pc.declarations(), pc.documentsSubmitted(), pc.estimate(),
                    priorSeedClaimsFor(pc.policyNo())));

            if (!assertEqualsSoft(exp.status(), d.status(), pc.claimId() + " status", report)
                    | !assertEqualsSoft(exp.flags(), d.flags(), pc.claimId() + " flags", report)
                    | !assertEqualsSoft(exp.estimatedPayableInr(), d.estimatedPayableInr(),
                            pc.claimId() + " estimated_payable_inr", report)
                    | !assertEqualsSoft(exp.missingDocuments(), d.missingDocuments(),
                            pc.claimId() + " missing_documents", report)
                    | !assertEqualsSoft(exp.notifications(), d.notifications(),
                            pc.claimId() + " notifications", report)) {
                failures++;
            }
        }
        assertEquals(0, failures, "rule engine mismatches:\n" + report);
    }

    // --------------------------------------------------------------- SLA (B5)

    @Test
    void slaActionsOnFreshSeedAt2026_12_12T18_00() {
        LocalDateTime now = LocalDateTime.parse("2026-12-12T18:00:00");
        for (SeedClaimDto s : seedClaimsFile.claims()) {
            Claim c = toClaim(s);
            String action = SlaRules.evaluate(c, now, false);
            switch (s.claimId()) {
                case "CL-0111" -> assertEquals(SlaRules.REMINDER_SENT, action, s.claimId());
                case "CL-0113" -> assertEquals(SlaRules.AUTO_CLOSED, action, s.claimId());
                case "CL-0115" -> assertEquals(SlaRules.SLA_BREACH, action, s.claimId());
                default -> assertEquals(null, action,
                        s.claimId() + " should need no SLA action at the test instant");
            }
        }
    }

    @Test
    void slaBreachEscalatesOnlyOnce() {
        Claim c = toClaim(seedClaimsFile.claims().stream()
                .filter(s -> "CL-0115".equals(s.claimId())).findFirst().orElseThrow());
        LocalDateTime now = LocalDateTime.parse("2026-12-12T18:00:00");
        assertEquals(SlaRules.SLA_BREACH, SlaRules.evaluate(c, now, false));
        assertEquals(null, SlaRules.evaluate(c, now.plusDays(1), true));
    }

    // --------------------------------------------------------------- helpers

    /** Fresh-database semantics: only the seed claims of the same policy exist. */
    private static List<Claim> priorSeedClaimsFor(String policyNo) {
        List<Claim> prior = new ArrayList<>();
        for (SeedClaimDto s : seedClaimsFile.claims()) {
            if (s.policyNo().equals(policyNo)) {
                prior.add(toClaim(s));
            }
        }
        return prior;
    }

    private static Policy toPolicy(PracticeExpectedFile.Expected forClaim, PoliciesFile file,
                                   String policyNo) {
        PolicyDto dto = file.policies().stream()
                .filter(p -> p.policyNo().equals(policyNo)).findFirst().orElse(null);
        assertNotNull(dto, "policy " + policyNo + " (for " + forClaim.claimId() + ") not found");
        return Policy.builder()
                .policyNo(dto.policyNo())
                .holderFirstName(dto.holderFirstName())
                .city(dto.city())
                .vehicleMakeModel(dto.vehicle().makeModel())
                .vehicleRegNo(dto.vehicle().regNo())
                .firstRegistrationDate(dto.vehicle().firstRegistrationDate())
                .idvInr(dto.idvInr())
                .startDate(dto.startDate())
                .endDate(dto.endDate())
                .zeroDepAddon(dto.zeroDepAddon())
                .ncbPercent(dto.ncbPercent())
                .baseOdPremiumInr(dto.baseOdPremiumInr())
                .build();
    }

    private static Claim toClaim(SeedClaimDto s) {
        return Claim.builder()
                .claimId(s.claimId())
                .policyNo(s.policyNo())
                .claimType(s.claimType())
                .incidentDate(s.incidentDate())
                .reportedAt(s.reportedAt())
                .status(s.status())
                .statusUpdatedAt(s.statusUpdatedAt())
                .remindersSent(s.remindersSent())
                .lastReminderAt(s.lastReminderAt())
                .approvedAmountInr(s.approvedAmountInr())
                .build();
    }

    private static boolean assertEqualsSoft(Object exp, Object act, String what, StringBuilder report) {
        if (exp == null ? act == null : exp.equals(act)) {
            return true;
        }
        report.append("  ").append(what).append(": expected ").append(exp)
                .append(" but was ").append(act).append('\n');
        return false;
    }
}

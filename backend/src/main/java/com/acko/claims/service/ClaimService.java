package com.acko.claims.service;

import com.acko.claims.domain.PayoutEngine;
import com.acko.claims.domain.RequiredDocuments;
import com.acko.claims.domain.RulesEngine;
import com.acko.claims.domain.SlaRules;
import com.acko.claims.domain.WorkflowRules;
import com.acko.claims.domain.WorkflowRules.Transition;
import com.acko.claims.dto.AuditResponse;
import com.acko.claims.dto.BreakdownDto;
import com.acko.claims.dto.ClaimDecisionResponse;
import com.acko.claims.dto.ClaimDetail;
import com.acko.claims.dto.ClaimRequest;
import com.acko.claims.dto.DeclarationsDto;
import com.acko.claims.dto.EstimateLineDto;
import com.acko.claims.dto.GarageDto;
import com.acko.claims.dto.NoteRequest;
import com.acko.claims.dto.NoteResponse;
import com.acko.claims.dto.OpsActionRequest;
import com.acko.claims.dto.PolicyDto;
import com.acko.claims.dto.RelatedClaimDto;
import com.acko.claims.dto.SimulateRequest;
import com.acko.claims.dto.SimulationResponse;
import com.acko.claims.dto.SlaRunResponse;
import com.acko.claims.entity.AuditEvent;
import com.acko.claims.entity.Claim;
import com.acko.claims.entity.Garage;
import com.acko.claims.entity.Note;
import com.acko.claims.entity.Policy;
import com.acko.claims.repository.AuditEventRepository;
import com.acko.claims.repository.ClaimRepository;
import com.acko.claims.repository.GarageRepository;
import com.acko.claims.repository.NoteRepository;
import com.acko.claims.repository.PolicyRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Level 1 claim lifecycle: filing, listing, detail, document uploads, notes,
 * ops status actions and the audit trail. All status changes are human-driven;
 * the Level 2 rules engine will plug in on top of this later.
 */
@Service
public class ClaimService {

    private static final Logger log = LoggerFactory.getLogger(ClaimService.class);

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {
    };
    private static final TypeReference<List<EstimateLineDto>> ESTIMATE_LIST = new TypeReference<>() {
    };

    private final ClaimRepository claimRepository;
    private final PolicyRepository policyRepository;
    private final GarageRepository garageRepository;
    private final NoteRepository noteRepository;
    private final AuditEventRepository auditEventRepository;
    private final ObjectMapper mapper;

    public ClaimService(ClaimRepository claimRepository, PolicyRepository policyRepository,
                        GarageRepository garageRepository, NoteRepository noteRepository,
                        AuditEventRepository auditEventRepository, ObjectMapper mapper) {
        this.claimRepository = claimRepository;
        this.policyRepository = policyRepository;
        this.garageRepository = garageRepository;
        this.noteRepository = noteRepository;
        this.auditEventRepository = auditEventRepository;
        this.mapper = mapper;
    }

    // ---------------------------------------------------------------- filing

    @Transactional
    public ClaimDetail file(ClaimRequest request) {
        return doFile(request, true);
    }

    /**
     * Part C judges' endpoint: same engine, but no privacy gate (the contract
     * payload has no reg_no) and the exact decision response is returned.
     */
    @Transactional
    public ClaimDecisionResponse fileAndDecide(ClaimRequest request) {
        ClaimDetail detail = doFile(request, false);
        return new ClaimDecisionResponse(detail.claimId(), detail.status(), detail.flags(),
                detail.estimatedPayableInr(), detail.missingDocuments(), detail.notifications());
    }

    private ClaimDetail doFile(ClaimRequest request, boolean requireRegNo) {
        if (request.policyNo() == null || request.policyNo().isBlank()) {
            throw new BadRequestException("policy_no is required");
        }
        if (!RequiredDocuments.isSupported(request.claimType())) {
            throw new BadRequestException("claim_type must be one of " + RequiredDocuments.supportedTypes());
        }
        if (request.incidentDate() == null) {
            throw new BadRequestException("incident_date is required");
        }
        boolean theft = "theft".equalsIgnoreCase(request.claimType().trim());
        // A stolen vehicle is not at a garage yet — garage_id is only required
        // for repair-type claims.
        if (!theft && (request.garageId() == null || request.garageId().isBlank())) {
            throw new BadRequestException("garage_id is required");
        }
        if (request.declarations() == null) {
            throw new BadRequestException("declarations is required");
        }

        // Privacy gate: customer filing requires the matching registration number too.
        if (requireRegNo) {
            verifyPolicy(request.policyNo(), request.regNo());
        }
        Policy policy = policyRepository.findById(request.policyNo())
                .orElseThrow(() -> new NotFoundException("policy " + request.policyNo() + " not found"));
        Garage garage = (request.garageId() == null || request.garageId().isBlank())
                ? null
                : garageRepository.findById(request.garageId())
                        .orElseThrow(() -> new NotFoundException(
                                "garage " + request.garageId() + " not found"));

        String claimId = (request.claimId() != null && !request.claimId().isBlank())
                ? request.claimId()
                : nextClaimId();
        if (claimRepository.existsById(claimId)) {
            throw new BadRequestException("claim " + claimId + " already exists");
        }

        List<String> documents = request.documentsSubmitted() == null
                ? List.of() : request.documentsSubmitted();
        List<EstimateLineDto> estimate = request.estimate() == null
                ? List.of() : request.estimate();

        LocalDateTime now = LocalDateTime.now();

        // ------------------------------------------------- Level 2 rules engine
        List<Claim> priorClaims = claimRepository.findByPolicyNo(policy.getPolicyNo());
        RulesEngine.Decision decision = RulesEngine.evaluate(new RulesEngine.Ctx(
                policy, garage, request.claimType().trim().toLowerCase(), request.incidentDate(),
                request.reportedAt() != null ? request.reportedAt() : now,
                request.declarations(), documents, estimate, priorClaims));

        Claim claim = Claim.builder()
                .claimId(claimId)
                .policyNo(policy.getPolicyNo())
                .garageId(garage == null ? null : garage.getGarageId())
                .claimType(request.claimType().trim().toLowerCase())
                .incidentDate(request.incidentDate())
                .reportedAt(request.reportedAt() != null ? request.reportedAt() : now)
                .description(request.description())
                .declarationsJson(toJson(request.declarations()))
                .documentsSubmittedJson(toJson(documents))
                .estimateJson(toJson(estimate))
                .status(decision.status())
                .statusUpdatedAt(now)
                .remindersSent(0)
                .estimatedPayableInr(decision.estimatedPayableInr())
                .approvedAmountInr(null)
                .flagsJson(toJson(decision.flags()))
                .notificationsJson(toJson(decision.notifications()))
                .breakdownJson(decision.breakdown() == null ? null : toJson(decision.breakdown()))
                .createdAt(now)
                .build();
        claim = claimRepository.save(claim);

        audit(claim.getClaimId(), "CUSTOMER", "CLAIM_FILED", null, claim.getStatus(), Map.of(
                "claim_type", claim.getClaimType(),
                "policy_no", claim.getPolicyNo(),
                "garage", garage == null || garage.getName() == null ? "" : garage.getName()));
        audit(claim.getClaimId(), "SYSTEM", "AUTO_TRIAGED", null, claim.getStatus(), Map.of(
                "rule_engine", "level2",
                "flags", decision.flags(),
                "estimated_payable_inr", decision.estimatedPayableInr(),
                "notifications", decision.notifications()));
        log.info("Claim {} filed for policy {} -> {} (flags {}, payable {})", claimId,
                policy.getPolicyNo(), decision.status(), decision.flags(), decision.estimatedPayableInr());
        return toDetail(claim);
    }

    // ------------------------------------------------------------- retrieval

    @Transactional(readOnly = true)
    public List<ClaimDetail> list(String status, String policyNo) {
        List<Claim> claims = (policyNo != null && !policyNo.isBlank())
                ? claimRepository.findByPolicyNo(policyNo)
                : claimRepository.findAll();
        return claims.stream()
                .filter(c -> status == null || status.isBlank() || status.equalsIgnoreCase(c.getStatus()))
                .sorted(Comparator
                        .comparing((Claim c) -> WorkflowRules.TERMINAL.contains(c.getStatus()))
                        .thenComparing(Claim::getStatusUpdatedAt,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .map(this::toDetail)
                .toList();
    }

    /**
     * Privacy gate: a customer must supply BOTH the policy number and the
     * matching vehicle registration number before any policy data is returned.
     * Never reveals whether the policy number or the registration was wrong.
     */
    @Transactional(readOnly = true)
    public PolicyDto verifyPolicy(String policyNo, String regNo) {
        if (policyNo == null || policyNo.isBlank() || regNo == null || regNo.isBlank()) {
            throw new BadRequestException("policy_no and reg_no are both required");
        }
        Policy policy = policyRepository.findById(policyNo.trim())
                .orElseThrow(() -> new NotFoundException(
                        "We couldn't find a policy with those details. Please check and try again."));
        String given = regNo.trim().toUpperCase();
        String actual = policy.getVehicleRegNo() == null ? "" : policy.getVehicleRegNo().toUpperCase();
        if (!actual.equals(given)) {
            throw new NotFoundException(
                    "We couldn't find a policy with those details. Please check and try again.");
        }
        return toPolicyDto(policy);
    }

    /** Claims of one policy — only after the privacy gate passes. */
    @Transactional(readOnly = true)
    public List<ClaimDetail> customerClaims(String policyNo, String regNo) {
        verifyPolicy(policyNo, regNo);
        return list(null, policyNo);
    }

    @Transactional(readOnly = true)
    public ClaimDetail get(String claimId) {
        return toDetail(requireClaim(claimId));
    }

    @Transactional(readOnly = true)
    public List<GarageDto> garages() {
        return garageRepository.findAll().stream().map(this::toGarageDto).toList();
    }

    // ------------------------------------------------------- customer actions

    /**
     * Customer submits one or more documents. When the last missing document of the
     * B1 checklist arrives while the claim is DOCS_PENDING, the claim returns to
     * MANUAL_REVIEW so ops can pick it up again.
     */
    @Transactional
    public ClaimDetail addDocuments(String claimId, List<String> documents) {
        Claim claim = requireClaim(claimId);
        if (WorkflowRules.TERMINAL.contains(claim.getStatus())) {
            throw new BadRequestException(
                    "claim is closed (" + claim.getStatus() + "); documents can no longer be submitted");
        }
        List<String> existing = fromJsonList(claim.getDocumentsSubmittedJson(), STRING_LIST);
        List<String> added = new ArrayList<>();
        if (documents != null) {
            for (String doc : documents) {
                String d = doc == null ? "" : doc.trim().toUpperCase();
                if (!d.isEmpty() && !existing.contains(d)) {
                    existing.add(d);
                    added.add(d);
                }
            }
        }
        if (added.isEmpty()) {
            throw new BadRequestException("no new documents supplied");
        }
        claim.setDocumentsSubmittedJson(toJson(existing));
        audit(claimId, "CUSTOMER", "DOCUMENTS_UPLOADED", claim.getStatus(), claim.getStatus(),
                Map.of("documents", added));

        if (WorkflowRules.DOCS_PENDING.equals(claim.getStatus())
                && RequiredDocuments.missing(claim.getClaimType(), existing).isEmpty()) {
            String old = claim.getStatus();
            claim.setStatus(WorkflowRules.MANUAL_REVIEW);
            claim.setStatusUpdatedAt(LocalDateTime.now());
            audit(claimId, "SYSTEM", "STATUS_CHANGED", old, claim.getStatus(),
                    Map.of("reason", "all required documents received"));
        }
        claimRepository.save(claim);
        return toDetail(claim);
    }

    // ------------------------------------------------------- financial simulator

    /**
     * Pre-submission "claim vs pay yourself" comparison. Reuses the exact
     * payout engine and NCB logic the rules engine uses, so the numbers can
     * never disagree with the eventual triage. Advice only — filing this
     * endpoint never changes any claim state.
     */
    @Transactional(readOnly = true)
    public SimulationResponse simulate(SimulateRequest request) {
        verifyPolicy(request.policyNo(), request.regNo()); // same privacy gate as filing
        if (!RequiredDocuments.isSupported(request.claimType())) {
            throw new BadRequestException("claim_type must be one of " + RequiredDocuments.supportedTypes());
        }
        if (request.incidentDate() == null) {
            throw new BadRequestException("incident_date is required");
        }
        Policy policy = policyRepository.findById(request.policyNo())
                .orElseThrow(() -> new NotFoundException("policy " + request.policyNo() + " not found"));
        List<Claim> priorClaims = claimRepository.findByPolicyNo(policy.getPolicyNo());

        boolean zeroDep = RulesEngine.zeroDepApplies(policy, priorClaims, request.incidentDate());
        BreakdownDto breakdown = PayoutEngine.compute(policy, request.incidentDate(),
                request.estimate() == null ? List.of() : request.estimate(), zeroDep);
        int stake = RulesEngine.ncbStake(policy);
        int net = breakdown.payableInr() - stake;
        String recommendation = net > 0 ? "CLAIM" : net < 0 ? "PAY_YOURSELF" : "NEUTRAL";
        return new SimulationResponse(
                breakdown.grossInr(),
                breakdown.totalDepreciationInr(),
                breakdown.deductibleInr(),
                breakdown.payableInr(),
                breakdown.zeroDepApplied(),
                policy.getNcbPercent() == null ? 0 : policy.getNcbPercent(),
                stake,
                net,
                recommendation);
    }

    // ---------------------------------------------------------- SLA automation (B5)

    /**
     * Runs the SLA rules (S1 reminder / S2 auto-close / S3 breach) over all
     * open claims at the given instant (injected "now" for deterministic tests).
     */
    @Transactional
    public SlaRunResponse runSla(LocalDateTime now) {
        LocalDateTime at = now != null ? now : LocalDateTime.now();
        List<SlaRunResponse.Action> actions = new ArrayList<>();
        List<Claim> claims = claimRepository.findAll().stream()
                .sorted(Comparator.comparing(Claim::getClaimId))
                .toList();
        for (Claim claim : claims) {
            List<String> notifications = new ArrayList<>(
                    fromJsonList(claim.getNotificationsJson(), STRING_LIST));
            String action = SlaRules.evaluate(claim, at, notifications.contains(SlaRules.SLA_BREACH));
            if (action == null) {
                continue;
            }
            switch (action) {
                case SlaRules.REMINDER_SENT -> {
                    claim.setRemindersSent((claim.getRemindersSent() == null
                            ? 0 : claim.getRemindersSent()) + 1);
                    claim.setLastReminderAt(at);
                    notifications.add("REMINDER");
                    audit(claim.getClaimId(), "SYSTEM", "SLA_REMINDER",
                            claim.getStatus(), claim.getStatus(),
                            Map.of("reminders_sent", claim.getRemindersSent(), "now", at.toString()));
                }
                case SlaRules.AUTO_CLOSED -> {
                    String old = claim.getStatus();
                    claim.setStatus(WorkflowRules.AUTO_CLOSED);
                    claim.setStatusUpdatedAt(at);
                    notifications.add("CLOSED");
                    audit(claim.getClaimId(), "SYSTEM", "SLA_AUTO_CLOSED", old, claim.getStatus(),
                            Map.of("reason", "customer did not respond to 3 document reminders",
                                    "now", at.toString()));
                }
                case SlaRules.SLA_BREACH -> {
                    notifications.add("SLA_BREACH");
                    audit(claim.getClaimId(), "SYSTEM", "SLA_BREACH",
                            claim.getStatus(), claim.getStatus(),
                            Map.of("idle_since", String.valueOf(claim.getStatusUpdatedAt()),
                                    "now", at.toString()));
                }
                default -> {
                    continue;
                }
            }
            claim.setNotificationsJson(toJson(notifications));
            claimRepository.save(claim);
            actions.add(new SlaRunResponse.Action(claim.getClaimId(), action));
        }
        log.info("SLA run at {}: {} actions", at, actions.size());
        return new SlaRunResponse(actions);
    }

    // ------------------------------------------------------------------- notes

    @Transactional
    public NoteResponse addNote(String claimId, NoteRequest request) {
        Claim claim = requireClaim(claimId);
        if (request.body() == null || request.body().isBlank()) {
            throw new BadRequestException("note body is required");
        }
        String author = (request.author() == null || request.author().isBlank())
                ? "OPS" : request.author().trim().toUpperCase();
        Note note = Note.builder()
                .claimId(claim.getClaimId())
                .author(author)
                .body(request.body())
                .visibleToCustomer(request.visibleToCustomer() == null || request.visibleToCustomer())
                .createdAt(LocalDateTime.now())
                .build();
        note = noteRepository.save(note);
        audit(claimId, author, "NOTE_ADDED", claim.getStatus(), claim.getStatus(),
                Map.of("note_id", note.getId()));
        return toNoteResponse(note);
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> notes(String claimId, boolean visibleToCustomerOnly) {
        requireClaim(claimId);
        List<Note> notes = visibleToCustomerOnly
                ? noteRepository.findByClaimIdAndVisibleToCustomerTrueOrderByCreatedAtAscIdAsc(claimId)
                : noteRepository.findByClaimIdOrderByCreatedAtAscIdAsc(claimId);
        return notes.stream().map(this::toNoteResponse).toList();
    }

    // ------------------------------------------------------------------- audit

    @Transactional(readOnly = true)
    public List<AuditResponse> auditTrail(String claimId) {
        requireClaim(claimId);
        return auditEventRepository.findByClaimIdOrderByCreatedAtAscIdAsc(claimId).stream()
                .map(this::toAuditResponse)
                .toList();
    }

    // ------------------------------------------------------------- ops actions

    @Transactional
    public ClaimDetail act(String claimId, OpsActionRequest request) {
        if (request.action() == null || request.action().isBlank()) {
            throw new BadRequestException("action is required");
        }
        Transition transition = WorkflowRules.ACTIONS.get(request.action().trim().toUpperCase());
        if (transition == null) {
            throw new BadRequestException("unknown action '" + request.action()
                    + "'; valid actions: " + WorkflowRules.ACTIONS.keySet());
        }
        Claim claim = requireClaim(claimId);
        if (!transition.allowsFrom(claim.getStatus())) {
            throw new BadRequestException("action " + transition.action()
                    + " is not allowed from status " + claim.getStatus());
        }
        if (transition.requiresReason()
                && (request.reason() == null || request.reason().isBlank())) {
            throw new BadRequestException("action " + transition.action() + " requires a reason");
        }
        if (transition.requiresAmount()
                && (request.approvedAmountInr() == null || request.approvedAmountInr() <= 0)) {
            throw new BadRequestException("action " + transition.action()
                    + " requires approved_amount_inr greater than 0");
        }

        String oldStatus = claim.getStatus();
        claim.setStatus(transition.targetStatus());
        claim.setStatusUpdatedAt(LocalDateTime.now());
        if (transition.requiresAmount() || ("SETTLE".equals(transition.action())
                && request.approvedAmountInr() != null)) {
            claim.setApprovedAmountInr(request.approvedAmountInr());
        }
        claimRepository.save(claim);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("action", transition.action());
        if (request.reason() != null) {
            detail.put("reason", request.reason());
        }
        if (request.approvedAmountInr() != null) {
            detail.put("amount_inr", request.approvedAmountInr());
        }
        audit(claimId, "OPS", "STATUS_CHANGED", oldStatus, claim.getStatus(), detail);
        log.info("Claim {}: {} -> {} via {}", claimId, oldStatus, claim.getStatus(), transition.action());
        return toDetail(claim);
    }

    // ------------------------------------------------------------------ helpers

    private Claim requireClaim(String claimId) {
        return claimRepository.findById(claimId)
                .orElseThrow(() -> new NotFoundException("claim " + claimId + " not found"));
    }

    private String nextClaimId() {
        return claimRepository.findTop1ByClaimIdStartingWithOrderByClaimIdDesc("CL-")
                .map(last -> {
                    try {
                        return String.format("CL-%04d",
                                Integer.parseInt(last.getClaimId().substring(3)) + 1);
                    } catch (NumberFormatException e) {
                        return "CL-" + System.currentTimeMillis();
                    }
                })
                .orElse("CL-0117");
    }

    private void audit(String claimId, String actor, String action,
                       String oldStatus, String newStatus, Map<String, Object> detail) {
        auditEventRepository.save(AuditEvent.builder()
                .claimId(claimId)
                .actor(actor)
                .action(action)
                .oldStatus(oldStatus)
                .newStatus(newStatus)
                .detailJson(toJson(detail == null ? Map.of() : detail))
                .createdAt(LocalDateTime.now())
                .build());
    }

    private String toJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("JSON serialization failed", e);
        }
    }

    private <T> List<T> fromJsonList(String json, TypeReference<List<T>> type) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return mapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("JSON parsing failed", e);
        }
    }

    private ClaimDetail toDetail(Claim c) {
        List<String> submitted = fromJsonList(c.getDocumentsSubmittedJson(), STRING_LIST);
        Policy p = policyRepository.findById(c.getPolicyNo()).orElse(null);
        Garage g = (c.getGarageId() == null || c.getGarageId().isBlank())
                ? null
                : garageRepository.findById(c.getGarageId()).orElse(null);
        DeclarationsDto declarations = null;
        if (c.getDeclarationsJson() != null && !c.getDeclarationsJson().isBlank()) {
            try {
                declarations = mapper.readValue(c.getDeclarationsJson(), DeclarationsDto.class);
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("JSON parsing failed", e);
            }
        }
        return new ClaimDetail(
                c.getClaimId(), c.getPolicyNo(), c.getClaimType(),
                c.getIncidentDate(), c.getReportedAt(), c.getGarageId(), c.getDescription(),
                declarations, submitted,
                fromJsonList(c.getEstimateJson(), ESTIMATE_LIST),
                c.getStatus(), c.getStatusUpdatedAt(),
                c.getEstimatedPayableInr(), c.getApprovedAmountInr(),
                fromJsonList(c.getFlagsJson(), STRING_LIST),
                RequiredDocuments.missing(c.getClaimType(), submitted),
                RequiredDocuments.forType(c.getClaimType()),
                c.getRemindersSent(), c.getLastReminderAt(),
                toPolicyDto(p), toGarageDto(g),
                fromJson(c.getBreakdownJson(), BreakdownDto.class),
                fromJsonList(c.getNotificationsJson(), STRING_LIST),
                relatedClaims(c, p),
                WorkflowRules.displayActions(c.getStatus(),
                        RequiredDocuments.missing(c.getClaimType(), submitted).isEmpty()),
                c.getCreatedAt());
    }

    /**
     * Evidence behind the B2 flags — the actual previous claims that triggered
     * them. Display-only; uses the exact same windows and exclusions as
     * {@link RulesEngine} so the list can never disagree with the flag.
     */
    private List<RelatedClaimDto> relatedClaims(Claim c, Policy p) {
        List<String> flags = fromJsonList(c.getFlagsJson(), STRING_LIST);
        if (flags.isEmpty() || c.getIncidentDate() == null) {
            return List.of();
        }
        List<Claim> prior = claimRepository.findByPolicyNo(c.getPolicyNo()).stream()
                .filter(o -> !o.getClaimId().equals(c.getClaimId()))
                .toList();
        List<RelatedClaimDto> result = new ArrayList<>();

        if (flags.contains("DUPLICATE_CLAIM")) {
            for (Claim o : prior) {
                if (RulesEngine.NOT_COUNTED.contains(o.getStatus()) || o.getIncidentDate() == null) {
                    continue;
                }
                long gap = Math.abs(ChronoUnit.DAYS.between(o.getIncidentDate(), c.getIncidentDate()));
                if (gap <= RulesEngine.DUPLICATE_WINDOW_DAYS) {
                    result.add(new RelatedClaimDto(o.getClaimId(), o.getPolicyNo(), o.getClaimType(),
                            o.getStatus(), o.getIncidentDate(), o.getReportedAt(),
                            o.getEstimatedPayableInr(), (int) gap,
                            "same policy, incident " + gap + (gap == 1 ? " day" : " days")
                                    + " apart (duplicate window: "
                                    + RulesEngine.DUPLICATE_WINDOW_DAYS + " days)"));
                }
            }
        }

        if (flags.contains("ZERO_DEP_EXHAUSTED") && p != null && p.getStartDate() != null) {
            for (Claim o : prior) {
                if (!RulesEngine.APPROVED_STATUSES.contains(o.getStatus())
                        || o.getIncidentDate() == null
                        || o.getIncidentDate().isBefore(p.getStartDate())
                        || o.getIncidentDate().isAfter(p.getEndDate())) {
                    continue;
                }
                result.add(new RelatedClaimDto(o.getClaimId(), o.getPolicyNo(), o.getClaimType(),
                        o.getStatus(), o.getIncidentDate(), o.getReportedAt(),
                        o.getEstimatedPayableInr(), null,
                        "approved claim in this policy year (zero-dep quota: "
                                + RulesEngine.ZERO_DEP_CLAIMS_PER_YEAR + ")"));
            }
        }
        return result;
    }

    private <T> T fromJson(String json, Class<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return mapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("JSON parsing failed", e);
        }
    }

    private PolicyDto toPolicyDto(Policy p) {
        if (p == null) {
            return null;
        }
        return new PolicyDto(p.getPolicyNo(), p.getHolderFirstName(), p.getCity(),
                new com.acko.claims.dto.VehicleDto(p.getVehicleMakeModel(), p.getVehicleRegNo(),
                        p.getFirstRegistrationDate()),
                p.getIdvInr(), p.getStartDate(), p.getEndDate(), p.getZeroDepAddon(),
                p.getNcbPercent(), p.getBaseOdPremiumInr());
    }

    private GarageDto toGarageDto(Garage g) {
        return g == null ? null
                : new GarageDto(g.getGarageId(), g.getName(), g.getCity(), g.getNetwork());
    }

    private NoteResponse toNoteResponse(Note n) {
        return new NoteResponse(n.getId(), n.getClaimId(), n.getAuthor(), n.getBody(),
                n.getVisibleToCustomer(), n.getCreatedAt());
    }

    private AuditResponse toAuditResponse(AuditEvent e) {
        Object detail = null;
        if (e.getDetailJson() != null && !e.getDetailJson().isBlank()) {
            try {
                detail = mapper.readTree(e.getDetailJson());
            } catch (JsonProcessingException ex) {
                detail = e.getDetailJson();
            }
        }
        return new AuditResponse(e.getId(), e.getClaimId(), e.getActor(), e.getAction(),
                e.getOldStatus(), e.getNewStatus(), detail, e.getCreatedAt());
    }
}

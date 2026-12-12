package com.acko.claims.domain;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Level 1 (manual) claims workflow: every status change is driven by a human ops action.
 * Level 2 automation (B2 flags, R1-R8 triage, B5 SLA job) will extend this later.
 */
public final class WorkflowRules {

    public static final String REJECT_RECOMMENDED = "REJECT_RECOMMENDED";
    public static final String DOCS_PENDING = "DOCS_PENDING";
    public static final String MANUAL_REVIEW = "MANUAL_REVIEW";
    public static final String SENIOR_REVIEW = "SENIOR_REVIEW";
    public static final String CUSTOMER_CONFIRMATION_PENDING = "CUSTOMER_CONFIRMATION_PENDING";
    public static final String FAST_TRACK_APPROVED = "FAST_TRACK_APPROVED";
    public static final String APPROVED = "APPROVED";
    public static final String SETTLED = "SETTLED";
    public static final String REJECTED = "REJECTED";
    public static final String AUTO_CLOSED = "AUTO_CLOSED";
    public static final String WITHDRAWN = "WITHDRAWN";

    /** A freshly filed claim lands in the ops review queue (no automation in Level 1). */
    public static final String INITIAL_STATUS = MANUAL_REVIEW;

    public static final Set<String> TERMINAL = Set.of(SETTLED, REJECTED, AUTO_CLOSED, WITHDRAWN);

    public record Transition(String action, String targetStatus, Set<String> allowedFrom,
                             boolean requiresReason, boolean requiresAmount) {
        public boolean allowsFrom(String status) {
            return allowedFrom.contains(status);
        }
    }

    public static final Map<String, Transition> ACTIONS = Map.of(
            "REQUEST_DOCS", new Transition("REQUEST_DOCS", DOCS_PENDING,
                    Set.of(MANUAL_REVIEW, SENIOR_REVIEW, CUSTOMER_CONFIRMATION_PENDING, REJECT_RECOMMENDED),
                    false, false),
            "MOVE_TO_MANUAL_REVIEW", new Transition("MOVE_TO_MANUAL_REVIEW", MANUAL_REVIEW,
                    Set.of(DOCS_PENDING, SENIOR_REVIEW, CUSTOMER_CONFIRMATION_PENDING, REJECT_RECOMMENDED),
                    false, false),
            "MOVE_TO_SENIOR_REVIEW", new Transition("MOVE_TO_SENIOR_REVIEW", SENIOR_REVIEW,
                    Set.of(DOCS_PENDING, MANUAL_REVIEW, CUSTOMER_CONFIRMATION_PENDING, REJECT_RECOMMENDED),
                    false, false),
            "APPROVE", new Transition("APPROVE", APPROVED,
                    Set.of(DOCS_PENDING, MANUAL_REVIEW, SENIOR_REVIEW, CUSTOMER_CONFIRMATION_PENDING,
                            REJECT_RECOMMENDED, FAST_TRACK_APPROVED),
                    false, true),
            "REJECT", new Transition("REJECT", REJECTED,
                    Set.of(DOCS_PENDING, MANUAL_REVIEW, SENIOR_REVIEW, CUSTOMER_CONFIRMATION_PENDING,
                            REJECT_RECOMMENDED, FAST_TRACK_APPROVED, APPROVED),
                    true, false),
            "SETTLE", new Transition("SETTLE", SETTLED,
                    Set.of(APPROVED, FAST_TRACK_APPROVED),
                    false, false),
            "CLOSE", new Transition("CLOSE", AUTO_CLOSED,
                    Set.of(DOCS_PENDING, MANUAL_REVIEW, SENIOR_REVIEW, CUSTOMER_CONFIRMATION_PENDING),
                    true, false));

    private WorkflowRules() {
    }

    /**
     * Contextual actions an officer actually needs for a claim in this status —
     * a curated subset of the technically-legal transitions above, so the ops
     * UI never offers an action that doesn't make sense for the current state.
     * (The actions endpoint still validates against the full ACTIONS table.)
     */
    public static java.util.List<String> displayActions(String status, boolean docsComplete) {
        return switch (status) {
            case MANUAL_REVIEW -> docsComplete
                    ? List.of("APPROVE", "REJECT", "MOVE_TO_SENIOR_REVIEW", "REQUEST_DOCS")
                    : List.of("REQUEST_DOCS", "MOVE_TO_SENIOR_REVIEW", "APPROVE", "REJECT");
            case DOCS_PENDING -> docsComplete
                    ? List.of("MOVE_TO_MANUAL_REVIEW", "APPROVE")
                    : List.of("MOVE_TO_MANUAL_REVIEW", "CLOSE");
            case SENIOR_REVIEW -> List.of("APPROVE", "REJECT", "REQUEST_DOCS");
            case REJECT_RECOMMENDED -> List.of("REJECT", "APPROVE", "MOVE_TO_MANUAL_REVIEW");
            case CUSTOMER_CONFIRMATION_PENDING -> List.of("MOVE_TO_MANUAL_REVIEW", "CLOSE");
            case APPROVED, FAST_TRACK_APPROVED -> List.of("SETTLE", "REJECT");
            default -> List.of(); // terminal statuses: nothing to do
        };
    }
}

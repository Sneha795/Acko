package com.acko.claims.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

class WorkflowRulesTest {

    @Test
    void initialStatusIsManualReview() {
        assertEquals(WorkflowRules.MANUAL_REVIEW, WorkflowRules.INITIAL_STATUS);
    }

    @Test
    void approveRequiresAmountAndValidSource() {
        var t = WorkflowRules.ACTIONS.get("APPROVE");
        assertTrue(t.requiresAmount());
        assertTrue(t.allowsFrom("MANUAL_REVIEW"));
        assertTrue(t.allowsFrom("DOCS_PENDING"));
        assertFalse(t.allowsFrom("SETTLED"));
    }

    @Test
    void settleOnlyFromApprovedStates() {
        assertEquals(Set.of("APPROVED", "FAST_TRACK_APPROVED"),
                WorkflowRules.ACTIONS.get("SETTLE").allowedFrom());
    }

    @Test
    void rejectRequiresReason() {
        assertTrue(WorkflowRules.ACTIONS.get("REJECT").requiresReason());
        assertFalse(WorkflowRules.ACTIONS.get("REQUEST_DOCS").requiresReason());
    }

    @Test
    void terminalStatusesCannotTransition() {
        for (String terminal : WorkflowRules.TERMINAL) {
            for (WorkflowRules.Transition t : WorkflowRules.ACTIONS.values()) {
                assertFalse(t.allowsFrom(terminal),
                        terminal + " must not allow action " + t.action());
            }
        }
    }
}

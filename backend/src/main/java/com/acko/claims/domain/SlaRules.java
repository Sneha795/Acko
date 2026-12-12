package com.acko.claims.domain;

import com.acko.claims.entity.Claim;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Level 2 SLA automation — B5.
 *
 * <ul>
 *   <li>S1 REMINDER_SENT — a DOCS_PENDING claim gets a document reminder at
 *            most every 72 hours, up to 3 reminders (the first one after the
 *            claim has been pending 48 hours).</li>
 *   <li>S2 AUTO_CLOSED — if all 3 reminders have been sent and the customer
 *            has still not responded for 7 days after the last reminder, the
 *            claim is auto-closed.</li>
 *   <li>S3 SLA_BREACH — claims sitting in MANUAL_REVIEW / SENIOR_REVIEW for
 *            more than 48 hours are escalated (flagged for ops; the status
 *            itself is not changed).</li>
 * </ul>
 */
public final class SlaRules {

    public static final int MAX_REMINDERS = 3;
    public static final Duration FIRST_REMINDER_AFTER = Duration.ofHours(48);
    public static final Duration REMINDER_INTERVAL = Duration.ofHours(72);
    public static final Duration CLOSE_AFTER_LAST_REMINDER = Duration.ofDays(7);
    public static final Duration REVIEW_BREACH_AFTER = Duration.ofHours(48);

    public static final String REMINDER_SENT = "REMINDER_SENT";
    public static final String AUTO_CLOSED = "AUTO_CLOSED";
    public static final String SLA_BREACH = "SLA_BREACH";

    private SlaRules() {
    }

    /**
     * @param alreadyBreached the claim already carries an SLA_BREACH marker
     *                        (S3 escalates only once)
     * @return the SLA action to apply, or null if none is due
     */
    public static String evaluate(Claim claim, LocalDateTime now, boolean alreadyBreached) {
        if (claim == null || now == null || WorkflowRules.TERMINAL.contains(claim.getStatus())) {
            return null;
        }
        LocalDateTime since = claim.getStatusUpdatedAt() == null ? now : claim.getStatusUpdatedAt();
        Duration age = Duration.between(since, now);
        if (age.isNegative()) {
            return null;
        }

        if (WorkflowRules.DOCS_PENDING.equals(claim.getStatus())) {
            int sent = claim.getRemindersSent() == null ? 0 : claim.getRemindersSent();
            if (sent >= MAX_REMINDERS) {
                LocalDateTime last = claim.getLastReminderAt();
                if (last != null && Duration.between(last, now).compareTo(CLOSE_AFTER_LAST_REMINDER) >= 0) {
                    return AUTO_CLOSED;
                }
                return null;
            }
            if (claim.getLastReminderAt() == null) {
                return age.compareTo(FIRST_REMINDER_AFTER) >= 0 ? REMINDER_SENT : null;
            }
            return Duration.between(claim.getLastReminderAt(), now).compareTo(REMINDER_INTERVAL) >= 0
                    ? REMINDER_SENT : null;
        }

        if (WorkflowRules.MANUAL_REVIEW.equals(claim.getStatus())
                || WorkflowRules.SENIOR_REVIEW.equals(claim.getStatus())) {
            if (!alreadyBreached && age.compareTo(REVIEW_BREACH_AFTER) > 0) {
                return SLA_BREACH;
            }
        }
        return null;
    }
}

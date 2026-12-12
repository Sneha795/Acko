package com.acko.claims.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "claims")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Claim {

    @Id
    @Column(name = "claim_id", length = 30)
    private String claimId;

    @Column(name = "policy_no", length = 20)
    private String policyNo;

    @Column(name = "garage_id", length = 20)
    private String garageId;

    @Column(name = "claim_type", length = 20)
    private String claimType;

    @Column(name = "incident_date")
    private LocalDate incidentDate;

    @Column(name = "reported_at")
    private LocalDateTime reportedAt;

    @Column(name = "description")
    private String description;

    /** Serialized JSON of the declarations object (licence, alcohol, commercial use, cause). */
    @Column(name = "declarations", columnDefinition = "CLOB")
    private String declarationsJson;

    /** Serialized JSON array of submitted document names, e.g. ["RC","PHOTOS"]. */
    @Column(name = "documents_submitted", columnDefinition = "CLOB")
    private String documentsSubmittedJson;

    /** Serialized JSON array of estimate lines: [{item, part_type, amount_inr}]. */
    @Column(name = "estimate", columnDefinition = "CLOB")
    private String estimateJson;

    @Column(name = "status", length = 40)
    private String status;

    @Column(name = "status_updated_at")
    private LocalDateTime statusUpdatedAt;

    @Column(name = "reminders_sent")
    private Integer remindersSent;

    @Column(name = "last_reminder_at")
    private LocalDateTime lastReminderAt;

    /** Computed by the Level 2 payout engine (M-rules). Null in Level 1. */
    @Column(name = "estimated_payable_inr")
    private Integer estimatedPayableInr;

    @Column(name = "approved_amount_inr")
    private Integer approvedAmountInr;

    /** Serialized JSON array of flag names (B2 flags, Level 2). */
    @Column(name = "flags", columnDefinition = "CLOB")
    private String flagsJson;

    /** Serialized JSON payout breakdown (Level 2). */
    @Column(name = "breakdown", columnDefinition = "CLOB")
    private String breakdownJson;

    /** Serialized JSON array of B4 notification type keys, e.g. ["ACK","APPROVED"]. */
    @Column(name = "notifications", columnDefinition = "CLOB")
    private String notificationsJson;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}

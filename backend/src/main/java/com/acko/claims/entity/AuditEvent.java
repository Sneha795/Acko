package com.acko.claims.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Immutable audit trail. Every mutation on a claim appends one row:
 * claim filing, status changes, notifications, document uploads, notes, SLA actions.
 * This powers the customer timeline and the ops audit history.
 */
@Entity
@Table(name = "audit_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "claim_id", length = 30)
    private String claimId;

    /** "CUSTOMER", "OPS" or "SYSTEM". */
    @Column(name = "actor", length = 20)
    private String actor;

    /** e.g. CLAIM_FILED, STATUS_CHANGED, DOCUMENTS_UPLOADED, NOTE_ADDED, REMINDER_SENT. */
    @Column(name = "action", length = 40)
    private String action;

    @Column(name = "old_status", length = 40)
    private String oldStatus;

    @Column(name = "new_status", length = 40)
    private String newStatus;

    /** Serialized JSON with evidence/reason for the event. */
    @Column(name = "detail", columnDefinition = "CLOB")
    private String detailJson;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}

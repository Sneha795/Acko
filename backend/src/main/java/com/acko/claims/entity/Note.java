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
 * Conversation notes on a claim. Ops notes can be hidden from the customer
 * (visible_to_customer = false); customer messages are always visible.
 */
@Entity
@Table(name = "notes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Note {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "claim_id", length = 30)
    private String claimId;

    /** "OPS" or "CUSTOMER". */
    @Column(name = "author", length = 20)
    private String author;

    @Column(name = "body", columnDefinition = "CLOB")
    private String body;

    @Column(name = "visible_to_customer")
    private Boolean visibleToCustomer;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}

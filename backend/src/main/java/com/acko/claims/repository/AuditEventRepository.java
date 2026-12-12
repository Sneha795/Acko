package com.acko.claims.repository;

import com.acko.claims.entity.AuditEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {

    List<AuditEvent> findByClaimIdOrderByCreatedAtAscIdAsc(String claimId);
}

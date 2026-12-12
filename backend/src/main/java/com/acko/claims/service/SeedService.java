package com.acko.claims.service;

import com.acko.claims.config.AppProperties;
import com.acko.claims.dto.GarageDto;
import com.acko.claims.dto.GaragesFile;
import com.acko.claims.dto.PoliciesFile;
import com.acko.claims.dto.PolicyDto;
import com.acko.claims.dto.ResetResponse;
import com.acko.claims.dto.SeedClaimDto;
import com.acko.claims.dto.SeedClaimsFile;
import com.acko.claims.entity.AuditEvent;
import com.acko.claims.entity.Claim;
import com.acko.claims.entity.Garage;
import com.acko.claims.entity.Policy;
import com.acko.claims.repository.AuditEventRepository;
import com.acko.claims.repository.ClaimRepository;
import com.acko.claims.repository.GarageRepository;
import com.acko.claims.repository.NoteRepository;
import com.acko.claims.repository.PolicyRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads the official seed files into the persistent H2 database.
 * Used on first startup and by POST /api/admin/reset.
 */
@Service
public class SeedService {

    private static final Logger log = LoggerFactory.getLogger(SeedService.class);

    private final AppProperties props;
    private final ObjectMapper mapper;
    private final PolicyRepository policyRepository;
    private final GarageRepository garageRepository;
    private final ClaimRepository claimRepository;
    private final NoteRepository noteRepository;
    private final AuditEventRepository auditEventRepository;

    public SeedService(AppProperties props, ObjectMapper mapper,
                       PolicyRepository policyRepository, GarageRepository garageRepository,
                       ClaimRepository claimRepository, NoteRepository noteRepository,
                       AuditEventRepository auditEventRepository) {
        this.props = props;
        this.mapper = mapper;
        this.policyRepository = policyRepository;
        this.garageRepository = garageRepository;
        this.claimRepository = claimRepository;
        this.noteRepository = noteRepository;
        this.auditEventRepository = auditEventRepository;
    }

    public boolean databaseIsEmpty() {
        return claimRepository.count() == 0;
    }

    @Transactional
    public ResetResponse reset() {
        Path dir = Path.of(props.seed().dir());
        try {
            PoliciesFile policiesFile = mapper.readValue(dir.resolve("policies.json").toFile(), PoliciesFile.class);
            GaragesFile garagesFile = mapper.readValue(dir.resolve("garages.json").toFile(), GaragesFile.class);
            SeedClaimsFile claimsFile = mapper.readValue(dir.resolve("seed_claims.json").toFile(), SeedClaimsFile.class);

            noteRepository.deleteAll();
            auditEventRepository.deleteAll();
            claimRepository.deleteAll();
            garageRepository.deleteAll();
            policyRepository.deleteAll();

            for (PolicyDto p : policiesFile.policies()) {
                policyRepository.save(Policy.builder()
                        .policyNo(p.policyNo())
                        .holderFirstName(p.holderFirstName())
                        .city(p.city())
                        .vehicleMakeModel(p.vehicle().makeModel())
                        .vehicleRegNo(p.vehicle().regNo())
                        .firstRegistrationDate(p.vehicle().firstRegistrationDate())
                        .idvInr(p.idvInr())
                        .startDate(p.startDate())
                        .endDate(p.endDate())
                        .zeroDepAddon(p.zeroDepAddon())
                        .ncbPercent(p.ncbPercent())
                        .baseOdPremiumInr(p.baseOdPremiumInr())
                        .build());
            }
            for (GarageDto g : garagesFile.garages()) {
                garageRepository.save(Garage.builder()
                        .garageId(g.garageId())
                        .name(g.name())
                        .city(g.city())
                        .network(g.network())
                        .build());
            }
            for (SeedClaimDto c : claimsFile.claims()) {
                claimRepository.save(Claim.builder()
                        .claimId(c.claimId())
                        .policyNo(c.policyNo())
                        .garageId(c.garageId())
                        .claimType(c.claimType())
                        .incidentDate(c.incidentDate())
                        .reportedAt(c.reportedAt())
                        .description(c.description())
                        .declarationsJson(mapper.writeValueAsString(c.declarations()))
                        .documentsSubmittedJson(mapper.writeValueAsString(
                                c.documentsSubmitted() == null ? List.of() : c.documentsSubmitted()))
                        .estimateJson(mapper.writeValueAsString(
                                c.estimate() == null ? List.of() : c.estimate()))
                        .status(c.status())
                        .statusUpdatedAt(c.statusUpdatedAt())
                        .remindersSent(c.remindersSent() == null ? 0 : c.remindersSent())
                        .lastReminderAt(c.lastReminderAt())
                        .estimatedPayableInr(null)
                        .approvedAmountInr(c.approvedAmountInr())
                        .flagsJson("[]")
                        .breakdownJson(null)
                        .createdAt(c.reportedAt())
                        .build());
                // Timeline starting point for seeded claims
                auditEventRepository.save(AuditEvent.builder()
                        .claimId(c.claimId())
                        .actor("SYSTEM")
                        .action("SEEDED")
                        .oldStatus(null)
                        .newStatus(c.status())
                        .detailJson("{\"source\": \"seed_claims.json\"}")
                        .createdAt(c.reportedAt())
                        .build());
            }
            ResetResponse response = new ResetResponse("ok",
                    policiesFile.policies().size(),
                    garagesFile.garages().size(),
                    claimsFile.claims().size());
            log.info("Seed data loaded: {} policies, {} garages, {} claims",
                    response.policies(), response.garages(), response.claims());
            return response;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load seed data from " + dir.toAbsolutePath(), e);
        }
    }
}

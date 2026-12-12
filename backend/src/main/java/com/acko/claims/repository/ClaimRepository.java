package com.acko.claims.repository;

import com.acko.claims.entity.Claim;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ClaimRepository extends JpaRepository<Claim, String> {

    List<Claim> findByPolicyNo(String policyNo);

    Optional<Claim> findTop1ByClaimIdStartingWithOrderByClaimIdDesc(String prefix);

    @Query("select c.status as status, count(c) as cnt from Claim c group by c.status")
    List<StatusCount> statusCounts();

    interface StatusCount {
        String getStatus();

        Long getCnt();
    }
}

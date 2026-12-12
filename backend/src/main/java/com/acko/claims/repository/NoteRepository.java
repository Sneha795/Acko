package com.acko.claims.repository;

import com.acko.claims.entity.Note;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NoteRepository extends JpaRepository<Note, Long> {

    List<Note> findByClaimIdOrderByCreatedAtAscIdAsc(String claimId);

    List<Note> findByClaimIdAndVisibleToCustomerTrueOrderByCreatedAtAscIdAsc(String claimId);
}

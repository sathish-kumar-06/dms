package com.dms.finance.repository;

import com.dms.finance.entity.LedgerEntry;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {
    List<LedgerEntry> findByOrderIdOrderByOccurredAtAsc(UUID orderId);
    List<LedgerEntry> findByPartyTypeAndPartyIdOrderByOccurredAtDesc(String partyType, UUID partyId, Pageable pageable);
}

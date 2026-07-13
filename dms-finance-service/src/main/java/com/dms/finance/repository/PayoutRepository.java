package com.dms.finance.repository;

import com.dms.finance.entity.Payout;
import com.dms.finance.enums.PayoutStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.*;

@Repository
public interface PayoutRepository extends JpaRepository<Payout, UUID> {
    Page<Payout> findByPartyTypeAndPartyIdOrderByCreatedAtDesc(String partyType, UUID partyId, Pageable pageable);
    List<Payout> findByStatusOrderByCreatedAtAsc(PayoutStatus status);
    Optional<Payout> findByPayoutNumber(String payoutNumber);
}

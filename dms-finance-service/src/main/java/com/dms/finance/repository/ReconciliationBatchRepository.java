package com.dms.finance.repository;

import com.dms.finance.entity.ReconciliationBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.*;

@Repository
public interface ReconciliationBatchRepository extends JpaRepository<ReconciliationBatch, UUID> {
    Optional<ReconciliationBatch> findTopByOrderByRunAtDesc();
    List<ReconciliationBatch> findByStatusOrderByRunAtDesc(String status);
}

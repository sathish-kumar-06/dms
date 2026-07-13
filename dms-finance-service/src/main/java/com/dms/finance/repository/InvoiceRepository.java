package com.dms.finance.repository;

import com.dms.finance.entity.Invoice;
import com.dms.finance.enums.InvoiceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.*;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {
    Page<Invoice> findByStoreIdOrderByCreatedAtDesc(UUID storeId, Pageable pageable);
    List<Invoice> findByStatusOrderByCreatedAtAsc(InvoiceStatus status);
    Optional<Invoice> findByInvoiceNumber(String invoiceNumber);
}

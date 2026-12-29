package com.hms.fee.repository;

import com.hms.fee.entity.FeeInvoice;
import com.hms.fee.entity.FeeStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FeeInvoiceRepository extends JpaRepository<FeeInvoice, Long> {

    boolean existsByStudentIdAndBillingMonth(Long studentId, String billingMonth);

    boolean existsByTransactionReference(String transactionReference);

    @Query("""
        SELECT f FROM FeeInvoice f
        WHERE (:studentId IS NULL OR f.studentId = :studentId)
          AND (:status IS NULL OR f.status = :status)
          AND (:billingMonth IS NULL OR f.billingMonth = :billingMonth)
        """)
    Page<FeeInvoice> searchInvoices(
        @Param("studentId") Long studentId,
        @Param("status") FeeStatus status,
        @Param("billingMonth") String billingMonth,
        Pageable pageable
    );
}

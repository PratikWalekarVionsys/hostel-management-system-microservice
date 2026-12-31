package com.hms.fee.repository;

import com.hms.fee.entity.FeeInvoice;
import com.hms.fee.entity.FeeStatus;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FeeInvoiceRepository extends JpaRepository<FeeInvoice, Long> {

    boolean existsByStudentIdAndBillingMonth(Long studentId, String billingMonth);

    boolean existsByStudentIdAndBillingMonthAndStatusNot(Long studentId, String billingMonth, FeeStatus status);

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

    long countByStatus(FeeStatus status);

    long countByStudentIdAndStatus(Long studentId, FeeStatus status);

    @Query("""
        SELECT COALESCE(SUM(f.amount), 0) FROM FeeInvoice f
        WHERE (:studentId IS NULL OR f.studentId = :studentId)
          AND f.status = :status
        """)
    BigDecimal sumAmountByStatus(@Param("studentId") Long studentId, @Param("status") FeeStatus status);

    @Query("""
        SELECT f.billingMonth, f.status, COALESCE(SUM(f.amount), 0) FROM FeeInvoice f
        WHERE (:studentId IS NULL OR f.studentId = :studentId)
        GROUP BY f.billingMonth, f.status
        ORDER BY f.billingMonth ASC
        """)
    List<Object[]> sumMonthlyByStatus(@Param("studentId") Long studentId);
}

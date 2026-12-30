package com.hms.fee.service;

import com.hms.fee.dto.CreateFeeInvoiceRequest;
import com.hms.fee.dto.FeeInvoiceResponse;
import com.hms.fee.dto.FeePaidEvent;
import com.hms.fee.dto.GenerateMyRoomFeeRequest;
import com.hms.fee.dto.PayFeeRequest;
import com.hms.fee.dto.RoomBedClientResponse;
import com.hms.fee.entity.FeeInvoice;
import com.hms.fee.entity.FeePlan;
import com.hms.fee.entity.FeeStatus;
import com.hms.fee.repository.FeeInvoiceRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FeeService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final FeeInvoiceRepository feeInvoiceRepository;
    private final RoomClient roomClient;
    private final FeeEventPublisher feeEventPublisher;
    private final FeePlanService feePlanService;

    public FeeService(
        FeeInvoiceRepository feeInvoiceRepository,
        RoomClient roomClient,
        FeeEventPublisher feeEventPublisher,
        FeePlanService feePlanService
    ) {
        this.feeInvoiceRepository = feeInvoiceRepository;
        this.roomClient = roomClient;
        this.feeEventPublisher = feeEventPublisher;
        this.feePlanService = feePlanService;
    }

    @Transactional
    public FeeInvoiceResponse createInvoice(CreateFeeInvoiceRequest request) {
        if (feeInvoiceRepository.existsByStudentIdAndBillingMonth(request.studentId(), request.billingMonth())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Fee invoice already exists for student " + request.studentId() + " for " + request.billingMonth()
            );
        }

        FeeInvoice invoice = new FeeInvoice();
        invoice.setStudentId(request.studentId());
        invoice.setStudentEmail(request.studentEmail().trim());
        invoice.setRoomId(request.roomId());
        invoice.setRoomNumber(request.roomNumber().trim());
        invoice.setBedNumber(request.bedNumber().trim());
        invoice.setBillingMonth(request.billingMonth());
        invoice.setAmount(request.amount());
        invoice.setDueDate(request.dueDate());
        invoice.setStatus(FeeStatus.PENDING);
        invoice.setNotes(request.notes());

        return toResponse(feeInvoiceRepository.save(invoice));
    }

    @Transactional
    public FeeInvoiceResponse generateMyRoomInvoice(
        Long studentId,
        String studentEmail,
        String authorizationHeader,
        GenerateMyRoomFeeRequest request
    ) {
        if (feeInvoiceRepository.existsByStudentIdAndBillingMonth(studentId, request.billingMonth())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Fee invoice already exists for " + request.billingMonth()
            );
        }

        FeePlan selectedPlan = request.planId() != null
            ? feePlanService.getActivePlanOrThrow(request.planId())
            : null;

        RoomBedClientResponse allocatedBed = roomClient.getMyAllocatedBed(authorizationHeader);
        YearMonth ym = YearMonth.parse(request.billingMonth());

        int months = selectedPlan != null ? selectedPlan.getDurationMonths() : 1;
        BigDecimal discountPercent = selectedPlan != null ? selectedPlan.getDiscountPercent() : BigDecimal.ZERO;
        BigDecimal baseAmount = allocatedBed.monthlyFee().multiply(BigDecimal.valueOf(months));
        BigDecimal discountAmount = baseAmount
            .multiply(discountPercent)
            .divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal finalAmount = baseAmount.subtract(discountAmount).setScale(2, RoundingMode.HALF_UP);

        FeeInvoice invoice = new FeeInvoice();
        invoice.setStudentId(studentId);
        invoice.setStudentEmail(studentEmail);
        invoice.setRoomId(allocatedBed.roomId());
        invoice.setRoomNumber(allocatedBed.roomNumber());
        invoice.setBedNumber(allocatedBed.bedNumber());
        invoice.setBillingMonth(request.billingMonth());
        invoice.setAmount(finalAmount);
        invoice.setDurationMonths(months);
        invoice.setDiscountPercent(discountPercent);
        invoice.setDiscountAmount(discountAmount);
        if (selectedPlan != null) {
            invoice.setPlanId(selectedPlan.getId());
            invoice.setPlanName(selectedPlan.getName());
            invoice.setNotes(
                selectedPlan.getName() + " (" + months + " mo, " + discountPercent + "% off) - " + allocatedBed.hostelName()
            );
        } else {
            invoice.setNotes("Monthly room fee for " + allocatedBed.hostelName());
        }
        invoice.setDueDate(ym.atDay(10));
        invoice.setStatus(FeeStatus.PENDING);

        return toResponse(feeInvoiceRepository.save(invoice));
    }

    @Transactional
    public FeeInvoiceResponse payInvoice(Long invoiceId, Long callerUserId, String callerRole, PayFeeRequest request) {
        FeeInvoice invoice = feeInvoiceRepository.findById(invoiceId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Fee invoice not found"));

        boolean isStudent = "STUDENT".equals(callerRole);
        if (isStudent && !invoice.getStudentId().equals(callerUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only pay your own fee invoices");
        }

        if (invoice.getStatus() == FeeStatus.PAID) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invoice is already paid");
        }
        if (invoice.getStatus() == FeeStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot pay a cancelled invoice");
        }

        String txRef = (request.transactionReference() != null && !request.transactionReference().isBlank())
            ? request.transactionReference().trim()
            : "TXN-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();

        if (feeInvoiceRepository.existsByTransactionReference(txRef)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Duplicate transaction reference");
        }

        invoice.setStatus(FeeStatus.PAID);
        invoice.setPaidAt(Instant.now());
        invoice.setPaymentMethod(request.paymentMethod());
        invoice.setTransactionReference(txRef);
        if (request.notes() != null && !request.notes().isBlank()) {
            invoice.setNotes(request.notes().trim());
        }

        FeeInvoice saved = feeInvoiceRepository.save(invoice);
        feeEventPublisher.publishFeePaid(new FeePaidEvent(
            UUID.randomUUID().toString(),
            saved.getId(),
            saved.getStudentId(),
            saved.getStudentEmail(),
            saved.getRoomId(),
            saved.getRoomNumber(),
            saved.getBedNumber(),
            saved.getBillingMonth(),
            saved.getAmount(),
            saved.getPaymentMethod(),
            saved.getTransactionReference(),
            saved.getPaidAt()
        ));

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public Page<FeeInvoiceResponse> listAllInvoices(
        Long studentId,
        FeeStatus status,
        String billingMonth,
        Pageable pageable
    ) {
        String month = (billingMonth == null || billingMonth.isBlank()) ? null : billingMonth.trim();
        return feeInvoiceRepository.searchInvoices(studentId, status, month, pageable)
            .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<FeeInvoiceResponse> listMyInvoices(
        Long studentId,
        FeeStatus status,
        String billingMonth,
        Pageable pageable
    ) {
        String month = (billingMonth == null || billingMonth.isBlank()) ? null : billingMonth.trim();
        return feeInvoiceRepository.searchInvoices(studentId, status, month, pageable)
            .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public FeeInvoiceResponse getInvoiceById(Long invoiceId, Long callerUserId, String callerRole) {
        FeeInvoice invoice = feeInvoiceRepository.findById(invoiceId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Fee invoice not found"));

        if ("STUDENT".equals(callerRole) && !invoice.getStudentId().equals(callerUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only view your own fee invoices");
        }
        return toResponse(invoice);
    }

    @Transactional
    public FeeInvoiceResponse cancelInvoice(Long invoiceId) {
        FeeInvoice invoice = feeInvoiceRepository.findById(invoiceId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Fee invoice not found"));

        if (invoice.getStatus() == FeeStatus.PAID) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot cancel a paid invoice");
        }
        invoice.setStatus(FeeStatus.CANCELLED);
        return toResponse(feeInvoiceRepository.save(invoice));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getSummary(Long studentId) {
        BigDecimal totalCollected = feeInvoiceRepository.sumAmountByStatus(studentId, FeeStatus.PAID);
        BigDecimal totalPending = feeInvoiceRepository.sumAmountByStatus(studentId, FeeStatus.PENDING)
            .add(feeInvoiceRepository.sumAmountByStatus(studentId, FeeStatus.OVERDUE));
        long paidCount = studentId == null
            ? feeInvoiceRepository.countByStatus(FeeStatus.PAID)
            : feeInvoiceRepository.countByStudentIdAndStatus(studentId, FeeStatus.PAID);
        long pendingCount = studentId == null
            ? feeInvoiceRepository.countByStatus(FeeStatus.PENDING)
            : feeInvoiceRepository.countByStudentIdAndStatus(studentId, FeeStatus.PENDING);
        long overdueCount = studentId == null
            ? feeInvoiceRepository.countByStatus(FeeStatus.OVERDUE)
            : feeInvoiceRepository.countByStudentIdAndStatus(studentId, FeeStatus.OVERDUE);

        Map<String, BigDecimal[]> byMonth = new LinkedHashMap<>();
        for (Object[] row : feeInvoiceRepository.sumMonthlyByStatus(studentId)) {
            String month = String.valueOf(row[0]);
            FeeStatus status = (FeeStatus) row[1];
            BigDecimal amount = (BigDecimal) row[2];
            BigDecimal[] pair = byMonth.computeIfAbsent(month, k -> new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO });
            if (status == FeeStatus.PAID) {
                pair[0] = pair[0].add(amount);
            } else if (status == FeeStatus.PENDING || status == FeeStatus.OVERDUE) {
                pair[1] = pair[1].add(amount);
            }
        }

        List<Map<String, Object>> allMonths = byMonth.entrySet().stream()
            .map(entry -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("month", entry.getKey());
                item.put("collected", entry.getValue()[0]);
                item.put("pending", entry.getValue()[1]);
                return item;
            })
            .toList();
        int fromIndex = Math.max(0, allMonths.size() - 6);
        List<Map<String, Object>> monthlySeries = allMonths.subList(fromIndex, allMonths.size());

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalCollected", totalCollected);
        summary.put("totalPending", totalPending);
        summary.put("paidCount", paidCount);
        summary.put("pendingCount", pendingCount);
        summary.put("overdueCount", overdueCount);
        summary.put("monthlySeries", monthlySeries);
        return summary;
    }

    private FeeInvoiceResponse toResponse(FeeInvoice invoice) {
        return new FeeInvoiceResponse(
            invoice.getId(),
            invoice.getStudentId(),
            invoice.getStudentEmail(),
            invoice.getRoomId(),
            invoice.getRoomNumber(),
            invoice.getBedNumber(),
            invoice.getBillingMonth(),
            invoice.getAmount(),
            invoice.getPlanId(),
            invoice.getPlanName(),
            invoice.getDurationMonths(),
            invoice.getDiscountPercent(),
            invoice.getDiscountAmount(),
            invoice.getDueDate(),
            invoice.getStatus(),
            invoice.getPaidAt(),
            invoice.getPaymentMethod(),
            invoice.getTransactionReference(),
            invoice.getNotes(),
            invoice.getCreatedAt()
        );
    }
}

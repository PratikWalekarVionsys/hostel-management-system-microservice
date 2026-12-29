package com.hms.fee.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.hms.fee.dto.CreateFeeInvoiceRequest;
import com.hms.fee.dto.FeeInvoiceResponse;
import com.hms.fee.dto.GenerateMyRoomFeeRequest;
import com.hms.fee.dto.PayFeeRequest;
import com.hms.fee.dto.RoomBedClientResponse;
import com.hms.fee.entity.FeeInvoice;
import com.hms.fee.entity.FeePlan;
import com.hms.fee.entity.FeeStatus;
import com.hms.fee.entity.PaymentMethod;
import com.hms.fee.entity.PlanDuration;
import com.hms.fee.repository.FeeInvoiceRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class FeeServiceTest {

    @Mock
    private FeeInvoiceRepository feeInvoiceRepository;

    @Mock
    private RoomClient roomClient;

    @Mock
    private FeeEventPublisher feeEventPublisher;

    @Mock
    private FeePlanService feePlanService;

    @InjectMocks
    private FeeService feeService;

    private FeeInvoice pendingInvoice;

    @BeforeEach
    void setUp() {
        pendingInvoice = new FeeInvoice();
        ReflectionTestUtils.setField(pendingInvoice, "id", 10L);
        pendingInvoice.setStudentId(7L);
        pendingInvoice.setStudentEmail("john@hms.com");
        pendingInvoice.setRoomId(1L);
        pendingInvoice.setRoomNumber("101");
        pendingInvoice.setBedNumber("B1");
        pendingInvoice.setBillingMonth("2026-12");
        pendingInvoice.setAmount(new BigDecimal("5000.00"));
        pendingInvoice.setDueDate(LocalDate.of(2026, 12, 10));
        pendingInvoice.setStatus(FeeStatus.PENDING);
    }

    @Test
    void createInvoice_shouldSaveAndReturnInvoice_whenValid() {
        CreateFeeInvoiceRequest request = new CreateFeeInvoiceRequest(
            7L, "john@hms.com", 1L, "101", "B1", "2026-12",
            new BigDecimal("5000.00"), LocalDate.of(2026, 12, 10), "Dec rent"
        );
        when(feeInvoiceRepository.existsByStudentIdAndBillingMonth(7L, "2026-12")).thenReturn(false);
        when(feeInvoiceRepository.save(any(FeeInvoice.class))).thenReturn(pendingInvoice);

        FeeInvoiceResponse response = feeService.createInvoice(request);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.status()).isEqualTo(FeeStatus.PENDING);
        assertThat(response.amount()).isEqualByComparingTo("5000.00");
    }

    @Test
    void createInvoice_shouldThrowConflict_whenDuplicateStudentAndMonth() {
        CreateFeeInvoiceRequest request = new CreateFeeInvoiceRequest(
            7L, "john@hms.com", 1L, "101", "B1", "2026-12",
            new BigDecimal("5000.00"), LocalDate.of(2026, 12, 10), null
        );
        when(feeInvoiceRepository.existsByStudentIdAndBillingMonth(7L, "2026-12")).thenReturn(true);

        assertThatThrownBy(() -> feeService.createInvoice(request))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void generateMyRoomInvoice_shouldFetchRoomFeeAndCreateInvoice() {
        RoomBedClientResponse allocated = new RoomBedClientResponse(
            1L, "Boys Hostel A", "A", 1, "101", "DOUBLE",
            new BigDecimal("5000.00"), 100L, "B1", "OCCUPIED"
        );
        when(feeInvoiceRepository.existsByStudentIdAndBillingMonth(7L, "2026-12")).thenReturn(false);
        when(roomClient.getMyAllocatedBed("Bearer token")).thenReturn(allocated);
        when(feeInvoiceRepository.save(any(FeeInvoice.class))).thenReturn(pendingInvoice);

        FeeInvoiceResponse response = feeService.generateMyRoomInvoice(
            7L, "john@hms.com", "Bearer token", new GenerateMyRoomFeeRequest("2026-12", null)
        );

        assertThat(response.roomNumber()).isEqualTo("101");
        assertThat(response.bedNumber()).isEqualTo("B1");
        assertThat(response.amount()).isEqualByComparingTo("5000.00");
    }

    @Test
    void generateMyRoomInvoice_shouldApplyYearlyPlanDiscount() {
        RoomBedClientResponse allocated = new RoomBedClientResponse(
            1L, "Boys Hostel A", "A", 1, "101", "DOUBLE",
            new BigDecimal("5000.00"), 100L, "B1", "OCCUPIED"
        );
        FeePlan yearlyPlan = new FeePlan();
        ReflectionTestUtils.setField(yearlyPlan, "id", 5L);
        yearlyPlan.setName("Annual Saver");
        yearlyPlan.setDuration(PlanDuration.YEARLY);
        yearlyPlan.setDiscountPercent(new BigDecimal("15.00"));
        yearlyPlan.setActive(true);

        when(feeInvoiceRepository.existsByStudentIdAndBillingMonth(7L, "2026-12")).thenReturn(false);
        when(feePlanService.getActivePlanOrThrow(5L)).thenReturn(yearlyPlan);
        when(roomClient.getMyAllocatedBed("Bearer token")).thenReturn(allocated);
        when(feeInvoiceRepository.save(any(FeeInvoice.class))).thenAnswer(inv -> {
            FeeInvoice saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 22L);
            return saved;
        });

        FeeInvoiceResponse response = feeService.generateMyRoomInvoice(
            7L, "john@hms.com", "Bearer token", new GenerateMyRoomFeeRequest("2026-12", 5L)
        );

        assertThat(response.planId()).isEqualTo(5L);
        assertThat(response.planName()).isEqualTo("Annual Saver");
        assertThat(response.durationMonths()).isEqualTo(12);
        assertThat(response.discountPercent()).isEqualByComparingTo("15.00");
        assertThat(response.discountAmount()).isEqualByComparingTo("9000.00");
        assertThat(response.amount()).isEqualByComparingTo("51000.00");
    }

    @Test
    void generateMyRoomInvoice_shouldThrowConflict_whenSelectedPlanIsInactive() {
        when(feeInvoiceRepository.existsByStudentIdAndBillingMonth(7L, "2026-12")).thenReturn(false);
        when(feePlanService.getActivePlanOrThrow(9L))
            .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Selected fee plan is no longer active"));

        assertThatThrownBy(() -> feeService.generateMyRoomInvoice(
            7L, "john@hms.com", "Bearer token", new GenerateMyRoomFeeRequest("2026-12", 9L)
        ))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void payInvoice_shouldMarkPaidAndGenerateTransactionRef_whenOwnerPays() {
        when(feeInvoiceRepository.findById(10L)).thenReturn(Optional.of(pendingInvoice));
        when(feeInvoiceRepository.existsByTransactionReference(any())).thenReturn(false);
        when(feeInvoiceRepository.save(any(FeeInvoice.class))).thenAnswer(inv -> inv.getArgument(0));

        FeeInvoiceResponse response = feeService.payInvoice(
            10L, 7L, "STUDENT", new PayFeeRequest(PaymentMethod.UPI, null, "Paid via UPI")
        );

        assertThat(response.status()).isEqualTo(FeeStatus.PAID);
        assertThat(response.paymentMethod()).isEqualTo(PaymentMethod.UPI);
        assertThat(response.transactionReference()).startsWith("TXN-");
        assertThat(response.paidAt()).isNotNull();
    }

    @Test
    void payInvoice_shouldThrowForbidden_whenDifferentStudentTriesToPay() {
        when(feeInvoiceRepository.findById(10L)).thenReturn(Optional.of(pendingInvoice));

        assertThatThrownBy(() -> feeService.payInvoice(
            10L, 99L, "STUDENT", new PayFeeRequest(PaymentMethod.CARD, null, null)
        ))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void payInvoice_shouldThrowConflict_whenAlreadyPaid() {
        pendingInvoice.setStatus(FeeStatus.PAID);
        when(feeInvoiceRepository.findById(10L)).thenReturn(Optional.of(pendingInvoice));

        assertThatThrownBy(() -> feeService.payInvoice(
            10L, 7L, "STUDENT", new PayFeeRequest(PaymentMethod.UPI, null, null)
        ))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }
}

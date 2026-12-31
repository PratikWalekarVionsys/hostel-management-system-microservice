package com.hms.fee.controller;

import com.hms.fee.config.AuthenticatedUser;
import com.hms.fee.dto.CreateFeeInvoiceRequest;
import com.hms.fee.dto.CreateFeePlanRequest;
import com.hms.fee.dto.FeeInvoiceResponse;
import com.hms.fee.dto.FeePlanResponse;
import com.hms.fee.dto.GenerateMyRoomFeeRequest;
import com.hms.fee.dto.PayFeeRequest;
import com.hms.fee.dto.UpdateFeePlanRequest;
import com.hms.fee.entity.FeeStatus;
import com.hms.fee.service.FeePlanService;
import com.hms.fee.service.FeeService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fees")
public class FeeController {

    private final FeeService feeService;
    private final FeePlanService feePlanService;

    public FeeController(FeeService feeService, FeePlanService feePlanService) {
        this.feeService = feeService;
        this.feePlanService = feePlanService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<FeeInvoiceResponse> createInvoice(@Valid @RequestBody CreateFeeInvoiceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(feeService.createInvoice(request));
    }

    @PostMapping("/my-room")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<FeeInvoiceResponse> generateMyRoomInvoice(
        @Valid @RequestBody GenerateMyRoomFeeRequest request,
        @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader,
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        FeeInvoiceResponse response = feeService.generateMyRoomInvoice(
            currentUser.userId(),
            currentUser.email(),
            authorizationHeader,
            request
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{invoiceId}/pay")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN', 'WARDEN')")
    public ResponseEntity<FeeInvoiceResponse> payInvoice(
        @PathVariable Long invoiceId,
        @Valid @RequestBody PayFeeRequest request,
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(
            feeService.payInvoice(invoiceId, currentUser.userId(), currentUser.role(), request)
        );
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<Page<FeeInvoiceResponse>> listAllInvoices(
        @RequestParam(required = false) Long studentId,
        @RequestParam(required = false) FeeStatus status,
        @RequestParam(required = false) String billingMonth,
        @PageableDefault(size = 20, sort = "dueDate") Pageable pageable
    ) {
        return ResponseEntity.ok(feeService.listAllInvoices(studentId, status, billingMonth, pageable));
    }

    @GetMapping("/my-fees")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Page<FeeInvoiceResponse>> listMyInvoices(
        @RequestParam(required = false) FeeStatus status,
        @RequestParam(required = false) String billingMonth,
        @PageableDefault(size = 20, sort = "dueDate") Pageable pageable,
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(
            feeService.listMyInvoices(currentUser.userId(), status, billingMonth, pageable)
        );
    }

    @GetMapping("/{invoiceId}")
    public ResponseEntity<FeeInvoiceResponse> getInvoiceById(
        @PathVariable Long invoiceId,
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(
            feeService.getInvoiceById(invoiceId, currentUser.userId(), currentUser.role())
        );
    }

    @PostMapping("/{invoiceId}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<FeeInvoiceResponse> cancelInvoice(@PathVariable Long invoiceId) {
        return ResponseEntity.ok(feeService.cancelInvoice(invoiceId));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("service", "fee-service", "status", "UP"));
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<Map<String, Object>> getSummary() {
        return ResponseEntity.ok(feeService.getSummary(null));
    }

    @GetMapping("/my-summary")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Map<String, Object>> getMySummary(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(feeService.getSummary(currentUser.userId()));
    }

    @PostMapping("/plans")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<FeePlanResponse> createPlan(@Valid @RequestBody CreateFeePlanRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(feePlanService.createPlan(request));
    }

    @PutMapping("/plans/{planId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<FeePlanResponse> updatePlan(
        @PathVariable Long planId,
        @Valid @RequestBody UpdateFeePlanRequest request
    ) {
        return ResponseEntity.ok(feePlanService.updatePlan(planId, request));
    }

    @GetMapping("/plans/public")
    public ResponseEntity<List<FeePlanResponse>> listPublicPlans() {
        return ResponseEntity.ok(feePlanService.listPlans(false));
    }

    @GetMapping("/plans")
    public ResponseEntity<List<FeePlanResponse>> listPlans(
        @RequestParam(defaultValue = "false") boolean includeInactive,
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        boolean isStaff = currentUser != null
            && ("ADMIN".equals(currentUser.role()) || "WARDEN".equals(currentUser.role()));
        return ResponseEntity.ok(feePlanService.listPlans(isStaff && includeInactive));
    }
}

package com.hms.fee.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.fee.config.AuthenticatedUser;
import com.hms.fee.config.JwtAuthenticationFilter;
import com.hms.fee.config.JwtService;
import com.hms.fee.config.SecurityConfig;
import com.hms.fee.dto.FeeInvoiceResponse;
import com.hms.fee.dto.FeePlanResponse;
import com.hms.fee.entity.FeeStatus;
import com.hms.fee.entity.PaymentMethod;
import com.hms.fee.entity.PlanDuration;
import com.hms.fee.service.FeePlanService;
import com.hms.fee.service.FeeService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(FeeController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class FeeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FeeService feeService;

    @MockitoBean
    private FeePlanService feePlanService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void createInvoice_shouldReturn401_whenUnauthenticated() throws Exception {
        mockMvc.perform(post("/api/fees")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void createInvoice_shouldReturn403_whenCallerIsStudent() throws Exception {
        mockMvc.perform(post("/api/fees")
                .with(user("john@hms.com").roles("STUDENT"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "studentId":7,
                      "studentEmail":"john@hms.com",
                      "roomId":1,
                      "roomNumber":"101",
                      "bedNumber":"B1",
                      "billingMonth":"2026-12",
                      "amount":5000,
                      "dueDate":"2026-12-10"
                    }
                    """))
            .andExpect(status().isForbidden());
    }

    @Test
    void createInvoice_shouldReturn201_whenCallerIsWarden() throws Exception {
        FeeInvoiceResponse response = new FeeInvoiceResponse(
            10L, 7L, "john@hms.com", 1L, "101", "B1", "2026-12",
            new BigDecimal("5000"), null, null, 1, BigDecimal.ZERO, BigDecimal.ZERO,
            LocalDate.of(2026, 12, 10),
            FeeStatus.PENDING, null, null, null, "Dec rent", Instant.now()
        );
        when(feeService.createInvoice(any())).thenReturn(response);

        mockMvc.perform(post("/api/fees")
                .with(user("warden@hms.com").roles("WARDEN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "studentId":7,
                      "studentEmail":"john@hms.com",
                      "roomId":1,
                      "roomNumber":"101",
                      "bedNumber":"B1",
                      "billingMonth":"2026-12",
                      "amount":5000,
                      "dueDate":"2026-12-10",
                      "notes":"Dec rent"
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.billingMonth").value("2026-12"));
    }

    @Test
    void payInvoice_shouldReturn200_whenStudentPays() throws Exception {
        AuthenticatedUser student = new AuthenticatedUser(7L, "john@hms.com", "STUDENT");
        var auth = new UsernamePasswordAuthenticationToken(
            student, null, List.of(new SimpleGrantedAuthority("ROLE_STUDENT"))
        );

        FeeInvoiceResponse response = new FeeInvoiceResponse(
            10L, 7L, "john@hms.com", 1L, "101", "B1", "2026-12",
            new BigDecimal("5000"), null, null, 1, BigDecimal.ZERO, BigDecimal.ZERO,
            LocalDate.of(2026, 12, 10),
            FeeStatus.PAID, Instant.now(), PaymentMethod.UPI, "TXN-123", null, Instant.now()
        );
        when(feeService.payInvoice(eq(10L), eq(7L), eq("STUDENT"), any())).thenReturn(response);

        mockMvc.perform(post("/api/fees/10/pay")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"paymentMethod\":\"UPI\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PAID"))
            .andExpect(jsonPath("$.transactionReference").value("TXN-123"));
    }

    @Test
    void listMyInvoices_shouldReturn200_whenStudentRequests() throws Exception {
        AuthenticatedUser student = new AuthenticatedUser(7L, "john@hms.com", "STUDENT");
        var auth = new UsernamePasswordAuthenticationToken(
            student, null, List.of(new SimpleGrantedAuthority("ROLE_STUDENT"))
        );

        when(feeService.listMyInvoices(eq(7L), any(), any(), any()))
            .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/fees/my-fees").with(authentication(auth)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void health_shouldReturn200WithoutToken() throws Exception {
        mockMvc.perform(get("/api/fees/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.service").value("fee-service"))
            .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void createPlan_shouldReturn403_whenCallerIsWarden() throws Exception {
        mockMvc.perform(post("/api/fees/plans")
                .with(user("warden@hms.com").roles("WARDEN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Yearly\",\"duration\":\"YEARLY\",\"discountPercent\":15}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void createPlan_shouldReturn201_whenCallerIsAdmin() throws Exception {
        FeePlanResponse response = new FeePlanResponse(
            1L, "Annual Saver", PlanDuration.YEARLY, 12,
            new BigDecimal("60000.00"), new BigDecimal("15.00"), new BigDecimal("9000.00"), new BigDecimal("51000.00"),
            "15% off", true, Instant.now()
        );
        when(feePlanService.createPlan(any())).thenReturn(response);

        mockMvc.perform(post("/api/fees/plans")
                .with(user("admin@hms.com").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Annual Saver\",\"duration\":\"YEARLY\",\"basePrice\":60000,\"discountPercent\":15}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.durationMonths").value(12))
            .andExpect(jsonPath("$.basePrice").value(60000.0))
            .andExpect(jsonPath("$.finalPrice").value(51000.0))
            .andExpect(jsonPath("$.discountPercent").value(15.0));
    }

    @Test
    void createPlan_shouldReturn400_whenDiscountOver100() throws Exception {
        mockMvc.perform(post("/api/fees/plans")
                .with(user("admin@hms.com").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Bad Plan\",\"duration\":\"YEARLY\",\"discountPercent\":120}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void listPlans_shouldReturn200_whenCallerIsStudent() throws Exception {
        when(feePlanService.listPlans(false)).thenReturn(List.of(
            new FeePlanResponse(
                1L, "Annual Saver", PlanDuration.YEARLY, 12,
                new BigDecimal("60000.00"), new BigDecimal("15.00"), new BigDecimal("9000.00"), new BigDecimal("51000.00"),
                "Save 15%", true, Instant.now()
            )
        ));

        mockMvc.perform(get("/api/fees/plans")
                .with(user("john@hms.com").roles("STUDENT")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].name").value("Annual Saver"));
    }
}

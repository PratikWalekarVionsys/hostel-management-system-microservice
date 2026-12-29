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
import com.hms.fee.entity.FeeStatus;
import com.hms.fee.entity.PaymentMethod;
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
            new BigDecimal("5000"), LocalDate.of(2026, 12, 10),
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
            new BigDecimal("5000"), LocalDate.of(2026, 12, 10),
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
}

package com.hms.complaint.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.complaint.config.AuthenticatedUser;
import com.hms.complaint.config.JwtAuthenticationFilter;
import com.hms.complaint.config.JwtService;
import com.hms.complaint.config.SecurityConfig;
import com.hms.complaint.dto.ComplaintResponse;
import com.hms.complaint.entity.ComplaintCategory;
import com.hms.complaint.entity.ComplaintPriority;
import com.hms.complaint.entity.ComplaintStatus;
import com.hms.complaint.service.ComplaintService;
import java.time.Instant;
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

@WebMvcTest(ComplaintController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class ComplaintControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ComplaintService complaintService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void createComplaint_shouldReturn201_whenCallerIsStudent() throws Exception {
        AuthenticatedUser student = new AuthenticatedUser(7L, "john@hms.com", "STUDENT");
        var auth = new UsernamePasswordAuthenticationToken(
            student, null, List.of(new SimpleGrantedAuthority("ROLE_STUDENT"))
        );

        ComplaintResponse response = new ComplaintResponse(
            1L, 7L, "john@hms.com", "101", "Fan broken", "Ceiling fan not spinning",
            ComplaintCategory.ELECTRICAL, ComplaintPriority.HIGH, ComplaintStatus.OPEN,
            null, null, null, Instant.now(), Instant.now()
        );
        when(complaintService.createComplaint(eq(7L), eq("john@hms.com"), any())).thenReturn(response);

        mockMvc.perform(post("/api/complaints")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "roomNumber":"101",
                      "title":"Fan broken",
                      "description":"Ceiling fan not spinning",
                      "category":"ELECTRICAL",
                      "priority":"HIGH"
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("OPEN"))
            .andExpect(jsonPath("$.category").value("ELECTRICAL"));
    }

    @Test
    void createComplaint_shouldReturn400_whenTitleBlank() throws Exception {
        mockMvc.perform(post("/api/complaints")
                .with(user("john@hms.com").roles("STUDENT"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"\",\"description\":\"Test\",\"category\":\"WIFI\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void listAll_shouldReturn403_whenCallerIsStudent() throws Exception {
        mockMvc.perform(get("/api/complaints")
                .with(user("john@hms.com").roles("STUDENT")))
            .andExpect(status().isForbidden());
    }

    @Test
    void listAll_shouldReturn200_whenCallerIsWarden() throws Exception {
        when(complaintService.searchComplaints(any(), any(), any(), any()))
            .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/complaints")
                .with(user("warden@hms.com").roles("WARDEN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void updateStatus_shouldReturn200_whenCallerIsWarden() throws Exception {
        AuthenticatedUser warden = new AuthenticatedUser(3L, "warden@hms.com", "WARDEN");
        var auth = new UsernamePasswordAuthenticationToken(
            warden, null, List.of(new SimpleGrantedAuthority("ROLE_WARDEN"))
        );

        ComplaintResponse response = new ComplaintResponse(
            1L, 7L, "john@hms.com", "101", "Fan broken", "Ceiling fan",
            ComplaintCategory.ELECTRICAL, ComplaintPriority.HIGH, ComplaintStatus.RESOLVED,
            "Replaced capacitor", "warden@hms.com", Instant.now(), Instant.now(), Instant.now()
        );
        when(complaintService.updateStatus(eq(1L), eq("warden@hms.com"), any())).thenReturn(response);

        mockMvc.perform(patch("/api/complaints/1/status")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"RESOLVED\",\"resolutionNotes\":\"Replaced capacitor\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RESOLVED"));
    }

    @Test
    void health_shouldReturn200WithoutToken() throws Exception {
        mockMvc.perform(get("/api/complaints/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.service").value("complaint-service"))
            .andExpect(jsonPath("$.status").value("UP"));
    }
}

package com.hms.room.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.room.config.AuthenticatedUser;
import com.hms.room.config.JwtAuthenticationFilter;
import com.hms.room.config.JwtService;
import com.hms.room.config.SecurityConfig;
import com.hms.room.dto.RoomChangeRequestResponse;
import com.hms.room.entity.ChangeRequestStatus;
import com.hms.room.service.RoomChangeService;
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

@WebMvcTest(RoomChangeController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class RoomChangeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RoomChangeService roomChangeService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void createChangeRequest_shouldReturn201_whenCallerIsStudent() throws Exception {
        AuthenticatedUser student = new AuthenticatedUser(7L, "john@hms.com", "STUDENT");
        var auth = new UsernamePasswordAuthenticationToken(
            student, null, List.of(new SimpleGrantedAuthority("ROLE_STUDENT"))
        );

        RoomChangeRequestResponse response = new RoomChangeRequestResponse(
            50L, 7L, "john@hms.com", 1L, "101", 10L, "B1",
            2L, "102", 20L, "B1", "Need AC", ChangeRequestStatus.PENDING,
            null, null, null, Instant.now()
        );
        when(roomChangeService.createChangeRequest(eq(7L), eq("john@hms.com"), any())).thenReturn(response);

        mockMvc.perform(post("/api/rooms/change-requests")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"requestedRoomId\":2,\"requestedBedId\":20,\"reason\":\"Need AC\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.requestedRoomNumber").value("102"));
    }

    @Test
    void listAllRequests_shouldReturn403_whenCallerIsWarden() throws Exception {
        mockMvc.perform(get("/api/rooms/change-requests")
                .with(user("warden@hms.com").roles("WARDEN")))
            .andExpect(status().isForbidden());
    }

    @Test
    void listAllRequests_shouldReturn200_whenCallerIsAdmin() throws Exception {
        when(roomChangeService.listAllRequests(any(), any())).thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/rooms/change-requests")
                .with(user("admin@hms.com").roles("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void approveRequest_shouldReturn200_whenCallerIsAdmin() throws Exception {
        AuthenticatedUser admin = new AuthenticatedUser(1L, "admin@hms.com", "ADMIN");
        var auth = new UsernamePasswordAuthenticationToken(
            admin, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );

        RoomChangeRequestResponse response = new RoomChangeRequestResponse(
            50L, 7L, "john@hms.com", 1L, "101", 10L, "B1",
            2L, "102", 20L, "B1", "Need AC", ChangeRequestStatus.APPROVED,
            "Approved", "admin@hms.com", Instant.now(), Instant.now()
        );
        when(roomChangeService.approveRequest(eq(50L), eq("admin@hms.com"), any())).thenReturn(response);

        mockMvc.perform(post("/api/rooms/change-requests/50/approve")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"adminRemarks\":\"Approved\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void rejectRequest_shouldReturn200_whenCallerIsAdmin() throws Exception {
        AuthenticatedUser admin = new AuthenticatedUser(1L, "admin@hms.com", "ADMIN");
        var auth = new UsernamePasswordAuthenticationToken(
            admin, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );

        RoomChangeRequestResponse response = new RoomChangeRequestResponse(
            50L, 7L, "john@hms.com", 1L, "101", 10L, "B1",
            2L, "102", 20L, "B1", "Need AC", ChangeRequestStatus.REJECTED,
            "No", "admin@hms.com", Instant.now(), Instant.now()
        );
        when(roomChangeService.rejectRequest(eq(50L), eq("admin@hms.com"), any())).thenReturn(response);

        mockMvc.perform(post("/api/rooms/change-requests/50/reject")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"adminRemarks\":\"No\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REJECTED"));
    }
}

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
import com.hms.room.dto.BedResponse;
import com.hms.room.dto.MyBedResponse;
import com.hms.room.dto.RoomDetailResponse;
import com.hms.room.entity.BedStatus;
import com.hms.room.entity.RoomStatus;
import com.hms.room.entity.RoomType;
import com.hms.room.service.RoomService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(RoomController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class RoomControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RoomService roomService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void createRoom_shouldReturn401_whenUnauthenticated() throws Exception {
        mockMvc.perform(post("/api/rooms")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void createRoom_shouldReturn403_whenCallerIsStudent() throws Exception {
        mockMvc.perform(post("/api/rooms")
                .with(user("student@hms.com").roles("STUDENT"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "hostelName":"Boys Hostel A",
                      "block":"A",
                      "floor":1,
                      "roomNumber":"101",
                      "roomType":"DOUBLE",
                      "capacity":2,
                      "monthlyFee":5000
                    }
                    """))
            .andExpect(status().isForbidden());
    }

    @Test
    void createRoom_shouldReturn201_whenCallerIsWarden() throws Exception {
        RoomDetailResponse response = new RoomDetailResponse(
            1L, "Boys Hostel A", "A", 1, "101", RoomType.DOUBLE, 2, 0, 2,
            new BigDecimal("5000"), true, true, "Nice room", RoomStatus.AVAILABLE,
            List.of(new BedResponse(10L, "B1", BedStatus.AVAILABLE, null, null, null))
        );
        when(roomService.createRoom(any())).thenReturn(response);

        mockMvc.perform(post("/api/rooms")
                .with(user("warden@hms.com").roles("WARDEN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "hostelName":"Boys Hostel A",
                      "block":"A",
                      "floor":1,
                      "roomNumber":"101",
                      "roomType":"DOUBLE",
                      "capacity":2,
                      "monthlyFee":5000,
                      "hasAc":true,
                      "hasAttachedBathroom":true,
                      "description":"Nice room"
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.roomNumber").value("101"))
            .andExpect(jsonPath("$.beds[0].bedNumber").value("B1"));
    }

    @Test
    void createRoom_shouldReturn400_whenPayloadInvalid() throws Exception {
        mockMvc.perform(post("/api/rooms")
                .with(user("admin@hms.com").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"hostelName\":\"\",\"capacity\":0}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void selectBed_shouldReturn200_whenCallerIsStudent() throws Exception {
        AuthenticatedUser student = new AuthenticatedUser(7L, "john@hms.com", "STUDENT");
        var auth = new UsernamePasswordAuthenticationToken(
            student, null, List.of(new SimpleGrantedAuthority("ROLE_STUDENT"))
        );

        MyBedResponse response = new MyBedResponse(
            1L, "Boys Hostel A", "A", 1, "101", RoomType.DOUBLE,
            new BigDecimal("5000"), 10L, "B1", BedStatus.OCCUPIED, Instant.now()
        );
        when(roomService.selectBed(eq(1L), eq(10L), eq(7L), eq("john@hms.com"))).thenReturn(response);

        mockMvc.perform(post("/api/rooms/1/beds/10/select").with(authentication(auth)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.bedNumber").value("B1"))
            .andExpect(jsonPath("$.bedStatus").value("OCCUPIED"));
    }

    @Test
    void selectBed_shouldReturn403_whenCallerIsWarden() throws Exception {
        mockMvc.perform(post("/api/rooms/1/beds/10/select")
                .with(user("warden@hms.com").roles("WARDEN")))
            .andExpect(status().isForbidden());
    }

    @Test
    void getMyBed_shouldReturn401_whenUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/rooms/my-bed"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void health_shouldReturn200WithoutToken() throws Exception {
        mockMvc.perform(get("/api/rooms/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.service").value("room-service"))
            .andExpect(jsonPath("$.status").value("UP"));
    }
}

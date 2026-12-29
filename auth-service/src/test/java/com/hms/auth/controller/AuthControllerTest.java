package com.hms.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.auth.config.JwtAuthenticationFilter;
import com.hms.auth.config.SecurityConfig;
import com.hms.auth.dto.AuthResponse;
import com.hms.auth.dto.UserSummaryResponse;
import com.hms.auth.entity.Role;
import com.hms.auth.service.AuthService;
import com.hms.auth.service.JwtService;
import com.hms.auth.service.RefreshTokenService;
import java.time.Instant;
import java.util.List;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private RefreshTokenService refreshTokenService;

    @Test
    void registerStudent_shouldReturn201AndSetRefreshCookie_whenValid() throws Exception {
        AuthResponse response = new AuthResponse("access-jwt", "refresh-raw", 1L, "John", "john@hms.com", Role.STUDENT);
        when(authService.registerStudent(any())).thenReturn(response);
        when(refreshTokenService.getRefreshExpirationSeconds()).thenReturn(604800L);

        mockMvc.perform(post("/api/auth/register/student")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"John\",\"email\":\"john@hms.com\",\"password\":\"secret123\"}"))
            .andExpect(status().isCreated())
            .andExpect(header().string(HttpHeaders.SET_COOKIE, Matchers.containsString("refresh_token=refresh-raw")))
            .andExpect(jsonPath("$.accessToken").value("access-jwt"))
            .andExpect(jsonPath("$.role").value("STUDENT"));
    }

    @Test
    void registerStudent_shouldReturn400_whenEmailInvalid() throws Exception {
        mockMvc.perform(post("/api/auth/register/student")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"John\",\"email\":\"not-an-email\",\"password\":\"secret123\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void registerWarden_shouldReturn401_whenUnauthenticated() throws Exception {
        mockMvc.perform(post("/api/auth/register/warden")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Warden Bob\",\"email\":\"warden@hms.com\",\"password\":\"secret123\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void registerWarden_shouldReturn403_whenCallerIsStudent() throws Exception {
        mockMvc.perform(post("/api/auth/register/warden")
                .with(user("john@hms.com").roles("STUDENT"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Warden Bob\",\"email\":\"warden@hms.com\",\"password\":\"secret123\"}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void registerWarden_shouldReturn201_whenCallerIsAdmin() throws Exception {
        AuthResponse response = new AuthResponse("warden-jwt", "warden-refresh", 2L, "Warden Bob", "warden@hms.com", Role.WARDEN);
        when(authService.registerWarden(any())).thenReturn(response);

        mockMvc.perform(post("/api/auth/register/warden")
                .with(user("admin@hms.com").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Warden Bob\",\"email\":\"warden@hms.com\",\"password\":\"secret123\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.role").value("WARDEN"));
    }

    @Test
    void refresh_shouldReturn401_whenRefreshTokenMissing() throws Exception {
        when(authService.refresh(null))
            .thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is required"));

        mockMvc.perform(post("/api/auth/refresh"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void listUsers_shouldReturn403_whenCallerIsWarden() throws Exception {
        mockMvc.perform(get("/api/auth/users")
                .with(user("warden@hms.com").roles("WARDEN")))
            .andExpect(status().isForbidden());
    }

    @Test
    void listUsers_shouldReturn200_whenCallerIsAdmin() throws Exception {
        when(authService.listUsers(any(), any(), any()))
            .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/auth/users")
                .with(user("admin@hms.com").roles("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void suspendUser_shouldReturn200_whenCallerIsAdmin() throws Exception {
        UserSummaryResponse response = new UserSummaryResponse(
            2L, "Warden Bob", "warden@hms.com", Role.WARDEN, true, Instant.now()
        );
        when(authService.suspendUser(2L)).thenReturn(response);

        mockMvc.perform(patch("/api/auth/users/2/suspend")
                .with(user("admin@hms.com").roles("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.suspended").value(true));
    }

    @Test
    void activateUser_shouldReturn200_whenCallerIsAdmin() throws Exception {
        UserSummaryResponse response = new UserSummaryResponse(
            2L, "Warden Bob", "warden@hms.com", Role.WARDEN, false, Instant.now()
        );
        when(authService.activateUser(2L)).thenReturn(response);

        mockMvc.perform(patch("/api/auth/users/2/activate")
                .with(user("admin@hms.com").roles("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.suspended").value(false));
    }
}

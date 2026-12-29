package com.hms.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.auth.config.JwtAuthenticationFilter;
import com.hms.auth.config.SecurityConfig;
import com.hms.auth.dto.AuthResponse;
import com.hms.auth.entity.Role;
import com.hms.auth.service.AuthService;
import com.hms.auth.service.JwtService;
import com.hms.auth.service.RefreshTokenService;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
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
}

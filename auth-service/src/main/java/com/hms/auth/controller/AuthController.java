package com.hms.auth.controller;

import com.hms.auth.dto.AuthResponse;
import com.hms.auth.dto.LoginRequest;
import com.hms.auth.dto.RefreshRequest;
import com.hms.auth.dto.RegisterRequest;
import com.hms.auth.dto.UserSummaryResponse;
import com.hms.auth.entity.Role;
import com.hms.auth.service.AuthService;
import com.hms.auth.service.JwtService;
import com.hms.auth.service.RefreshTokenService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    public static final String REFRESH_COOKIE_NAME = "refresh_token";

    private final AuthService authService;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    public AuthController(
        AuthService authService,
        JwtService jwtService,
        RefreshTokenService refreshTokenService
    ) {
        this.authService = authService;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
    }

    @PostMapping("/register/student")
    public ResponseEntity<AuthResponse> registerStudent(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = authService.registerStudent(request);
        return ResponseEntity.status(HttpStatus.CREATED)
            .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(response.refreshToken()).toString())
            .body(response);
    }

    @PostMapping("/register/warden")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AuthResponse> registerWarden(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = authService.registerWarden(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(response.refreshToken()).toString())
            .body(response);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
        @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String cookieToken,
        @RequestBody(required = false) RefreshRequest body
    ) {
        String rawToken = resolveRefreshToken(cookieToken, body);
        AuthResponse response = authService.refresh(rawToken);
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(response.refreshToken()).toString())
            .body(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
        @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String cookieToken,
        @RequestBody(required = false) RefreshRequest body
    ) {
        String rawToken = resolveRefreshToken(cookieToken, body);
        authService.logout(rawToken);
        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, clearRefreshCookie().toString())
            .build();
    }

    @GetMapping("/validate")
    public ResponseEntity<Map<String, Boolean>> validateToken(
        @RequestHeader(value = "Authorization", required = false) String authHeader
    ) {
        boolean valid = authHeader != null
            && authHeader.startsWith("Bearer ")
            && jwtService.isAccessTokenValid(authHeader.substring(7));
        return ResponseEntity.ok(Map.of("valid", valid));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("service", "auth-service", "status", "UP"));
    }

    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<UserSummaryResponse>> listUsers(
        @RequestParam(required = false) Role role,
        @RequestParam(required = false) Boolean suspended,
        @PageableDefault(size = 20, sort = "id") Pageable pageable
    ) {
        return ResponseEntity.ok(authService.listUsers(role, suspended, pageable));
    }

    @PatchMapping("/users/{userId}/suspend")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserSummaryResponse> suspendUser(@PathVariable Long userId) {
        return ResponseEntity.ok(authService.suspendUser(userId));
    }

    @PatchMapping("/users/{userId}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserSummaryResponse> activateUser(@PathVariable Long userId) {
        return ResponseEntity.ok(authService.activateUser(userId));
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<Map<String, Object>> getSummary() {
        return ResponseEntity.ok(authService.getSummary());
    }

    private String resolveRefreshToken(String cookieToken, RefreshRequest body) {
        if (cookieToken != null && !cookieToken.isBlank()) {
            return cookieToken;
        }
        return body != null ? body.refreshToken() : null;
    }

    private ResponseCookie buildRefreshCookie(String refreshToken) {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, refreshToken)
            .httpOnly(true)
            .secure(false) // Set true behind HTTPS in production
            .sameSite("Lax")
            .path("/api/auth")
            .maxAge(refreshTokenService.getRefreshExpirationSeconds())
            .build();
    }

    private ResponseCookie clearRefreshCookie() {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, "")
            .httpOnly(true)
            .secure(false)
            .sameSite("Lax")
            .path("/api/auth")
            .maxAge(0)
            .build();
    }
}

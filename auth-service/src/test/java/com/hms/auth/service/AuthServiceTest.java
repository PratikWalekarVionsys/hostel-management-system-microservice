package com.hms.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.auth.dto.AuthResponse;
import com.hms.auth.dto.LoginRequest;
import com.hms.auth.dto.RegisterRequest;
import com.hms.auth.dto.UserSummaryResponse;
import com.hms.auth.entity.Role;
import com.hms.auth.entity.User;
import com.hms.auth.repository.UserRepository;
import com.hms.auth.service.RefreshTokenService.RotatedToken;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthService authService;

    private User savedStudent;
    private User savedWarden;

    @BeforeEach
    void setUp() {
        savedStudent = new User("John Student", "john@hms.com", "hashed-pw", Role.STUDENT);
        ReflectionTestUtils.setField(savedStudent, "id", 1L);

        savedWarden = new User("Warden Bob", "warden@hms.com", "hashed-pw", Role.WARDEN);
        ReflectionTestUtils.setField(savedWarden, "id", 2L);
    }

    @Test
    void registerStudent_shouldAssignStudentRoleAndReturnTokens() {
        RegisterRequest request = new RegisterRequest("John Student", "john@hms.com", "secret123");
        when(userRepository.existsByEmail("john@hms.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed-pw");
        when(userRepository.save(any(User.class))).thenReturn(savedStudent);
        when(jwtService.generateAccessToken(savedStudent)).thenReturn("access-jwt");
        when(refreshTokenService.createRefreshToken(savedStudent)).thenReturn("refresh-raw");

        AuthResponse response = authService.registerStudent(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getRole()).isEqualTo(Role.STUDENT);
        assertThat(response.accessToken()).isEqualTo("access-jwt");
        assertThat(response.refreshToken()).isEqualTo("refresh-raw");
        assertThat(response.role()).isEqualTo(Role.STUDENT);
    }

    @Test
    void registerWarden_shouldAssignWardenRoleAndReturnTokens() {
        RegisterRequest request = new RegisterRequest("Warden Bob", "warden@hms.com", "secret123");
        when(userRepository.existsByEmail("warden@hms.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed-pw");
        when(userRepository.save(any(User.class))).thenReturn(savedWarden);
        when(jwtService.generateAccessToken(savedWarden)).thenReturn("warden-jwt");
        when(refreshTokenService.createRefreshToken(savedWarden)).thenReturn("warden-refresh");

        AuthResponse response = authService.registerWarden(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getRole()).isEqualTo(Role.WARDEN);
        assertThat(response.role()).isEqualTo(Role.WARDEN);
    }

    @Test
    void registerStudent_shouldThrowConflict_whenEmailAlreadyExists() {
        RegisterRequest request = new RegisterRequest("John", "john@hms.com", "secret123");
        when(userRepository.existsByEmail("john@hms.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.registerStudent(request))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void login_shouldReturnTokens_whenCredentialsAreValid() {
        LoginRequest request = new LoginRequest("john@hms.com", "secret123");
        when(userRepository.findByEmail("john@hms.com")).thenReturn(Optional.of(savedStudent));
        when(passwordEncoder.matches("secret123", "hashed-pw")).thenReturn(true);
        when(jwtService.generateAccessToken(savedStudent)).thenReturn("access-jwt");
        when(refreshTokenService.createRefreshToken(savedStudent)).thenReturn("refresh-raw");

        AuthResponse response = authService.login(request);

        assertThat(response.accessToken()).isEqualTo("access-jwt");
        assertThat(response.refreshToken()).isEqualTo("refresh-raw");
    }

    @Test
    void login_shouldThrowUnauthorized_whenPasswordInvalid() {
        LoginRequest request = new LoginRequest("john@hms.com", "wrong");
        when(userRepository.findByEmail("john@hms.com")).thenReturn(Optional.of(savedStudent));
        when(passwordEncoder.matches("wrong", "hashed-pw")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(request))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void refresh_shouldRotateAndReturnNewTokens_whenValid() {
        when(refreshTokenService.verifyAndRotate("old-refresh"))
            .thenReturn(new RotatedToken(savedStudent, "new-refresh"));
        when(jwtService.generateAccessToken(savedStudent)).thenReturn("new-access-jwt");

        AuthResponse response = authService.refresh("old-refresh");

        assertThat(response.accessToken()).isEqualTo("new-access-jwt");
        assertThat(response.refreshToken()).isEqualTo("new-refresh");
    }

    @Test
    void logout_shouldRevokeRefreshToken() {
        authService.logout("raw-refresh");

        verify(refreshTokenService).revokeToken("raw-refresh");
    }

    @Test
    void login_shouldThrowForbidden_whenUserIsSuspended() {
        savedStudent.setSuspended(true);
        LoginRequest request = new LoginRequest("john@hms.com", "secret123");
        when(userRepository.findByEmail("john@hms.com")).thenReturn(Optional.of(savedStudent));
        when(passwordEncoder.matches("secret123", "hashed-pw")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(request))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void suspendUser_shouldMarkSuspendedAndRevokeTokens() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(savedStudent));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserSummaryResponse response = authService.suspendUser(1L);

        assertThat(response.suspended()).isTrue();
        verify(refreshTokenService).revokeAllForUser(1L);
    }

    @Test
    void suspendUser_shouldThrowConflict_whenTargetIsAdmin() {
        User admin = new User("Admin", "admin@hms.com", "pw", Role.ADMIN);
        ReflectionTestUtils.setField(admin, "id", 99L);
        when(userRepository.findById(99L)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> authService.suspendUser(99L))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void activateUser_shouldClearSuspendedFlag() {
        savedStudent.setSuspended(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(savedStudent));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserSummaryResponse response = authService.activateUser(1L);

        assertThat(response.suspended()).isFalse();
    }
}

package com.hms.auth.service;

import com.hms.auth.dto.AuthResponse;
import com.hms.auth.dto.LoginRequest;
import com.hms.auth.dto.RegisterRequest;
import com.hms.auth.dto.UserSummaryResponse;
import com.hms.auth.entity.Role;
import com.hms.auth.entity.User;
import com.hms.auth.repository.UserRepository;
import com.hms.auth.service.RefreshTokenService.RotatedToken;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        RefreshTokenService refreshTokenService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional
    public AuthResponse registerStudent(RegisterRequest request) {
        return registerWithRole(request, Role.STUDENT);
    }

    @Transactional
    public AuthResponse registerWarden(RegisterRequest request) {
        return registerWithRole(request, Role.WARDEN);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        if (user.isSuspended()) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Account is suspended. Contact administrator."
            );
        }

        return issueTokens(user);
    }

    @Transactional
    public AuthResponse refresh(String rawRefreshToken) {
        RotatedToken rotated = refreshTokenService.verifyAndRotate(rawRefreshToken);
        User user = rotated.user();
        String accessToken = jwtService.generateAccessToken(user);
        return new AuthResponse(
            accessToken,
            rotated.rawRefreshToken(),
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getRole()
        );
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenService.revokeToken(rawRefreshToken);
    }

    @Transactional(readOnly = true)
    public Page<UserSummaryResponse> listUsers(Role role, Boolean suspended, Pageable pageable) {
        return userRepository.searchUsers(role, suspended, pageable)
            .map(this::toUserSummary);
    }

    @Transactional
    public UserSummaryResponse suspendUser(Long userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (user.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot suspend an ADMIN account");
        }

        user.setSuspended(true);
        User saved = userRepository.save(user);
        refreshTokenService.revokeAllForUser(userId);
        return toUserSummary(saved);
    }

    @Transactional
    public UserSummaryResponse activateUser(Long userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        user.setSuspended(false);
        return toUserSummary(userRepository.save(user));
    }

    private AuthResponse registerWithRole(RegisterRequest request, Role role) {
        if (userRepository.existsByEmail(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        }

        User user = new User(
            request.fullName(),
            request.email(),
            passwordEncoder.encode(request.password()),
            role
        );

        User saved = userRepository.save(user);
        return issueTokens(saved);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getSummary() {
        long totalUsers = userRepository.count();
        long totalStudents = userRepository.countByRole(Role.STUDENT);
        long totalWardens = userRepository.countByRole(Role.WARDEN);
        long suspendedUsers = userRepository.countBySuspendedTrue();
        return Map.of(
            "totalUsers", totalUsers,
            "totalStudents", totalStudents,
            "totalWardens", totalWardens,
            "suspendedUsers", suspendedUsers
        );
    }

    private AuthResponse issueTokens(User user) {
        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = refreshTokenService.createRefreshToken(user);
        return new AuthResponse(
            accessToken,
            refreshToken,
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getRole()
        );
    }

    private UserSummaryResponse toUserSummary(User user) {
        return new UserSummaryResponse(
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getRole(),
            user.isSuspended(),
            user.getCreatedAt()
        );
    }
}

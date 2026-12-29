package com.hms.auth.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.auth.entity.Role;
import com.hms.auth.entity.User;
import com.hms.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AdminSeederTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private AdminSeeder adminSeeder;

    @BeforeEach
    void setUp() {
        adminSeeder = new AdminSeeder(
            userRepository,
            passwordEncoder,
            "System Admin",
            "admin@hms.com",
            "admin123"
        );
    }

    @Test
    void run_shouldSeedAdminUser_whenNotExists() {
        when(userRepository.existsByEmail("admin@hms.com")).thenReturn(false);
        when(passwordEncoder.encode("admin123")).thenReturn("encoded-admin");

        adminSeeder.run(null);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("admin@hms.com");
        assertThat(captor.getValue().getRole()).isEqualTo(Role.ADMIN);
        assertThat(captor.getValue().getPassword()).isEqualTo("encoded-admin");
    }

    @Test
    void run_shouldSkipSeeding_whenAdminAlreadyExists() {
        when(userRepository.existsByEmail("admin@hms.com")).thenReturn(true);

        adminSeeder.run(null);

        verify(userRepository, never()).save(any());
    }
}

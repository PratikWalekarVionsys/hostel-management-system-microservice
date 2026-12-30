package com.hms.student.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.hms.student.dto.StudentProfileResponse;
import com.hms.student.dto.UpsertStudentProfileRequest;
import com.hms.student.entity.ResidenceStatus;
import com.hms.student.entity.StudentProfile;
import com.hms.student.repository.StudentProfileRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    @Mock
    private StudentProfileRepository repository;

    @Mock
    private StudentEventPublisher eventPublisher;

    @InjectMocks
    private StudentService studentService;

    @Test
    void upsertMyProfile_shouldCreateProfile_whenNew() {
        UpsertStudentProfileRequest request = new UpsertStudentProfileRequest(
            "John Doe", "9876543210", "CS-2026-01", "B.Tech CSE", 2,
            "Robert Doe", "9876543211", "9876543212", "Pune, MH"
        );
        when(repository.existsByRollNumberIgnoreCaseAndUserIdNot("CS-2026-01", 7L)).thenReturn(false);
        when(repository.findByUserId(7L)).thenReturn(Optional.empty());
        when(repository.save(any(StudentProfile.class))).thenAnswer(inv -> {
            StudentProfile saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        StudentProfileResponse response = studentService.upsertMyProfile(7L, "john@hms.com", request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.userId()).isEqualTo(7L);
        assertThat(response.residenceStatus()).isEqualTo(ResidenceStatus.NOT_CHECKED_IN);
        assertThat(response.rollNumber()).isEqualTo("CS-2026-01");
    }

    @Test
    void upsertMyProfile_shouldThrowConflict_whenRollNumberTaken() {
        UpsertStudentProfileRequest request = new UpsertStudentProfileRequest(
            "John Doe", "9876543210", "CS-2026-01", "B.Tech CSE", 2,
            "Robert Doe", "9876543211", null, null
        );
        when(repository.existsByRollNumberIgnoreCaseAndUserIdNot("CS-2026-01", 7L)).thenReturn(true);

        assertThatThrownBy(() -> studentService.upsertMyProfile(7L, "john@hms.com", request))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void checkIn_shouldSetCheckedInStatusAndTimestamp() {
        StudentProfile profile = new StudentProfile();
        profile.setUserId(7L);
        profile.setResidenceStatus(ResidenceStatus.NOT_CHECKED_IN);
        when(repository.findByUserId(7L)).thenReturn(Optional.of(profile));
        when(repository.save(any(StudentProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        StudentProfileResponse response = studentService.checkIn(7L);

        assertThat(response.residenceStatus()).isEqualTo(ResidenceStatus.CHECKED_IN);
        assertThat(response.checkedInAt()).isNotNull();
    }

    @Test
    void checkOut_shouldThrowConflict_whenNotCheckedIn() {
        StudentProfile profile = new StudentProfile();
        profile.setUserId(7L);
        profile.setResidenceStatus(ResidenceStatus.NOT_CHECKED_IN);
        when(repository.findByUserId(7L)).thenReturn(Optional.of(profile));

        assertThatThrownBy(() -> studentService.checkOut(7L))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }
}

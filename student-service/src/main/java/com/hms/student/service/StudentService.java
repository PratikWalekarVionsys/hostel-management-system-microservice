package com.hms.student.service;

import com.hms.student.dto.StudentChangedEvent;
import com.hms.student.dto.StudentProfileResponse;
import com.hms.student.dto.UpsertStudentProfileRequest;
import com.hms.student.entity.ResidenceStatus;
import com.hms.student.entity.StudentProfile;
import com.hms.student.repository.StudentProfileRepository;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class StudentService {

    private final StudentProfileRepository repository;
    private final StudentEventPublisher eventPublisher;

    public StudentService(
        StudentProfileRepository repository,
        StudentEventPublisher eventPublisher
    ) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public StudentProfileResponse upsertMyProfile(
        Long userId,
        String email,
        UpsertStudentProfileRequest request
    ) {
        String roll = request.rollNumber().trim();
        if (repository.existsByRollNumberIgnoreCaseAndUserIdNot(roll, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Roll number is already registered");
        }

        StudentProfile profile = repository.findByUserId(userId).orElseGet(() -> {
            StudentProfile created = new StudentProfile();
            created.setUserId(userId);
            created.setEmail(email);
            created.setResidenceStatus(ResidenceStatus.NOT_CHECKED_IN);
            return created;
        });

        profile.setFullName(request.fullName().trim());
        profile.setPhone(request.phone().trim());
        profile.setRollNumber(roll);
        profile.setCourse(request.course().trim());
        profile.setAcademicYear(request.academicYear());
        profile.setGuardianName(request.guardianName().trim());
        profile.setGuardianPhone(request.guardianPhone().trim());
        profile.setEmergencyContact(request.emergencyContact());
        profile.setAddress(request.address());

        StudentProfile saved = repository.save(profile);
        publishChange("PROFILE_UPDATED", saved);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public StudentProfileResponse getMyProfile(Long userId) {
        StudentProfile profile = repository.findByUserId(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));
        return toResponse(profile);
    }

    @Transactional(readOnly = true)
    public Page<StudentProfileResponse> searchProfiles(
        ResidenceStatus status,
        String course,
        String query,
        Pageable pageable
    ) {
        String normalizedCourse = (course == null || course.isBlank()) ? null : course.trim();
        String normalizedQuery = (query == null || query.isBlank()) ? null : query.trim();
        return repository.searchProfiles(status, normalizedCourse, normalizedQuery, pageable)
            .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public StudentProfileResponse getByUserId(Long userId) {
        StudentProfile profile = repository.findByUserId(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));
        return toResponse(profile);
    }

    @Transactional
    public StudentProfileResponse checkIn(Long userId) {
        StudentProfile profile = repository.findByUserId(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));

        if (profile.getResidenceStatus() == ResidenceStatus.CHECKED_IN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Student is already checked in");
        }

        profile.setResidenceStatus(ResidenceStatus.CHECKED_IN);
        profile.setCheckedInAt(Instant.now());
        profile.setCheckedOutAt(null);
        StudentProfile saved = repository.save(profile);
        publishChange("CHECKED_IN", saved);
        return toResponse(saved);
    }

    @Transactional
    public StudentProfileResponse checkOut(Long userId) {
        StudentProfile profile = repository.findByUserId(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));

        if (profile.getResidenceStatus() != ResidenceStatus.CHECKED_IN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Student is not currently checked in");
        }

        profile.setResidenceStatus(ResidenceStatus.CHECKED_OUT);
        profile.setCheckedOutAt(Instant.now());
        StudentProfile saved = repository.save(profile);
        publishChange("CHECKED_OUT", saved);
        return toResponse(saved);
    }

    private void publishChange(String action, StudentProfile profile) {
        if (eventPublisher == null) {
            return;
        }
        eventPublisher.publish(new StudentChangedEvent(
            UUID.randomUUID().toString(),
            action,
            profile.getUserId(),
            profile.getEmail(),
            profile.getFullName(),
            profile.getRollNumber(),
            profile.getResidenceStatus(),
            Instant.now()
        ));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getSummary() {
        long totalProfiles = repository.count();
        long checkedIn = repository.countByResidenceStatus(ResidenceStatus.CHECKED_IN);
        long notCheckedIn = repository.countByResidenceStatus(ResidenceStatus.NOT_CHECKED_IN);
        long checkedOut = repository.countByResidenceStatus(ResidenceStatus.CHECKED_OUT);
        return Map.of(
            "totalProfiles", totalProfiles,
            "checkedIn", checkedIn,
            "notCheckedIn", notCheckedIn,
            "checkedOut", checkedOut
        );
    }

    private StudentProfileResponse toResponse(StudentProfile profile) {
        return new StudentProfileResponse(
            profile.getId(),
            profile.getUserId(),
            profile.getEmail(),
            profile.getFullName(),
            profile.getPhone(),
            profile.getRollNumber(),
            profile.getCourse(),
            profile.getAcademicYear(),
            profile.getGuardianName(),
            profile.getGuardianPhone(),
            profile.getEmergencyContact(),
            profile.getAddress(),
            profile.getResidenceStatus(),
            profile.getCheckedInAt(),
            profile.getCheckedOutAt(),
            profile.getCreatedAt(),
            profile.getUpdatedAt()
        );
    }
}

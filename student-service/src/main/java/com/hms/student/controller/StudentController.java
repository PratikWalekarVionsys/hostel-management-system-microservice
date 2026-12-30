package com.hms.student.controller;

import com.hms.student.config.AuthenticatedUser;
import com.hms.student.dto.StudentProfileResponse;
import com.hms.student.dto.UpsertStudentProfileRequest;
import com.hms.student.entity.ResidenceStatus;
import com.hms.student.service.StudentService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<StudentProfileResponse> upsertMyProfile(
        @Valid @RequestBody UpsertStudentProfileRequest request,
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(
            studentService.upsertMyProfile(currentUser.userId(), currentUser.email(), request)
        );
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<StudentProfileResponse> getMyProfile(
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(studentService.getMyProfile(currentUser.userId()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<Page<StudentProfileResponse>> listStudents(
        @RequestParam(required = false) ResidenceStatus status,
        @RequestParam(required = false) String course,
        @RequestParam(required = false) String query,
        @PageableDefault(size = 20, sort = "fullName") Pageable pageable
    ) {
        return ResponseEntity.ok(studentService.searchProfiles(status, course, query, pageable));
    }

    @GetMapping("/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<StudentProfileResponse> getByUserId(@PathVariable Long userId) {
        return ResponseEntity.ok(studentService.getByUserId(userId));
    }

    @PatchMapping("/{userId}/check-in")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<StudentProfileResponse> checkIn(@PathVariable Long userId) {
        return ResponseEntity.ok(studentService.checkIn(userId));
    }

    @PatchMapping("/{userId}/check-out")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<StudentProfileResponse> checkOut(@PathVariable Long userId) {
        return ResponseEntity.ok(studentService.checkOut(userId));
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<Map<String, Object>> getSummary() {
        return ResponseEntity.ok(studentService.getSummary());
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("service", "student-service", "status", "UP"));
    }
}

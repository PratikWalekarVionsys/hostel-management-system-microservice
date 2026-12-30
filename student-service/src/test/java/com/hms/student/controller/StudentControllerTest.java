package com.hms.student.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.student.config.AuthenticatedUser;
import com.hms.student.config.JwtAuthenticationFilter;
import com.hms.student.config.JwtService;
import com.hms.student.config.SecurityConfig;
import com.hms.student.dto.StudentProfileResponse;
import com.hms.student.entity.ResidenceStatus;
import com.hms.student.service.StudentService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(StudentController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class StudentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private StudentService studentService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void upsertMyProfile_shouldReturn200_whenCallerIsStudent() throws Exception {
        AuthenticatedUser student = new AuthenticatedUser(7L, "john@hms.com", "STUDENT");
        var auth = new UsernamePasswordAuthenticationToken(
            student, null, List.of(new SimpleGrantedAuthority("ROLE_STUDENT"))
        );

        StudentProfileResponse response = new StudentProfileResponse(
            1L, 7L, "john@hms.com", "John Doe", "9876543210", "CS-01",
            "B.Tech CSE", 2, "Robert Doe", "9876543211", null, null,
            ResidenceStatus.NOT_CHECKED_IN, null, null, Instant.now(), Instant.now()
        );
        when(studentService.upsertMyProfile(eq(7L), eq("john@hms.com"), any())).thenReturn(response);

        mockMvc.perform(put("/api/students/me")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "fullName":"John Doe",
                      "phone":"9876543210",
                      "rollNumber":"CS-01",
                      "course":"B.Tech CSE",
                      "academicYear":2,
                      "guardianName":"Robert Doe",
                      "guardianPhone":"9876543211"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.rollNumber").value("CS-01"));
    }

    @Test
    void upsertMyProfile_shouldReturn400_whenInvalidPayload() throws Exception {
        mockMvc.perform(put("/api/students/me")
                .with(user("john@hms.com").roles("STUDENT"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"\",\"phone\":\"bad\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void listStudents_shouldReturn403_whenCallerIsStudent() throws Exception {
        mockMvc.perform(get("/api/students")
                .with(user("john@hms.com").roles("STUDENT")))
            .andExpect(status().isForbidden());
    }

    @Test
    void listStudents_shouldReturn200_whenCallerIsWarden() throws Exception {
        when(studentService.searchProfiles(any(), any(), any(), any()))
            .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/students")
                .with(user("warden@hms.com").roles("WARDEN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void checkIn_shouldReturn200_whenCallerIsAdmin() throws Exception {
        StudentProfileResponse response = new StudentProfileResponse(
            1L, 7L, "john@hms.com", "John Doe", "9876543210", "CS-01",
            "B.Tech CSE", 2, "Robert Doe", "9876543211", null, null,
            ResidenceStatus.CHECKED_IN, Instant.now(), null, Instant.now(), Instant.now()
        );
        when(studentService.checkIn(7L)).thenReturn(response);

        mockMvc.perform(patch("/api/students/7/check-in")
                .with(user("admin@hms.com").roles("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.residenceStatus").value("CHECKED_IN"));
    }

    @Test
    void health_shouldReturn200WithoutToken() throws Exception {
        mockMvc.perform(get("/api/students/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.service").value("student-service"))
            .andExpect(jsonPath("$.status").value("UP"));
    }
}

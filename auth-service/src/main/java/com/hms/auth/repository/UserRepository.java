package com.hms.auth.repository;

import com.hms.auth.entity.Role;
import com.hms.auth.entity.User;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    long countByRole(Role role);
    long countBySuspendedTrue();

    @Query("""
        SELECT u FROM User u
        WHERE (:role IS NULL OR u.role = :role)
          AND (:suspended IS NULL OR u.suspended = :suspended)
        """)
    Page<User> searchUsers(
        @Param("role") Role role,
        @Param("suspended") Boolean suspended,
        Pageable pageable
    );
}

package com.pawcare.repository;

import com.pawcare.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    List<User> findByRoleOrderByIdAsc(String role);

    List<User> findByRoleAndStatus(String role, Integer status);

    long countByRole(String role);

    long countByCreatedAtBetween(java.time.LocalDateTime from, java.time.LocalDateTime to);

    long countByRoleAndCreatedAtBetween(String role, java.time.LocalDateTime from, java.time.LocalDateTime to);
}

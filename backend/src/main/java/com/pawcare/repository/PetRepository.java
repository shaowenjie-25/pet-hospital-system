package com.pawcare.repository;

import com.pawcare.domain.Pet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PetRepository extends JpaRepository<Pet, Long> {
    List<Pet> findByOwnerIdAndStatusOrderByIdDesc(Long ownerId, Integer status);

    List<Pet> findByStatusOrderByIdDesc(Integer status);

    List<Pet> findByOwnerIdOrderByIdDesc(Long ownerId);

    long countByCreatedAtBetween(java.time.LocalDateTime from, java.time.LocalDateTime to);

    Optional<Pet> findByIdAndOwnerId(Long id, Long ownerId);

    long countByOwnerIdAndStatus(Long ownerId, Integer status);

    long countByStatus(Integer status);
}

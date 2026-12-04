package com.pawcare.repository;

import com.pawcare.domain.Vet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VetRepository extends JpaRepository<Vet, Long> {
    List<Vet> findByStatusOrderByIdAsc(Integer status);

    List<Vet> findByDeptIdAndStatusOrderByIdAsc(Long deptId, Integer status);

    List<Vet> findAllByOrderByIdAsc();

    Optional<Vet> findByUserId(Long userId);

    long countByDeptId(Long deptId);
}

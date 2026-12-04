package com.pawcare.repository;

import com.pawcare.domain.Department;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DepartmentRepository extends JpaRepository<Department, Long> {
    List<Department> findByStatusOrderBySortNoAscIdAsc(Integer status);

    List<Department> findAllByOrderBySortNoAscIdAsc();

    boolean existsByCode(String code);

    Optional<Department> findByCode(String code);
}

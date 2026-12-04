package com.pawcare.repository;

import com.pawcare.domain.MedicalRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, Long> {
    Optional<MedicalRecord> findByAppointmentId(Long appointmentId);

    List<MedicalRecord> findByPetIdOrderByCreatedAtDesc(Long petId);

    List<MedicalRecord> findByVetIdOrderByCreatedAtDesc(Long vetId);

    List<MedicalRecord> findByFollowUpDateBetween(LocalDate from, LocalDate to);

    long countByVetId(Long vetId);
}

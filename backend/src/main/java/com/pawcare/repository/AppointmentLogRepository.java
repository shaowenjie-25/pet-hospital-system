package com.pawcare.repository;

import com.pawcare.domain.AppointmentLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AppointmentLogRepository extends JpaRepository<AppointmentLog, Long> {
    List<AppointmentLog> findByAppointmentIdOrderByCreatedAtAsc(Long appointmentId);
}

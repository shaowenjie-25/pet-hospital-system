package com.pawcare.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDate;

@Entity
@Table(name = "vet_schedule",
        uniqueConstraints = @UniqueConstraint(name = "uk_schedule_slot", columnNames = {"vet_id", "work_date", "period"}),
        indexes = @Index(name = "idx_schedule_date", columnList = "work_date"))
public class Schedule extends BaseEntity {
    @Column(name = "vet_id", nullable = false)
    private Long vetId;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    /** AM / PM */
    @Column(nullable = false, length = 4)
    private String period;

    @Column(nullable = false)
    private Integer capacity = 8;

    @Column(nullable = false)
    private Integer booked = 0;

    @Column(nullable = false)
    private Integer status = 1;

    public Long getVetId() {
        return vetId;
    }

    public void setVetId(Long vetId) {
        this.vetId = vetId;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(LocalDate workDate) {
        this.workDate = workDate;
    }

    public String getPeriod() {
        return period;
    }

    public void setPeriod(String period) {
        this.period = period;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }

    public Integer getBooked() {
        return booked;
    }

    public void setBooked(Integer booked) {
        this.booked = booked;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}

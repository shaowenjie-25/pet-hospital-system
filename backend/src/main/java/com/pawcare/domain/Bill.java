package com.pawcare.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bill",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_bill_no", columnNames = "bill_no"),
                @UniqueConstraint(name = "uk_bill_appt", columnNames = "appointment_id")
        },
        indexes = @Index(name = "idx_bill_owner", columnList = "owner_id"))
public class Bill extends BaseEntity {
    @Column(name = "bill_no", nullable = false, length = 32)
    private String billNo;

    @Column(name = "appointment_id", nullable = false)
    private Long appointmentId;

    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @Column(name = "pet_id", nullable = false)
    private Long petId;

    @Column(name = "vet_id")
    private Long vetId;

    @Column(name = "consult_fee", precision = 10, scale = 2, nullable = false)
    private BigDecimal consultFee = BigDecimal.ZERO;

    @Column(name = "medicine_fee", precision = 10, scale = 2, nullable = false)
    private BigDecimal medicineFee = BigDecimal.ZERO;

    @Column(name = "other_fee", precision = 10, scale = 2, nullable = false)
    private BigDecimal otherFee = BigDecimal.ZERO;

    @Column(name = "total_amount", precision = 10, scale = 2, nullable = false)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(nullable = false, length = 16)
    private String status = "UNPAID";

    @Column(name = "pay_method", length = 16)
    private String payMethod;

    private LocalDateTime paidAt;

    @Column(length = 200)
    private String remark;

    public String getBillNo() {
        return billNo;
    }

    public void setBillNo(String billNo) {
        this.billNo = billNo;
    }

    public Long getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(Long appointmentId) {
        this.appointmentId = appointmentId;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
    }

    public Long getPetId() {
        return petId;
    }

    public void setPetId(Long petId) {
        this.petId = petId;
    }

    public Long getVetId() {
        return vetId;
    }

    public void setVetId(Long vetId) {
        this.vetId = vetId;
    }

    public BigDecimal getConsultFee() {
        return consultFee;
    }

    public void setConsultFee(BigDecimal consultFee) {
        this.consultFee = consultFee;
    }

    public BigDecimal getMedicineFee() {
        return medicineFee;
    }

    public void setMedicineFee(BigDecimal medicineFee) {
        this.medicineFee = medicineFee;
    }

    public BigDecimal getOtherFee() {
        return otherFee;
    }

    public void setOtherFee(BigDecimal otherFee) {
        this.otherFee = otherFee;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPayMethod() {
        return payMethod;
    }

    public void setPayMethod(String payMethod) {
        this.payMethod = payMethod;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public void setPaidAt(LocalDateTime paidAt) {
        this.paidAt = paidAt;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}

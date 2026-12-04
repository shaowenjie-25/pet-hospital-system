package com.pawcare.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "pet", indexes = {
        @Index(name = "idx_pet_owner", columnList = "owner_id"),
        @Index(name = "idx_pet_name", columnList = "name")
})
public class Pet extends BaseEntity {
    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @Column(nullable = false, length = 40)
    private String name;

    /** DOG / CAT / RABBIT / BIRD / OTHER */
    @Column(nullable = false, length = 16)
    private String species;

    @Column(length = 40)
    private String breed;

    /** M 公 / F 母 / U 未知 */
    @Column(length = 4)
    private String gender;

    private LocalDate birthday;

    @Column(precision = 6, scale = 2)
    private BigDecimal weightKg;

    private Boolean sterilized;

    @Column(length = 200)
    private String allergy;

    @Column(length = 300)
    private String note;

    @Column(length = 200)
    private String avatar;

    @Column(nullable = false)
    private Integer status = 1;

    public Long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSpecies() {
        return species;
    }

    public void setSpecies(String species) {
        this.species = species;
    }

    public String getBreed() {
        return breed;
    }

    public void setBreed(String breed) {
        this.breed = breed;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public LocalDate getBirthday() {
        return birthday;
    }

    public void setBirthday(LocalDate birthday) {
        this.birthday = birthday;
    }

    public BigDecimal getWeightKg() {
        return weightKg;
    }

    public void setWeightKg(BigDecimal weightKg) {
        this.weightKg = weightKg;
    }

    public Boolean getSterilized() {
        return sterilized;
    }

    public void setSterilized(Boolean sterilized) {
        this.sterilized = sterilized;
    }

    public String getAllergy() {
        return allergy;
    }

    public void setAllergy(String allergy) {
        this.allergy = allergy;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}

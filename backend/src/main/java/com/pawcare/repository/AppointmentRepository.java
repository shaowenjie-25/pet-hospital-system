package com.pawcare.repository;

import com.pawcare.domain.Appointment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    Optional<Appointment> findByApptNo(String apptNo);

    /**
     * 行锁读取预约，用于签到 / 接诊 / 完成 / 取消等状态流转，
     * 避免并发重复提交时同一预约被处理两次。
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Appointment a where a.id = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") Long id);

    List<Appointment> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    List<Appointment> findByOwnerIdAndStatusOrderByCreatedAtDesc(Long ownerId, String status);

    List<Appointment> findByVetIdAndWorkDateOrderByQueueNoAsc(Long vetId, LocalDate workDate);

    List<Appointment> findByVetIdAndWorkDateAndStatusInOrderByQueueNoAsc(Long vetId, LocalDate workDate, Collection<String> statuses);

    List<Appointment> findByVetIdOrderByCreatedAtDesc(Long vetId);

    List<Appointment> findByWorkDateOrderByQueueNoAsc(LocalDate workDate);

    List<Appointment> findByWorkDateBetween(LocalDate from, LocalDate to);

    List<Appointment> findByWorkDateBeforeAndStatusIn(LocalDate workDate, Collection<String> statuses);

    List<Appointment> findByWorkDateAndStatus(LocalDate workDate, String status);

    List<Appointment> findAllByOrderByCreatedAtDesc();

    List<Appointment> findTop8ByOrderByCreatedAtDesc();

    List<Appointment> findByPetIdAndWorkDateAndPeriodAndStatusIn(Long petId, LocalDate workDate, String period, Collection<String> statuses);

    List<Appointment> findByPetIdOrderByWorkDateDescCreatedAtDesc(Long petId);

    long countByWorkDate(LocalDate workDate);

    long countByWorkDateAndStatus(LocalDate workDate, String status);

    long countByWorkDateAndStatusIn(LocalDate workDate, Collection<String> statuses);

    long countByWorkDateBetweenAndStatus(LocalDate from, LocalDate to, String status);

    long countByWorkDateBetweenAndStatusIn(LocalDate from, LocalDate to, Collection<String> statuses);

    long countByStatus(String status);

    long countByStatusIn(Collection<String> statuses);

    long countByPetIdAndStatusIn(Long petId, Collection<String> statuses);

    long countByVetIdAndWorkDate(Long vetId, LocalDate workDate);

    long countByVetIdAndStatus(Long vetId, String status);

    List<Appointment> findByStatusOrderByCreatedAtDesc(String status);

    @Query("select coalesce(max(a.queueNo), 0) from Appointment a where a.scheduleId = :scheduleId")
    int maxQueueNo(@Param("scheduleId") Long scheduleId);

    @Query("select a.deptId, count(a) from Appointment a where a.workDate between :from and :to group by a.deptId")
    List<Object[]> countGroupByDept(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** 医生接诊过的宠物 ID（用于医生端“我的患者”范围校验）。 */
    @Query("select distinct a.petId from Appointment a where a.vetId = :vetId")
    List<Long> findDistinctPetIdsByVetId(@Param("vetId") Long vetId);
}

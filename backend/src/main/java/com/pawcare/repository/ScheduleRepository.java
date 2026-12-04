package com.pawcare.repository;

import com.pawcare.domain.Schedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ScheduleRepository extends JpaRepository<Schedule, Long> {
    List<Schedule> findByVetIdAndWorkDateBetweenOrderByWorkDateAscPeriodAsc(Long vetId, LocalDate from, LocalDate to);

    List<Schedule> findByWorkDateBetweenOrderByWorkDateAscPeriodAsc(LocalDate from, LocalDate to);

    List<Schedule> findByWorkDateOrderByVetIdAscPeriodAsc(LocalDate workDate);

    List<Schedule> findByVetIdAndWorkDateGreaterThanEqualOrderByWorkDateAscPeriodAsc(Long vetId, LocalDate from);

    Optional<Schedule> findByVetIdAndWorkDateAndPeriod(Long vetId, LocalDate workDate, String period);

    boolean existsByVetIdAndWorkDateAndPeriod(Long vetId, LocalDate workDate, String period);

    /**
     * 原子占号：只有还有余量且排班开放时才会更新成功，避免并发超卖。
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Schedule s set s.booked = s.booked + 1 where s.id = :id and s.booked < s.capacity and s.status = 1")
    int reserve(@Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Schedule s set s.booked = case when s.booked > 0 then s.booked - 1 else 0 end where s.id = :id")
    int release(@Param("id") Long id);

    /** 调整号源/状态，并以读取时的已约数做乐观校验，避免覆盖并发预约。 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Schedule s set s.capacity = :capacity, s.status = :status " +
            "where s.id = :id and s.booked = :expectedBooked")
    int updateSlot(@Param("id") Long id, @Param("capacity") Integer capacity,
                   @Param("status") Integer status, @Param("expectedBooked") Integer expectedBooked);
}

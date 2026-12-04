package com.pawcare.repository;

import com.pawcare.domain.Bill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface BillRepository extends JpaRepository<Bill, Long> {
    List<Bill> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    List<Bill> findByOwnerIdAndStatusOrderByCreatedAtDesc(Long ownerId, String status);

    List<Bill> findByVetIdOrderByCreatedAtDesc(Long vetId);

    List<Bill> findByVetIdAndStatusOrderByCreatedAtDesc(Long vetId, String status);

    List<Bill> findAllByOrderByCreatedAtDesc();

    List<Bill> findByStatusOrderByCreatedAtDesc(String status);

    Optional<Bill> findByAppointmentId(Long appointmentId);

    long countByStatus(String status);

    long countByStatusAndCreatedAtBetween(String status, LocalDateTime from, LocalDateTime to);

    @Query("select coalesce(sum(b.totalAmount), 0) from Bill b where b.status = 'PAID' and b.paidAt between :from and :to")
    BigDecimal sumPaidBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select coalesce(sum(b.totalAmount), 0) from Bill b where b.status = 'PAID' and b.vetId = :vetId " +
            "and b.paidAt between :from and :to")
    BigDecimal sumPaidByVetBetween(@Param("vetId") Long vetId, @Param("from") LocalDateTime from,
                                   @Param("to") LocalDateTime to);

    /** 按日聚合已收金额，供经营报表一次查询取回。 */
    @Query("select cast(b.paidAt as date), coalesce(sum(b.totalAmount), 0) from Bill b " +
            "where b.status = 'PAID' and b.paidAt between :from and :to group by cast(b.paidAt as date)")
    List<Object[]> revenueByDay(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** 按医生聚合已收金额。 */
    @Query("select b.vetId, coalesce(sum(b.totalAmount), 0) from Bill b " +
            "where b.status = 'PAID' and b.paidAt between :from and :to group by b.vetId")
    List<Object[]> revenueByVet(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select coalesce(sum(b.totalAmount), 0) from Bill b where b.status = 'UNPAID' " +
            "and b.createdAt between :from and :to")
    BigDecimal sumUnpaidBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /**
     * 只有未支付的账单才能被支付，防止重复支付或并发支付两次。
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Bill b set b.status = 'PAID', b.payMethod = :method, b.paidAt = :paidAt " +
            "where b.id = :id and b.status = 'UNPAID'")
    int pay(@Param("id") Long id, @Param("method") String method, @Param("paidAt") LocalDateTime paidAt);

    /**
     * 退费：只有已支付账单才能退款，条件更新保证并发下只成功一次。
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Bill b set b.status = 'REFUNDED', b.remark = :remark where b.id = :id and b.status = 'PAID'")
    int refund(@Param("id") Long id, @Param("remark") String remark);
}

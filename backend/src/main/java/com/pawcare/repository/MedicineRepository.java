package com.pawcare.repository;

import com.pawcare.domain.Medicine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MedicineRepository extends JpaRepository<Medicine, Long> {
    List<Medicine> findByStatusOrderByNameAsc(Integer status);

    List<Medicine> findAllByOrderByNameAsc();

    List<Medicine> findByNameContainingOrCodeContainingOrderByNameAsc(String name, String code);

    boolean existsByCode(String code);

    @Query("select m from Medicine m where m.status = 1 and m.stock <= m.warnStock order by m.stock asc")
    List<Medicine> findLowStock();

    @Query("select count(m) from Medicine m where m.status = 1 and m.stock <= m.warnStock")
    long countLowStock();

    /**
     * 条件扣减库存，库存不足时更新 0 行，由业务层回滚整张处方。
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Medicine m set m.stock = m.stock - :qty where m.id = :id and m.stock >= :qty")
    int deductStock(@Param("id") Long id, @Param("qty") int qty);

    /** 原子入库：避免“读-改-写”与医生开方扣库存互相覆盖。 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Medicine m set m.stock = m.stock + :qty where m.id = :id")
    int increaseStock(@Param("id") Long id, @Param("qty") int qty);

    /**
     * 后台编辑药品。以读取时的库存作为乐观校验条件：
     * 如果编辑期间医生开方扣过库存，更新 0 行，由业务层提示刷新，避免旧快照覆盖。
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Medicine m set m.name = :name, m.code = :code, m.category = :category, m.spec = :spec, " +
            "m.unit = :unit, m.price = :price, m.stock = :stock, m.warnStock = :warnStock, " +
            "m.manufacturer = :manufacturer, m.status = :status, m.updatedAt = :now " +
            "where m.id = :id and m.stock = :expectedStock")
    int updateDetails(@Param("id") Long id, @Param("name") String name, @Param("code") String code,
                      @Param("category") String category, @Param("spec") String spec, @Param("unit") String unit,
                      @Param("price") java.math.BigDecimal price, @Param("stock") Integer stock,
                      @Param("warnStock") Integer warnStock, @Param("manufacturer") String manufacturer,
                      @Param("status") Integer status, @Param("now") java.time.LocalDateTime now,
                      @Param("expectedStock") Integer expectedStock);
}

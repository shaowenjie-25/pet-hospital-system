package com.pawcare.repository;

import com.pawcare.domain.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {
    List<Message> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Message> findByUserIdAndTypeOrderByCreatedAtDesc(Long userId, String type);

    long countByUserIdAndIsReadFalse(Long userId);

    boolean existsByUserIdAndBizTypeAndBizId(Long userId, String bizType, Long bizId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Message m set m.isRead = true where m.userId = :userId and m.isRead = false")
    int markAllRead(@Param("userId") Long userId);
}

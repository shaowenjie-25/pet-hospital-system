package com.pawcare.repository;

import com.pawcare.domain.Notice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NoticeRepository extends JpaRepository<Notice, Long> {
    List<Notice> findByStatusOrderByCreatedAtDesc(Integer status);

    List<Notice> findAllByOrderByCreatedAtDesc();
}

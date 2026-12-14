package com.senura.smart_grocery_finder.repository;

import com.senura.smart_grocery_finder.entity.ApiSyncLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ApiSyncLogRepository extends JpaRepository<ApiSyncLog, Long> {
    List<ApiSyncLog> findTop20ByOrderByCheckedAtDesc();
    Optional<ApiSyncLog> findTopByStatusOrderByCheckedAtDesc(String status);
    long countByStatusNot(String status);
}

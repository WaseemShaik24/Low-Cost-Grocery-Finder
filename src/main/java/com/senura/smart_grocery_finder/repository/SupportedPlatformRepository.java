package com.senura.smart_grocery_finder.repository;

import com.senura.smart_grocery_finder.entity.SupportedPlatform;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SupportedPlatformRepository extends JpaRepository<SupportedPlatform, Long> {
    List<SupportedPlatform> findAllByOrderByIdAsc();
    List<SupportedPlatform> findByActiveTrueOrderByIdAsc();
    Optional<SupportedPlatform> findByCodeIgnoreCase(String code);
}

package com.senura.smart_grocery_finder.repository;

import com.senura.smart_grocery_finder.entity.IndianState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IndianStateRepository extends JpaRepository<IndianState, Long> {
    List<IndianState> findAllByOrderByNameAsc();
    Optional<IndianState> findByNameIgnoreCase(String name);
    Optional<IndianState> findByCodeIgnoreCase(String code);
}

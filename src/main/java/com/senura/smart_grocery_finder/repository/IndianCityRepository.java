package com.senura.smart_grocery_finder.repository;

import com.senura.smart_grocery_finder.entity.IndianCity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface IndianCityRepository extends JpaRepository<IndianCity, Long> {
    List<IndianCity> findByStateIdOrderByNameAsc(Long stateId);
    List<IndianCity> findAllByOrderByNameAsc();
    Optional<IndianCity> findByNameIgnoreCase(String name);
    Optional<IndianCity> findByDefaultPincode(String defaultPincode);

    @Query("""
            SELECT c FROM IndianCity c
            WHERE (:stateId IS NULL OR c.state.id = :stateId)
              AND (:search IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR c.defaultPincode LIKE CONCAT('%', :search, '%'))
            ORDER BY c.name ASC
            """)
    List<IndianCity> searchCities(@Param("stateId") Long stateId, @Param("search") String search);
}

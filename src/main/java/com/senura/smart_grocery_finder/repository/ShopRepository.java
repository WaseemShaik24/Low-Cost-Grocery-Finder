package com.senura.smart_grocery_finder.repository;

import com.senura.smart_grocery_finder.entity.Shop;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ShopRepository extends JpaRepository<Shop, Long> {
    Optional<Shop> findByNameIgnoreCase(String name);

    List<Shop> findByActiveTrueOrderByRatingDesc();

    @Query("""
            SELECT s FROM Shop s
            WHERE (:locality IS NULL OR LOWER(s.locality) = LOWER(:locality))
              AND (:search IS NULL OR LOWER(s.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(s.locality, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(s.address, '')) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:active IS NULL OR s.active = :active)
            ORDER BY s.rating DESC, s.name ASC
            """)
    List<Shop> searchStores(
            @Param("locality") String locality,
            @Param("search") String search,
            @Param("active") Boolean active);

    @Query("SELECT DISTINCT s.locality FROM Shop s WHERE s.locality IS NOT NULL AND s.active = true ORDER BY s.locality")
    List<String> findDistinctActiveLocalities();
}

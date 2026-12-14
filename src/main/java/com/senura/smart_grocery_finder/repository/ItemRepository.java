package com.senura.smart_grocery_finder.repository;

import com.senura.smart_grocery_finder.entity.Item;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ItemRepository extends JpaRepository<Item, Long> {
    Optional<Item> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndUnitSizeIgnoreCase(String name, String unitSize);

    @Query("""
            SELECT i FROM Item i
            WHERE (:search IS NULL OR LOWER(i.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(i.brand, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(i.description, '')) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:categoryId IS NULL OR i.category.id = :categoryId)
              AND (:available IS NULL OR i.available = :available)
            """)
    Page<Item> searchProducts(
            @Param("search") String search,
            @Param("categoryId") Long categoryId,
            @Param("available") Boolean available,
            Pageable pageable);

    long countByCategoryId(Long categoryId);
}

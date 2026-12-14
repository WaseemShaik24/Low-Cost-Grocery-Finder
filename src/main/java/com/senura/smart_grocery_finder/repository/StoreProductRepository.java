package com.senura.smart_grocery_finder.repository;

import com.senura.smart_grocery_finder.entity.StoreProduct;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StoreProductRepository extends JpaRepository<StoreProduct, Long> {
    Optional<StoreProduct> findByStoreIdAndProductId(Long storeId, Long productId);

    List<StoreProduct> findByProductIdOrderByPriceAsc(Long productId);

    List<StoreProduct> findByStoreIdOrderByProductNameAsc(Long storeId);

    @Query("""
            SELECT sp FROM StoreProduct sp
            JOIN FETCH sp.store s
            JOIN FETCH sp.product p
            WHERE sp.product.id = :productId AND s.active = true
            ORDER BY sp.inStock DESC, sp.price ASC
            """)
    List<StoreProduct> findActivePricesForProduct(@Param("productId") Long productId);

    @Query("""
            SELECT sp FROM StoreProduct sp
            JOIN FETCH sp.store s
            JOIN FETCH sp.product p
            WHERE sp.product.id = :productId AND s.active = true
              AND (:city IS NULL OR LOWER(s.city) = LOWER(:city))
            ORDER BY sp.inStock DESC, sp.price ASC
            """)
    List<StoreProduct> findActivePricesForProductInCity(@Param("productId") Long productId, @Param("city") String city);

    @Query("""
            SELECT sp FROM StoreProduct sp
            JOIN FETCH sp.store s
            JOIN FETCH sp.product p
            WHERE sp.product.id IN :productIds AND s.active = true AND sp.inStock = true
            """)
    List<StoreProduct> findAvailablePricesForProducts(@Param("productIds") List<Long> productIds);

    @Query("""
            SELECT sp FROM StoreProduct sp
            JOIN FETCH sp.store s
            JOIN FETCH sp.product p
            WHERE s.active = true AND sp.inStock = true AND sp.mrp IS NOT NULL AND sp.mrp > sp.price
            ORDER BY ((sp.mrp - sp.price) / sp.mrp) DESC
            """)
    List<StoreProduct> findTopDiscountDeals();
}

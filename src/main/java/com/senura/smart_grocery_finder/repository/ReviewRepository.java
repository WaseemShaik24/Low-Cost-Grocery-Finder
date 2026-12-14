package com.senura.smart_grocery_finder.repository;

import com.senura.smart_grocery_finder.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByProductIdOrderByCreatedAtDesc(Long productId);
    List<Review> findByStoreIdOrderByCreatedAtDesc(Long storeId);
    List<Review> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<Review> findAllByOrderByCreatedAtDesc();

    boolean existsByUserIdAndProductId(Long userId, Long productId);
    boolean existsByUserIdAndStoreId(Long userId, Long storeId);
}

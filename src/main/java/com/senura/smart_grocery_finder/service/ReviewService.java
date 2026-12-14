package com.senura.smart_grocery_finder.service;

import com.senura.smart_grocery_finder.dto.ReviewRequest;
import com.senura.smart_grocery_finder.dto.ReviewResponse;
import com.senura.smart_grocery_finder.entity.Item;
import com.senura.smart_grocery_finder.entity.Review;
import com.senura.smart_grocery_finder.entity.Shop;
import com.senura.smart_grocery_finder.entity.User;
import com.senura.smart_grocery_finder.exception.BadRequestException;
import com.senura.smart_grocery_finder.exception.DuplicateResourceException;
import com.senura.smart_grocery_finder.exception.ForbiddenException;
import com.senura.smart_grocery_finder.exception.ResourceNotFoundException;
import com.senura.smart_grocery_finder.repository.ItemRepository;
import com.senura.smart_grocery_finder.repository.ReviewRepository;
import com.senura.smart_grocery_finder.repository.ShopRepository;
import com.senura.smart_grocery_finder.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final ItemRepository itemRepository;
    private final ShopRepository shopRepository;

    public List<ReviewResponse> getProductReviews(Long productId) {
        return reviewRepository.findByProductIdOrderByCreatedAtDesc(productId).stream()
                .map(ReviewService::toDto)
                .toList();
    }

    public List<ReviewResponse> getStoreReviews(Long storeId) {
        return reviewRepository.findByStoreIdOrderByCreatedAtDesc(storeId).stream()
                .map(ReviewService::toDto)
                .toList();
    }

    public List<ReviewResponse> getUserReviews(String userEmail) {
        User user = userRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return reviewRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(ReviewService::toDto)
                .toList();
    }

    public List<ReviewResponse> getAllReviews() {
        return reviewRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(ReviewService::toDto)
                .toList();
    }

    @Transactional
    public ReviewResponse createReview(String userEmail, ReviewRequest request) {
        User user = userRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        boolean hasProduct = request.getProductId() != null;
        boolean hasStore = request.getStoreId() != null;
        if (hasProduct == hasStore) {
            throw new BadRequestException("Specify either a productId or a storeId for the review");
        }

        Review review = new Review();
        review.setUser(user);
        review.setRating(request.getRating());
        review.setTitle(request.getTitle() != null ? request.getTitle().trim() : null);
        review.setComment(request.getComment().trim());

        if (hasProduct) {
            if (reviewRepository.existsByUserIdAndProductId(user.getId(), request.getProductId())) {
                throw new DuplicateResourceException("You have already reviewed this product. You can edit your existing review.");
            }
            Item product = itemRepository.findById(request.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
            review.setProduct(product);
            Review saved = reviewRepository.save(review);
            recalculateProductRating(product.getId());
            return toDto(saved);
        } else {
            if (reviewRepository.existsByUserIdAndStoreId(user.getId(), request.getStoreId())) {
                throw new DuplicateResourceException("You have already reviewed this store. You can edit your existing review.");
            }
            Shop store = shopRepository.findById(request.getStoreId())
                    .orElseThrow(() -> new ResourceNotFoundException("Store not found"));
            review.setStore(store);
            Review saved = reviewRepository.save(review);
            recalculateStoreRating(store.getId());
            return toDto(saved);
        }
    }

    @Transactional
    public ReviewResponse updateReview(Long id, String userEmail, ReviewRequest request) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found with id: " + id));
        if (!review.getUser().getEmail().equalsIgnoreCase(userEmail)) {
            throw new ForbiddenException("You can only edit your own reviews");
        }

        review.setRating(request.getRating());
        review.setTitle(request.getTitle() != null ? request.getTitle().trim() : null);
        review.setComment(request.getComment().trim());
        Review saved = reviewRepository.save(review);

        if (saved.getProduct() != null) {
            recalculateProductRating(saved.getProduct().getId());
        }
        if (saved.getStore() != null) {
            recalculateStoreRating(saved.getStore().getId());
        }
        return toDto(saved);
    }

    @Transactional
    public void deleteReview(Long id, String userEmail, boolean isAdmin) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found with id: " + id));
        if (!isAdmin && !review.getUser().getEmail().equalsIgnoreCase(userEmail)) {
            throw new ForbiddenException("You can only delete your own reviews");
        }
        Long productId = review.getProduct() != null ? review.getProduct().getId() : null;
        Long storeId = review.getStore() != null ? review.getStore().getId() : null;
        reviewRepository.delete(review);

        if (productId != null) {
            recalculateProductRating(productId);
        }
        if (storeId != null) {
            recalculateStoreRating(storeId);
        }
    }

    private void recalculateProductRating(Long productId) {
        Item product = itemRepository.findById(productId).orElse(null);
        if (product == null) return;
        List<Review> reviews = reviewRepository.findByProductIdOrderByCreatedAtDesc(productId);
        product.setReviewCount(reviews.size());
        product.setAverageRating(computeAvg(reviews));
        itemRepository.save(product);
    }

    private void recalculateStoreRating(Long storeId) {
        Shop store = shopRepository.findById(storeId).orElse(null);
        if (store == null) return;
        List<Review> reviews = reviewRepository.findByStoreIdOrderByCreatedAtDesc(storeId);
        store.setReviewCount(reviews.size());
        store.setRating(computeAvg(reviews));
        shopRepository.save(store);
    }

    private double computeAvg(List<Review> reviews) {
        if (reviews.isEmpty()) return 0.0;
        double avg = reviews.stream().mapToInt(Review::getRating).average().orElse(0.0);
        return BigDecimal.valueOf(avg).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    public static ReviewResponse toDto(Review r) {
        return ReviewResponse.builder()
                .id(r.getId())
                .userId(r.getUser().getId())
                .userName(r.getUser().getFullName())
                .productId(r.getProduct() != null ? r.getProduct().getId() : null)
                .productName(r.getProduct() != null ? r.getProduct().getName() : null)
                .storeId(r.getStore() != null ? r.getStore().getId() : null)
                .storeName(r.getStore() != null ? r.getStore().getName() : null)
                .rating(r.getRating())
                .title(r.getTitle())
                .comment(r.getComment())
                .createdAt(r.getCreatedAt())
                .updatedAt(r.getUpdatedAt())
                .build();
    }
}

package com.senura.smart_grocery_finder.service;

import com.senura.smart_grocery_finder.dto.*;
import com.senura.smart_grocery_finder.entity.Shop;
import com.senura.smart_grocery_finder.exception.ResourceNotFoundException;
import com.senura.smart_grocery_finder.repository.ReviewRepository;
import com.senura.smart_grocery_finder.repository.ShopRepository;
import com.senura.smart_grocery_finder.repository.StoreProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class StoreService {

    private final ShopRepository shopRepository;
    private final StoreProductRepository storeProductRepository;
    private final StorePriceService storePriceService;
    private final ReviewRepository reviewRepository;

    public List<StoreResponse> searchStores(String locality, String search, Boolean active) {
        String cleanLocality = (locality != null && !locality.isBlank()) ? locality.trim() : null;
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        return shopRepository.searchStores(cleanLocality, cleanSearch, active).stream()
                .map(this::toStoreResponse)
                .toList();
    }

    public List<String> getActiveLocalities() {
        return shopRepository.findDistinctActiveLocalities();
    }

    public StoreDetailResponse getStoreDetail(Long id) {
        Shop store = shopRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Store not found with id: " + id));
        List<StorePriceResponse> products = storeProductRepository.findByStoreIdOrderByProductNameAsc(id).stream()
                .map(storePriceService::toResponse)
                .toList();
        List<ReviewResponse> reviews = reviewRepository.findByStoreIdOrderByCreatedAtDesc(id).stream()
                .map(ReviewService::toDto)
                .toList();
        return StoreDetailResponse.builder()
                .store(toStoreResponse(store))
                .products(products)
                .reviews(reviews)
                .build();
    }

    @Transactional
    public StoreResponse createStore(StoreRequest request) {
        Shop shop = new Shop();
        applyRequest(shop, request);
        return toStoreResponse(shopRepository.save(shop));
    }

    @Transactional
    public StoreResponse updateStore(Long id, StoreRequest request) {
        Shop shop = shopRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Store not found with id: " + id));
        applyRequest(shop, request);
        return toStoreResponse(shopRepository.save(shop));
    }

    @Transactional
    public void deleteStore(Long id) {
        Shop shop = shopRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Store not found with id: " + id));
        shopRepository.delete(shop);
    }

    private void applyRequest(Shop shop, StoreRequest req) {
        shop.setName(req.getName().trim());
        shop.setAddress(req.getAddress() != null ? req.getAddress().trim() : null);
        shop.setLocality(req.getLocality().trim());
        shop.setCity(req.getCity() != null && !req.getCity().isBlank() ? req.getCity().trim() : null);
        shop.setState(req.getState() != null && !req.getState().isBlank() ? req.getState().trim() : null);
        shop.setPostalCode(req.getPostalCode() != null ? req.getPostalCode().trim() : null);
        shop.setLatitude(req.getLatitude());
        shop.setLongitude(req.getLongitude());
        shop.setXCoordinate(req.getXCoordinate());
        shop.setYCoordinate(req.getYCoordinate());
        shop.setContactPhone(req.getContactPhone() != null ? req.getContactPhone().trim() : null);
        shop.setContactEmail(req.getContactEmail() != null ? req.getContactEmail().trim() : null);
        shop.setImageUrl(req.getImageUrl() != null && !req.getImageUrl().isBlank()
                ? req.getImageUrl().trim()
                : "/images/store-default.svg");
        shop.setOpeningHours(req.getOpeningHours() != null ? req.getOpeningHours().trim() : "7:00 AM - 10:00 PM");
        shop.setActive(req.isActive());
    }

    public StoreResponse toStoreResponse(Shop s) {
        int productCount = storeProductRepository.findByStoreIdOrderByProductNameAsc(s.getId()).size();
        return StoreResponse.builder()
                .id(s.getId())
                .name(s.getName())
                .address(s.getAddress())
                .locality(s.getLocality())
                .city(s.getCity())
                .state(s.getState())
                .postalCode(s.getPostalCode())
                .latitude(s.getLatitude())
                .longitude(s.getLongitude())
                .xCoordinate(s.getXCoordinate())
                .yCoordinate(s.getYCoordinate())
                .contactPhone(s.getContactPhone())
                .contactEmail(s.getContactEmail())
                .imageUrl(s.getImageUrl())
                .openingHours(s.getOpeningHours())
                .rating(s.getRating())
                .reviewCount(s.getReviewCount())
                .active(s.isActive())
                .productCount(productCount)
                .build();
    }
}

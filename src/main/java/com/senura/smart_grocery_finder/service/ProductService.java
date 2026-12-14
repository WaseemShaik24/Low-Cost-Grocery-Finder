package com.senura.smart_grocery_finder.service;

import com.senura.smart_grocery_finder.dto.*;
import com.senura.smart_grocery_finder.entity.Category;
import com.senura.smart_grocery_finder.entity.Item;
import com.senura.smart_grocery_finder.entity.StoreProduct;
import com.senura.smart_grocery_finder.exception.DuplicateResourceException;
import com.senura.smart_grocery_finder.exception.ResourceNotFoundException;
import com.senura.smart_grocery_finder.repository.CategoryRepository;
import com.senura.smart_grocery_finder.repository.ItemRepository;
import com.senura.smart_grocery_finder.repository.ReviewRepository;
import com.senura.smart_grocery_finder.repository.StoreProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ItemRepository itemRepository;
    private final CategoryRepository categoryRepository;
    private final StoreProductRepository storeProductRepository;
    private final ReviewRepository reviewRepository;

    public Page<ProductResponse> searchProducts(
            String search,
            Long categoryId,
            Boolean available,
            String sortBy,
            String sortDir,
            int page,
            int size) {

        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;

        if ("price".equalsIgnoreCase(sortBy)) {
            List<ProductResponse> all = itemRepository.searchProducts(cleanSearch, categoryId, available, Pageable.unpaged())
                    .getContent().stream()
                    .map(this::toProductResponse)
                    .sorted((a, b) -> {
                        BigDecimal pa = a.getLowestPrice() != null ? a.getLowestPrice() : BigDecimal.valueOf(999999);
                        BigDecimal pb = b.getLowestPrice() != null ? b.getLowestPrice() : BigDecimal.valueOf(999999);
                        return "desc".equalsIgnoreCase(sortDir) ? pb.compareTo(pa) : pa.compareTo(pb);
                    })
                    .toList();
            int start = Math.min(page * size, all.size());
            int end = Math.min(start + size, all.size());
            return new PageImpl<>(all.subList(start, end), PageRequest.of(page, size), all.size());
        }

        String field = switch (sortBy != null ? sortBy.toLowerCase() : "name") {
            case "rating" -> "averageRating";
            case "newest", "createdat" -> "createdAt";
            default -> "name";
        };
        Sort.Direction dir = "desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(dir, field));

        return itemRepository.searchProducts(cleanSearch, categoryId, available, pageable)
                .map(this::toProductResponse);
    }

    public List<ProductResponse> getLowestPriceHighlights(int limit) {
        return itemRepository.findAll().stream()
                .filter(Item::isAvailable)
                .map(this::toProductResponse)
                .filter(p -> p.getLowestPrice() != null && p.getStoreCount() >= 2)
                .sorted(Comparator.comparingInt(ProductResponse::getMaxSavingsPercent).reversed()
                        .thenComparing(ProductResponse::getLowestPrice))
                .limit(limit)
                .toList();
    }

    public ProductDetailResponse getProductDetail(Long id) {
        Item item = itemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
        PriceComparisonResponse comparison = comparePrices(id);
        List<ReviewResponse> reviews = reviewRepository.findByProductIdOrderByCreatedAtDesc(id).stream()
                .map(ReviewService::toDto)
                .toList();
        return ProductDetailResponse.builder()
                .product(comparison.getProduct())
                .storePrices(comparison.getStorePrices())
                .reviews(reviews)
                .build();
    }

    public PriceComparisonResponse comparePrices(Long productId) {
        return comparePricesForCity(productId, null);
    }

    public PriceComparisonResponse comparePricesForCity(Long productId, String city) {
        Item item = itemRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + productId));

        String cleanCity = (city != null && !city.isBlank()) ? city.trim() : null;
        List<StoreProduct> storeProducts = (cleanCity != null)
                ? storeProductRepository.findActivePricesForProductInCity(productId, cleanCity)
                : storeProductRepository.findActivePricesForProduct(productId);
        List<StoreProduct> inStockPrices = storeProducts.stream().filter(StoreProduct::isInStock).toList();

        BigDecimal cheapestPrice = inStockPrices.stream()
                .map(StoreProduct::getPrice)
                .min(BigDecimal::compareTo)
                .orElse(null);
        BigDecimal highestPrice = inStockPrices.stream()
                .map(StoreProduct::getPrice)
                .max(BigDecimal::compareTo)
                .orElse(null);

        StoreProduct cheapestRecord = inStockPrices.stream()
                .min(Comparator.comparing(StoreProduct::getPrice))
                .orElse(null);

        BigDecimal maxSavings = (cheapestPrice != null && highestPrice != null)
                ? highestPrice.subtract(cheapestPrice)
                : BigDecimal.ZERO;
        int maxSavingsPercent = (highestPrice != null && highestPrice.compareTo(BigDecimal.ZERO) > 0 && maxSavings.compareTo(BigDecimal.ZERO) > 0)
                ? maxSavings.multiply(BigDecimal.valueOf(100)).divide(highestPrice, 0, RoundingMode.HALF_UP).intValue()
                : 0;

        List<PriceComparisonItemDto> items = storeProducts.stream().map(sp -> {
            BigDecimal diffFromCheapest = (cheapestPrice != null && sp.isInStock())
                    ? sp.getPrice().subtract(cheapestPrice)
                    : BigDecimal.ZERO;
            BigDecimal savingsVsHighest = (highestPrice != null && sp.isInStock())
                    ? highestPrice.subtract(sp.getPrice())
                    : BigDecimal.ZERO;
            int savingsPct = 0;
            if (highestPrice != null && highestPrice.compareTo(BigDecimal.ZERO) > 0 && savingsVsHighest.compareTo(BigDecimal.ZERO) > 0) {
                savingsPct = savingsVsHighest.multiply(BigDecimal.valueOf(100))
                        .divide(highestPrice, 0, RoundingMode.HALF_UP).intValue();
            } else if (sp.getMrp() != null && sp.getMrp().compareTo(sp.getPrice()) > 0) {
                savingsPct = sp.getMrp().subtract(sp.getPrice()).multiply(BigDecimal.valueOf(100))
                        .divide(sp.getMrp(), 0, RoundingMode.HALF_UP).intValue();
            }
            boolean isCheapest = cheapestRecord != null && sp.getId().equals(cheapestRecord.getId());
            return PriceComparisonItemDto.builder()
                    .storePriceId(sp.getId())
                    .storeId(sp.getStore().getId())
                    .storeName(sp.getStore().getName())
                    .locality(sp.getStore().getLocality())
                    .address(sp.getStore().getAddress())
                    .storeRating(sp.getStore().getRating())
                    .xCoordinate(sp.getStore().getXCoordinate())
                    .yCoordinate(sp.getStore().getYCoordinate())
                    .price(sp.getPrice())
                    .mrp(sp.getMrp())
                    .priceDifferenceFromCheapest(diffFromCheapest)
                    .savingsVsHighest(savingsVsHighest)
                    .savingsPercent(savingsPct)
                    .cheapest(isCheapest)
                    .inStock(sp.isInStock())
                    .stockQuantity(sp.getStockQuantity())
                    .lastUpdated(sp.getLastUpdated())
                    .build();
        }).toList();

        return PriceComparisonResponse.builder()
                .product(toProductResponse(item))
                .cheapestPrice(cheapestPrice)
                .highestPrice(highestPrice)
                .maxSavings(maxSavings)
                .maxSavingsPercent(maxSavingsPercent)
                .cheapestStoreName(cheapestRecord != null ? cheapestRecord.getStore().getName() : null)
                .cheapestStoreLocality(cheapestRecord != null ? cheapestRecord.getStore().getLocality() : null)
                .storePrices(items)
                .dataNotice("Historical demonstration dataset for local sample stores (not live retail feeds).")
                .build();
    }

    @Transactional
    public ProductResponse createProduct(ProductRequest request) {
        String name = request.getName().trim();
        String unitSize = request.getUnitSize().trim();
        if (itemRepository.existsByNameIgnoreCaseAndUnitSizeIgnoreCase(name, unitSize)) {
            throw new DuplicateResourceException("Product '" + name + " (" + unitSize + ")' already exists");
        }

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + request.getCategoryId()));

        Item item = new Item();
        applyRequest(item, request, category);
        return toProductResponse(itemRepository.save(item));
    }

    @Transactional
    public ProductResponse updateProduct(Long id, ProductRequest request) {
        Item item = itemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + request.getCategoryId()));

        applyRequest(item, request, category);
        return toProductResponse(itemRepository.save(item));
    }

    @Transactional
    public void deleteProduct(Long id) {
        Item item = itemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
        itemRepository.delete(item);
    }

    private void applyRequest(Item item, ProductRequest req, Category category) {
        item.setName(req.getName().trim());
        item.setDescription(req.getDescription() != null ? req.getDescription().trim() : null);
        item.setCategory(category);
        item.setBrand(req.getBrand() != null ? req.getBrand().trim() : null);
        item.setImageUrl(req.getImageUrl() != null && !req.getImageUrl().isBlank()
                ? req.getImageUrl().trim()
                : "/images/grocery-default.svg");
        item.setUnitSize(req.getUnitSize().trim());
        item.setAvailable(req.isAvailable());
    }

    public ProductResponse toProductResponse(Item item) {
        List<StoreProduct> prices = storeProductRepository.findActivePricesForProduct(item.getId()).stream()
                .filter(StoreProduct::isInStock)
                .toList();

        BigDecimal lowest = prices.stream().map(StoreProduct::getPrice).min(BigDecimal::compareTo).orElse(null);
        BigDecimal highest = prices.stream().map(StoreProduct::getPrice).max(BigDecimal::compareTo).orElse(null);
        StoreProduct cheapest = prices.stream().min(Comparator.comparing(StoreProduct::getPrice)).orElse(null);

        int maxSavingsPct = 0;
        if (lowest != null && highest != null && highest.compareTo(lowest) > 0) {
            maxSavingsPct = highest.subtract(lowest)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(highest, 0, RoundingMode.HALF_UP)
                    .intValue();
        }

        return ProductResponse.builder()
                .id(item.getId())
                .name(item.getName())
                .description(item.getDescription())
                .categoryId(item.getCategory() != null ? item.getCategory().getId() : null)
                .categoryName(item.getCategory() != null ? item.getCategory().getName() : null)
                .brand(item.getBrand())
                .imageUrl(item.getImageUrl())
                .unitSize(item.getUnitSize())
                .available(item.isAvailable())
                .averageRating(item.getAverageRating())
                .reviewCount(item.getReviewCount())
                .lowestPrice(lowest)
                .highestPrice(highest)
                .cheapestStoreName(cheapest != null ? cheapest.getStore().getName() : null)
                .cheapestStoreLocality(cheapest != null ? cheapest.getStore().getLocality() : null)
                .storeCount(prices.size())
                .maxSavingsPercent(maxSavingsPct)
                .build();
    }
}

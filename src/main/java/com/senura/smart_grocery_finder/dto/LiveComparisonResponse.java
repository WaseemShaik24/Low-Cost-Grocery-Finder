package com.senura.smart_grocery_finder.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LiveComparisonResponse {
    private ProductResponse product;
    private LocationInfo location;
    private String liveStatus; // OK, PARTIAL, API_KEY_MISSING, UNAVAILABLE, RATE_LIMITED
    private String liveMessage;
    private boolean cached;
    private LocalDateTime checkedAt;
    private String creditsRemaining;
    private BigDecimal cheapestLivePrice;
    private String cheapestLivePlatform;
    private List<LiveOfferDto> liveOffers;
    private List<String> unavailablePlatforms;
    private Map<String, String> platformStatuses;
    private PriceComparisonResponse demoStoreComparison;
    private List<PriceHistoryDto> priceHistory;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LocationInfo {
        private String state;
        private String city;
        private String locality;
        private String pincode;
        private double latitude;
        private double longitude;
        private String provider;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LiveOfferDto {
        private String platform;
        private String externalProductId;
        private String productName;
        private String brand;
        private String variant;
        private String packageSize;
        private BigDecimal price;
        private BigDecimal mrp;
        private int discountPercent;
        private boolean inStock;
        private String eta;
        private String productUrl;
        private boolean cheapest;
        private LocalDateTime checkedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PriceHistoryDto {
        private Long id;
        private String sourceType;
        private String platform;
        private String externalProductName;
        private String packageSize;
        private String stateName;
        private String cityName;
        private String locality;
        private String productUrl;
        private String eta;
        private BigDecimal price;
        private BigDecimal mrp;
        private boolean inStock;
        private LocalDateTime observedAt;
    }
}

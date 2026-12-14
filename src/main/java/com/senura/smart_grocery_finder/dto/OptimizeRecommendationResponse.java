package com.senura.smart_grocery_finder.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OptimizeRecommendationResponse {
    private SingleStoreOption cheapestSingleStore;
    private MultiStoreOption multiStoreSplit;
    private List<SingleStoreOption> allSingleStoreOptions;
    private TradeOffAnalysis tradeOffAnalysis;
    private int requestedItemCount;
    private int requestedTotalQuantity;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SingleStoreOption {
        private Long storeId;
        private String storeName;
        private String locality;
        private String address;
        private double xCoordinate;
        private double yCoordinate;
        private double distanceKm;
        private double storeRating;
        private int matchedItemCount;
        private int totalRequestedItems;
        private boolean coversAllItems;
        private BigDecimal totalCost;
        private List<ItemPriceAllocation> items;
        private List<String> missingItems;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MultiStoreOption {
        private BigDecimal totalProductCost;
        private BigDecimal savingsVsBestSingleStore;
        private int totalStops;
        private double totalRouteDistanceKm;
        private List<MultiStoreStop> stops;
        private List<String> unavailableItems;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MultiStoreStop {
        private int stopOrder;
        private Long storeId;
        private String storeName;
        private String locality;
        private double xCoordinate;
        private double yCoordinate;
        private double legDistanceKm;
        private double cumulativeDistanceKm;
        private BigDecimal storeSubtotal;
        private List<ItemPriceAllocation> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemPriceAllocation {
        private Long productId;
        private String productName;
        private String unitSize;
        private int quantity;
        private BigDecimal unitPrice;
        private BigDecimal subtotal;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TradeOffAnalysis {
        private String recommendedStrategy; // SINGLE_STORE or MULTI_STORE
        private String headline;
        private String explanation;
        private BigDecimal productSavings;
        private double extraDistanceKm;
        private BigDecimal estimatedExtraTravelCost;
        private BigDecimal netSavings;
    }
}

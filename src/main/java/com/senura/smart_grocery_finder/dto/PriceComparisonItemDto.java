package com.senura.smart_grocery_finder.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PriceComparisonItemDto {
    private Long storePriceId;
    private Long storeId;
    private String storeName;
    private String locality;
    private String address;
    private double storeRating;
    private double xCoordinate;
    private double yCoordinate;
    private BigDecimal price;
    private BigDecimal mrp;
    private BigDecimal priceDifferenceFromCheapest;
    private BigDecimal savingsVsHighest;
    private int savingsPercent;
    private boolean cheapest;
    private boolean inStock;
    private int stockQuantity;
    private LocalDateTime lastUpdated;
}

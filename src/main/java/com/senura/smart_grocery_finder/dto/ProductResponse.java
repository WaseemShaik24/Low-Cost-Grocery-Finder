package com.senura.smart_grocery_finder.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductResponse {
    private Long id;
    private String name;
    private String description;
    private Long categoryId;
    private String categoryName;
    private String brand;
    private String imageUrl;
    private String unitSize;
    private boolean available;
    private double averageRating;
    private int reviewCount;
    private BigDecimal lowestPrice;
    private BigDecimal highestPrice;
    private String cheapestStoreName;
    private String cheapestStoreLocality;
    private int storeCount;
    private int maxSavingsPercent;
}

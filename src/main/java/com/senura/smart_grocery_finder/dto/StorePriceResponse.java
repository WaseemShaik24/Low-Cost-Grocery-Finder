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
public class StorePriceResponse {
    private Long id;
    private Long storeId;
    private String storeName;
    private String storeLocality;
    private Long productId;
    private String productName;
    private String unitSize;
    private String brand;
    private String categoryName;
    private String imageUrl;
    private BigDecimal price;
    private BigDecimal mrp;
    private boolean inStock;
    private int stockQuantity;
    private LocalDateTime lastUpdated;
}

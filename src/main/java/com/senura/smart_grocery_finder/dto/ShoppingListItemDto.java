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
public class ShoppingListItemDto {
    private Long id;
    private Long productId;
    private String productName;
    private String brand;
    private String unitSize;
    private String imageUrl;
    private String categoryName;
    private int quantity;
    private BigDecimal lowestUnitPrice;
    private BigDecimal highestUnitPrice;
    private BigDecimal estimatedLowestTotal;
    private String cheapestStoreName;
    private String cheapestStoreLocality;
}

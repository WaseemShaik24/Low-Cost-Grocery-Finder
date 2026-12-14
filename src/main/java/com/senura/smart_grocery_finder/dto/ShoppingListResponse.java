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
public class ShoppingListResponse {
    private Long id;
    private String name;
    private int totalItems;
    private int totalQuantity;
    private BigDecimal estimatedLowestTotal;
    private BigDecimal estimatedHighestTotal;
    private BigDecimal potentialSavings;
    private List<ShoppingListItemDto> items;
}

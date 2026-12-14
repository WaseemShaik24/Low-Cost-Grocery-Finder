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
public class PriceComparisonResponse {
    private ProductResponse product;
    private BigDecimal cheapestPrice;
    private BigDecimal highestPrice;
    private BigDecimal maxSavings;
    private int maxSavingsPercent;
    private String cheapestStoreName;
    private String cheapestStoreLocality;
    private List<PriceComparisonItemDto> storePrices;
    private String dataNotice;
}

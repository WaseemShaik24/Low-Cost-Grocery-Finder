package com.senura.smart_grocery_finder.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StoreDetailResponse {
    private StoreResponse store;
    private List<StorePriceResponse> products;
    private List<ReviewResponse> reviews;
}

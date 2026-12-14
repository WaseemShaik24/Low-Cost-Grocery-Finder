package com.senura.smart_grocery_finder.dto;

import jakarta.validation.Valid;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class OptimizeRecommendationRequest {
    private double userX = 50.0;
    private double userY = 50.0;
    private String preferredLocality;
    private String localityFilter;

    @Valid
    private List<ShoppingListItemRequest> items = new ArrayList<>();
}

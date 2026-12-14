package com.senura.smart_grocery_finder.controller;

import com.senura.smart_grocery_finder.dto.OptimizeRecommendationRequest;
import com.senura.smart_grocery_finder.dto.OptimizeRecommendationResponse;
import com.senura.smart_grocery_finder.service.RecommendationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;

    @PostMapping("/optimize")
    public ResponseEntity<OptimizeRecommendationResponse> optimize(
            @Valid @RequestBody OptimizeRecommendationRequest request) {
        return ResponseEntity.ok(recommendationService.optimizeShopping(request));
    }
}

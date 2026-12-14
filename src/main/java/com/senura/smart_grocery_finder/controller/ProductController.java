package com.senura.smart_grocery_finder.controller;

import com.senura.smart_grocery_finder.dto.LiveComparisonResponse;
import com.senura.smart_grocery_finder.dto.PriceComparisonResponse;
import com.senura.smart_grocery_finder.dto.ProductDetailResponse;
import com.senura.smart_grocery_finder.dto.ProductResponse;
import com.senura.smart_grocery_finder.service.ProductService;
import com.senura.smart_grocery_finder.service.QuickCommerceService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final QuickCommerceService quickCommerceService;

    @GetMapping
    public ResponseEntity<Page<ProductResponse>> searchProducts(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Boolean available,
            @RequestParam(defaultValue = "name") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return ResponseEntity.ok(productService.searchProducts(search, categoryId, available, sortBy, sortDir, page, size));
    }

    @GetMapping("/highlights/lowest-prices")
    public ResponseEntity<List<ProductResponse>> getLowestPriceHighlights(
            @RequestParam(defaultValue = "8") int limit) {
        return ResponseEntity.ok(productService.getLowestPriceHighlights(limit));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductDetailResponse> getProductDetail(@PathVariable Long id) {
        return ResponseEntity.ok(productService.getProductDetail(id));
    }

    @GetMapping("/{id}/compare")
    public ResponseEntity<PriceComparisonResponse> comparePrices(@PathVariable Long id) {
        return ResponseEntity.ok(productService.comparePrices(id));
    }

    @GetMapping("/live-status")
    public ResponseEntity<java.util.Map<String, Boolean>> getLiveStatus() {
        return ResponseEntity.ok(java.util.Map.of("liveApiConfigured", quickCommerceService.isApiKeyConfigured()));
    }

    @GetMapping("/{id}/live-compare")
    public ResponseEntity<LiveComparisonResponse> compareLivePrices(
            @PathVariable Long id,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String locality,
            @RequestParam(required = false) String pincode) {
        String effectiveCity = (city != null && !city.isBlank()) ? city : locality;
        return ResponseEntity.ok(quickCommerceService.compareLivePrices(id, state, effectiveCity, pincode));
    }
}

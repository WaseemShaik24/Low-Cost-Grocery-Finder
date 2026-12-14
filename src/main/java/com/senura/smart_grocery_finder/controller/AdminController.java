package com.senura.smart_grocery_finder.controller;

import com.senura.smart_grocery_finder.dto.*;
import com.senura.smart_grocery_finder.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final ProductService productService;
    private final StoreService storeService;
    private final StorePriceService storePriceService;
    private final CategoryService categoryService;
    private final ReviewService reviewService;

    @GetMapping("/stats")
    public ResponseEntity<AdminStatsResponse> getStats() {
        return ResponseEntity.ok(adminService.getStats());
    }

    @GetMapping("/telemetry")
    public ResponseEntity<AdminTelemetryResponse> getTelemetry() {
        return ResponseEntity.ok(adminService.getTelemetry());
    }

    @PatchMapping("/platforms/{id}/toggle")
    public ResponseEntity<com.senura.smart_grocery_finder.entity.SupportedPlatform> togglePlatform(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.togglePlatformActive(id));
    }

    // ── Pan-India Cities ──
    @GetMapping("/cities")
    public ResponseEntity<List<com.senura.smart_grocery_finder.entity.IndianCity>> listCities() {
        return ResponseEntity.ok(adminService.listCities());
    }

    @PostMapping("/cities")
    public ResponseEntity<com.senura.smart_grocery_finder.entity.IndianCity> createCity(@RequestBody Map<String, Object> body) {
        Long stateId = Long.valueOf(body.get("stateId").toString());
        String name = body.get("name").toString();
        String pincode = body.get("defaultPincode").toString();
        double lat = Double.parseDouble(body.get("latitude").toString());
        double lon = Double.parseDouble(body.get("longitude").toString());
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createCity(stateId, name, pincode, lat, lon));
    }

    @PutMapping("/cities/{id}")
    public ResponseEntity<com.senura.smart_grocery_finder.entity.IndianCity> updateCity(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        Long stateId = Long.valueOf(body.get("stateId").toString());
        String name = body.get("name").toString();
        String pincode = body.get("defaultPincode").toString();
        double lat = Double.parseDouble(body.get("latitude").toString());
        double lon = Double.parseDouble(body.get("longitude").toString());
        return ResponseEntity.ok(adminService.updateCity(id, stateId, name, pincode, lat, lon));
    }

    @DeleteMapping("/cities/{id}")
    public ResponseEntity<Void> deleteCity(@PathVariable Long id) {
        adminService.deleteCity(id);
        return ResponseEntity.noContent().build();
    }

    // ── Products ──
    @PostMapping("/products")
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody ProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.createProduct(request));
    }

    @PutMapping("/products/{id}")
    public ResponseEntity<ProductResponse> updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(productService.updateProduct(id, request));
    }

    @DeleteMapping("/products/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }

    // ── Categories ──
    @PostMapping("/categories")
    public ResponseEntity<CategoryDto> createCategory(@Valid @RequestBody CategoryDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.createCategory(request));
    }

    @PutMapping("/categories/{id}")
    public ResponseEntity<CategoryDto> updateCategory(
            @PathVariable Long id,
            @Valid @RequestBody CategoryDto request) {
        return ResponseEntity.ok(categoryService.updateCategory(id, request));
    }

    @DeleteMapping("/categories/{id}")
    public ResponseEntity<Void> deleteCategory(@PathVariable Long id) {
        categoryService.deleteCategory(id);
        return ResponseEntity.noContent().build();
    }

    // ── Stores ──
    @PostMapping("/stores")
    public ResponseEntity<StoreResponse> createStore(@Valid @RequestBody StoreRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(storeService.createStore(request));
    }

    @PutMapping("/stores/{id}")
    public ResponseEntity<StoreResponse> updateStore(
            @PathVariable Long id,
            @Valid @RequestBody StoreRequest request) {
        return ResponseEntity.ok(storeService.updateStore(id, request));
    }

    @DeleteMapping("/stores/{id}")
    public ResponseEntity<Void> deleteStore(@PathVariable Long id) {
        storeService.deleteStore(id);
        return ResponseEntity.noContent().build();
    }

    // ── Store Prices ──
    @GetMapping("/prices")
    public ResponseEntity<List<StorePriceResponse>> getAllPrices(
            @RequestParam(required = false) Long storeId,
            @RequestParam(required = false) Long productId) {
        return ResponseEntity.ok(storePriceService.getAllPrices(storeId, productId));
    }

    @PostMapping("/prices")
    public ResponseEntity<StorePriceResponse> upsertPrice(@Valid @RequestBody StorePriceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(storePriceService.upsertPrice(request));
    }

    @PutMapping("/prices/{id}")
    public ResponseEntity<StorePriceResponse> updatePrice(
            @PathVariable Long id,
            @Valid @RequestBody StorePriceRequest request) {
        return ResponseEntity.ok(storePriceService.updatePrice(id, request));
    }

    @DeleteMapping("/prices/{id}")
    public ResponseEntity<Void> deletePrice(@PathVariable Long id) {
        storePriceService.deletePrice(id);
        return ResponseEntity.noContent().build();
    }

    // ── Users ──
    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> listUsers() {
        return ResponseEntity.ok(adminService.listUsers());
    }

    @PatchMapping("/users/{id}/toggle-active")
    public ResponseEntity<UserResponse> toggleUserActive(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.toggleUserActive(id));
    }

    @PatchMapping("/users/{id}/role")
    public ResponseEntity<UserResponse> updateUserRole(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(adminService.updateUserRole(id, body.getOrDefault("role", "ROLE_USER")));
    }

    // ── Reviews ──
    @GetMapping("/reviews")
    public ResponseEntity<List<ReviewResponse>> getAllReviews() {
        return ResponseEntity.ok(reviewService.getAllReviews());
    }

    @DeleteMapping("/reviews/{id}")
    public ResponseEntity<Void> deleteReview(@PathVariable Long id) {
        reviewService.deleteReview(id, null, true);
        return ResponseEntity.noContent().build();
    }
}

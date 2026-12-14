package com.senura.smart_grocery_finder.controller;

import com.senura.smart_grocery_finder.dto.ShoppingListItemRequest;
import com.senura.smart_grocery_finder.dto.ShoppingListResponse;
import com.senura.smart_grocery_finder.service.ShoppingListService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/shopping-lists")
@RequiredArgsConstructor
public class ShoppingListController {

    private final ShoppingListService shoppingListService;

    @GetMapping
    public ResponseEntity<ShoppingListResponse> getMyList(Authentication authentication) {
        return ResponseEntity.ok(shoppingListService.getShoppingList(authentication.getName()));
    }

    @PostMapping("/items")
    public ResponseEntity<ShoppingListResponse> addItem(
            Authentication authentication,
            @Valid @RequestBody ShoppingListItemRequest request) {
        return ResponseEntity.ok(shoppingListService.addItem(authentication.getName(), request));
    }

    @PutMapping("/items/{itemId}")
    public ResponseEntity<ShoppingListResponse> updateQuantity(
            Authentication authentication,
            @PathVariable Long itemId,
            @RequestBody Map<String, Integer> body) {
        int quantity = body.getOrDefault("quantity", 1);
        return ResponseEntity.ok(shoppingListService.updateItemQuantity(authentication.getName(), itemId, quantity));
    }

    @DeleteMapping("/items/{itemId}")
    public ResponseEntity<ShoppingListResponse> removeItem(
            Authentication authentication,
            @PathVariable Long itemId) {
        return ResponseEntity.ok(shoppingListService.removeItem(authentication.getName(), itemId));
    }

    @DeleteMapping
    public ResponseEntity<ShoppingListResponse> clearList(Authentication authentication) {
        return ResponseEntity.ok(shoppingListService.clearList(authentication.getName()));
    }
}

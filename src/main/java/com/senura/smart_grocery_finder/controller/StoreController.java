package com.senura.smart_grocery_finder.controller;

import com.senura.smart_grocery_finder.dto.StoreDetailResponse;
import com.senura.smart_grocery_finder.dto.StoreResponse;
import com.senura.smart_grocery_finder.service.StoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/stores")
@RequiredArgsConstructor
public class StoreController {

    private final StoreService storeService;

    @GetMapping
    public ResponseEntity<List<StoreResponse>> searchStores(
            @RequestParam(required = false) String locality,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean active) {
        return ResponseEntity.ok(storeService.searchStores(locality, search, active));
    }

    @GetMapping("/localities")
    public ResponseEntity<List<String>> getLocalities() {
        return ResponseEntity.ok(storeService.getActiveLocalities());
    }

    @GetMapping("/{id}")
    public ResponseEntity<StoreDetailResponse> getStoreDetail(@PathVariable Long id) {
        return ResponseEntity.ok(storeService.getStoreDetail(id));
    }
}

package com.senura.smart_grocery_finder.controller;

import com.senura.smart_grocery_finder.dto.LiveComparisonResponse.LocationInfo;
import com.senura.smart_grocery_finder.entity.IndianCity;
import com.senura.smart_grocery_finder.entity.IndianState;
import com.senura.smart_grocery_finder.service.PanIndiaLocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/locations")
@RequiredArgsConstructor
public class LocationController {

    private final PanIndiaLocationService locationService;

    @GetMapping("/states")
    public ResponseEntity<List<IndianState>> getStates() {
        return ResponseEntity.ok(locationService.getAllStates());
    }

    @GetMapping("/cities")
    public ResponseEntity<List<IndianCity>> getCities(
            @RequestParam(required = false) Long stateId,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(locationService.getCities(stateId, search));
    }

    @GetMapping("/resolve")
    public ResponseEntity<LocationInfo> resolve(
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String pincode) {
        return ResponseEntity.ok(locationService.resolveLocation(state, city, pincode));
    }
}

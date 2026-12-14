package com.senura.smart_grocery_finder.service;

import com.senura.smart_grocery_finder.dto.OptimizeRecommendationRequest;
import com.senura.smart_grocery_finder.dto.OptimizeRecommendationResponse;
import com.senura.smart_grocery_finder.dto.OptimizeRecommendationResponse.*;
import com.senura.smart_grocery_finder.dto.ShoppingListItemRequest;
import com.senura.smart_grocery_finder.entity.Item;
import com.senura.smart_grocery_finder.entity.Shop;
import com.senura.smart_grocery_finder.entity.StoreProduct;
import com.senura.smart_grocery_finder.exception.BadRequestException;
import com.senura.smart_grocery_finder.repository.ItemRepository;
import com.senura.smart_grocery_finder.repository.ShopRepository;
import com.senura.smart_grocery_finder.repository.StoreProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecommendationService {

    private static final BigDecimal TRAVEL_COST_PER_KM = new BigDecimal("10.00"); // ₹10/km estimated local transport
    private static final double KM_PER_GRID_UNIT = 0.25; // 100x100 Chennai grid ≈ 25km x 25km

    private final ShopRepository shopRepository;
    private final ItemRepository itemRepository;
    private final StoreProductRepository storeProductRepository;

    public OptimizeRecommendationResponse optimizeShopping(OptimizeRecommendationRequest request) {
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new BadRequestException("Please add at least one product to your shopping list");
        }

        // Merge duplicate productIds
        Map<Long, Integer> requestedQty = new LinkedHashMap<>();
        for (ShoppingListItemRequest itemReq : request.getItems()) {
            requestedQty.merge(itemReq.getProductId(), itemReq.getQuantity(), Integer::sum);
        }

        List<Long> productIds = new ArrayList<>(requestedQty.keySet());
        Map<Long, Item> productMap = itemRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Item::getId, p -> p));

        List<Shop> candidateStores = shopRepository.findByActiveTrueOrderByRatingDesc();
        if (request.getLocalityFilter() != null && !request.getLocalityFilter().isBlank()) {
            String filter = request.getLocalityFilter().trim();
            List<Shop> filtered = candidateStores.stream()
                    .filter(s -> filter.equalsIgnoreCase(s.getLocality()))
                    .toList();
            if (!filtered.isEmpty()) {
                candidateStores = filtered;
            }
        }

        List<StoreProduct> allPrices = storeProductRepository.findAvailablePricesForProducts(productIds);
        Map<Long, Map<Long, StoreProduct>> storeToProductPrice = new HashMap<>();
        for (StoreProduct sp : allPrices) {
            storeToProductPrice
                    .computeIfAbsent(sp.getStore().getId(), k -> new HashMap<>())
                    .put(sp.getProduct().getId(), sp);
        }

        // 1. Evaluate every store as a single-store option
        List<SingleStoreOption> singleOptions = new ArrayList<>();
        for (Shop store : candidateStores) {
            Map<Long, StoreProduct> prices = storeToProductPrice.getOrDefault(store.getId(), Map.of());
            List<ItemPriceAllocation> allocations = new ArrayList<>();
            List<String> missing = new ArrayList<>();
            BigDecimal totalCost = BigDecimal.ZERO;

            for (Map.Entry<Long, Integer> entry : requestedQty.entrySet()) {
                Long pid = entry.getKey();
                int qty = entry.getValue();
                Item product = productMap.get(pid);
                String pName = product != null ? product.getName() : "Product #" + pid;
                StoreProduct sp = prices.get(pid);
                if (sp != null) {
                    BigDecimal sub = sp.getPrice().multiply(BigDecimal.valueOf(qty));
                    totalCost = totalCost.add(sub);
                    allocations.add(ItemPriceAllocation.builder()
                            .productId(pid)
                            .productName(pName)
                            .unitSize(product != null ? product.getUnitSize() : null)
                            .quantity(qty)
                            .unitPrice(sp.getPrice())
                            .subtotal(sub)
                            .build());
                } else {
                    missing.add(pName);
                }
            }

            if (allocations.isEmpty()) continue;

            double distKm = calculateDistanceKm(request.getUserX(), request.getUserY(), store);
            singleOptions.add(SingleStoreOption.builder()
                    .storeId(store.getId())
                    .storeName(store.getName())
                    .locality(store.getLocality())
                    .address(store.getAddress())
                    .xCoordinate(store.getXCoordinate())
                    .yCoordinate(store.getYCoordinate())
                    .distanceKm(distKm)
                    .storeRating(store.getRating())
                    .matchedItemCount(allocations.size())
                    .totalRequestedItems(requestedQty.size())
                    .coversAllItems(missing.isEmpty())
                    .totalCost(totalCost)
                    .items(allocations)
                    .missingItems(missing)
                    .build());
        }

        // Sort: most matched items first, then lowest totalCost, then closest distance
        singleOptions.sort(Comparator
                .comparingInt(SingleStoreOption::getMatchedItemCount).reversed()
                .thenComparing(SingleStoreOption::getTotalCost)
                .thenComparingDouble(SingleStoreOption::getDistanceKm));

        SingleStoreOption bestSingle = singleOptions.isEmpty() ? null : singleOptions.get(0);

        // 2. Multi-store cheapest split: pick cheapest available store for each product
        Map<Long, List<ItemPriceAllocation>> storeAllocations = new LinkedHashMap<>();
        Map<Long, Shop> involvedStores = new HashMap<>();
        List<String> unavailable = new ArrayList<>();
        BigDecimal multiTotal = BigDecimal.ZERO;

        Set<Long> candidateIds = candidateStores.stream().map(Shop::getId).collect(Collectors.toSet());

        for (Map.Entry<Long, Integer> entry : requestedQty.entrySet()) {
            Long pid = entry.getKey();
            int qty = entry.getValue();
            Item product = productMap.get(pid);
            String pName = product != null ? product.getName() : "Product #" + pid;

            StoreProduct cheapest = allPrices.stream()
                    .filter(sp -> sp.getProduct().getId().equals(pid) && candidateIds.contains(sp.getStore().getId()))
                    .min(Comparator.comparing(StoreProduct::getPrice)
                            .thenComparingDouble(sp -> calculateDistanceKm(request.getUserX(), request.getUserY(), sp.getStore())))
                    .orElse(null);

            if (cheapest == null) {
                unavailable.add(pName);
                continue;
            }

            Shop s = cheapest.getStore();
            involvedStores.put(s.getId(), s);
            BigDecimal sub = cheapest.getPrice().multiply(BigDecimal.valueOf(qty));
            multiTotal = multiTotal.add(sub);

            storeAllocations.computeIfAbsent(s.getId(), k -> new ArrayList<>())
                    .add(ItemPriceAllocation.builder()
                            .productId(pid)
                            .productName(pName)
                            .unitSize(product != null ? product.getUnitSize() : null)
                            .quantity(qty)
                            .unitPrice(cheapest.getPrice())
                            .subtotal(sub)
                            .build());
        }

        // Order multi-store stops using greedy nearest-neighbour from user location
        List<MultiStoreStop> stops = new ArrayList<>();
        List<Shop> remainingStops = new ArrayList<>(involvedStores.values());
        double curX = request.getUserX();
        double curY = request.getUserY();
        double cumulativeKm = 0.0;
        int stopIdx = 1;

        while (!remainingStops.isEmpty()) {
            final double fx = curX, fy = curY;
            Shop nearest = remainingStops.stream()
                    .min(Comparator.comparingDouble(s -> calculateDistanceKm(fx, fy, s)))
                    .orElse(remainingStops.get(0));

            double legKm = calculateDistanceKm(curX, curY, nearest);
            cumulativeKm = round2(cumulativeKm + legKm);
            List<ItemPriceAllocation> itemsAtStop = storeAllocations.get(nearest.getId());
            BigDecimal stopSubtotal = itemsAtStop.stream()
                    .map(ItemPriceAllocation::getSubtotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            stops.add(MultiStoreStop.builder()
                    .stopOrder(stopIdx++)
                    .storeId(nearest.getId())
                    .storeName(nearest.getName())
                    .locality(nearest.getLocality())
                    .xCoordinate(nearest.getXCoordinate())
                    .yCoordinate(nearest.getYCoordinate())
                    .legDistanceKm(legKm)
                    .cumulativeDistanceKm(cumulativeKm)
                    .storeSubtotal(stopSubtotal)
                    .items(itemsAtStop)
                    .build());

            curX = nearest.getXCoordinate();
            curY = nearest.getYCoordinate();
            remainingStops.remove(nearest);
        }

        BigDecimal savingsVsSingle = BigDecimal.ZERO;
        if (bestSingle != null && bestSingle.isCoversAllItems()) {
            savingsVsSingle = bestSingle.getTotalCost().subtract(multiTotal).max(BigDecimal.ZERO);
        }

        MultiStoreOption multiOption = MultiStoreOption.builder()
                .totalProductCost(multiTotal)
                .savingsVsBestSingleStore(savingsVsSingle)
                .totalStops(stops.size())
                .totalRouteDistanceKm(cumulativeKm)
                .stops(stops)
                .unavailableItems(unavailable)
                .build();

        TradeOffAnalysis tradeOff = buildTradeOffAnalysis(bestSingle, multiOption);

        int totalQty = requestedQty.values().stream().mapToInt(Integer::intValue).sum();
        return OptimizeRecommendationResponse.builder()
                .cheapestSingleStore(bestSingle)
                .multiStoreSplit(multiOption)
                .allSingleStoreOptions(singleOptions)
                .tradeOffAnalysis(tradeOff)
                .requestedItemCount(requestedQty.size())
                .requestedTotalQuantity(totalQty)
                .build();
    }

    private TradeOffAnalysis buildTradeOffAnalysis(SingleStoreOption bestSingle, MultiStoreOption multi) {
        if (bestSingle == null) {
            return TradeOffAnalysis.builder()
                    .recommendedStrategy("NONE")
                    .headline("No matching stores found")
                    .explanation("None of the active stores carry the requested products.")
                    .productSavings(BigDecimal.ZERO)
                    .extraDistanceKm(0.0)
                    .estimatedExtraTravelCost(BigDecimal.ZERO)
                    .netSavings(BigDecimal.ZERO)
                    .build();
        }

        if (!bestSingle.isCoversAllItems() && multi.getTotalStops() > 1) {
            return TradeOffAnalysis.builder()
                    .recommendedStrategy("MULTI_STORE")
                    .headline("Multi-store trip required for full list")
                    .explanation("No single store has all items in stock. Visiting " + multi.getTotalStops()
                            + " stores covers your list for ₹" + multi.getTotalProductCost()
                            + " across " + multi.getTotalRouteDistanceKm() + " km.")
                    .productSavings(BigDecimal.ZERO)
                    .extraDistanceKm(round2(Math.max(0, multi.getTotalRouteDistanceKm() - bestSingle.getDistanceKm())))
                    .estimatedExtraTravelCost(BigDecimal.ZERO)
                    .netSavings(BigDecimal.ZERO)
                    .build();
        }

        if (multi.getTotalStops() <= 1) {
            return TradeOffAnalysis.builder()
                    .recommendedStrategy("SINGLE_STORE")
                    .headline("Best value at a single store: " + bestSingle.getStoreName())
                    .explanation("You get the lowest total price (₹" + bestSingle.getTotalCost()
                            + ") at " + bestSingle.getStoreName() + " (" + bestSingle.getLocality()
                            + ") with just 1 stop (" + bestSingle.getDistanceKm() + " km).")
                    .productSavings(BigDecimal.ZERO)
                    .extraDistanceKm(0.0)
                    .estimatedExtraTravelCost(BigDecimal.ZERO)
                    .netSavings(BigDecimal.ZERO)
                    .build();
        }

        double extraKm = round2(Math.max(0.0, multi.getTotalRouteDistanceKm() - bestSingle.getDistanceKm()));
        BigDecimal extraTravelCost = TRAVEL_COST_PER_KM.multiply(BigDecimal.valueOf(extraKm))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal productSavings = multi.getSavingsVsBestSingleStore();
        BigDecimal netSavings = productSavings.subtract(extraTravelCost);

        if (netSavings.compareTo(BigDecimal.valueOf(15)) > 0) {
            return TradeOffAnalysis.builder()
                    .recommendedStrategy("MULTI_STORE")
                    .headline("Multi-store split saves ₹" + productSavings + " on groceries")
                    .explanation("Splitting across " + multi.getTotalStops() + " stores saves ₹" + productSavings
                            + " on product prices. Even after ~₹" + extraTravelCost + " estimated travel for "
                            + extraKm + " extra km, you still save ~₹" + netSavings + " net.")
                    .productSavings(productSavings)
                    .extraDistanceKm(extraKm)
                    .estimatedExtraTravelCost(extraTravelCost)
                    .netSavings(netSavings)
                    .build();
        }

        return TradeOffAnalysis.builder()
                .recommendedStrategy("SINGLE_STORE")
                .headline("Single store (" + bestSingle.getStoreName() + ") is more practical")
                .explanation("Splitting across " + multi.getTotalStops() + " stores only saves ₹" + productSavings
                        + " on products, but adds " + extraKm + " km (~₹" + extraTravelCost
                        + " travel cost & extra time). Shopping at " + bestSingle.getStoreName()
                        + " is the smarter overall choice.")
                .productSavings(productSavings)
                .extraDistanceKm(extraKm)
                .estimatedExtraTravelCost(extraTravelCost)
                .netSavings(netSavings)
                .build();
    }

    private double calculateDistanceKm(double userX, double userY, Shop store) {
        if (store.getLatitude() != null && store.getLongitude() != null) {
            // Convert grid (0..100) to approximate Chennai lat/lng if user didn't pass lat/lng
            // Use Euclidean grid scaled to km for consistency with the interactive SVG map
            double dx = store.getXCoordinate() - userX;
            double dy = store.getYCoordinate() - userY;
            return round2(Math.sqrt(dx * dx + dy * dy) * KM_PER_GRID_UNIT);
        }
        double dx = store.getXCoordinate() - userX;
        double dy = store.getYCoordinate() - userY;
        return round2(Math.sqrt(dx * dx + dy * dy) * KM_PER_GRID_UNIT);
    }

    private double round2(double val) {
        return BigDecimal.valueOf(val).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}

package com.senura.smart_grocery_finder.service;

import com.senura.smart_grocery_finder.dto.ShoppingListItemDto;
import com.senura.smart_grocery_finder.dto.ShoppingListItemRequest;
import com.senura.smart_grocery_finder.dto.ShoppingListResponse;
import com.senura.smart_grocery_finder.entity.*;
import com.senura.smart_grocery_finder.exception.BadRequestException;
import com.senura.smart_grocery_finder.exception.ResourceNotFoundException;
import com.senura.smart_grocery_finder.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ShoppingListService {

    private final ShoppingListRepository shoppingListRepository;
    private final ShoppingListItemRepository shoppingListItemRepository;
    private final UserRepository userRepository;
    private final ItemRepository itemRepository;
    private final StoreProductRepository storeProductRepository;

    @Transactional
    public ShoppingListResponse getShoppingList(String userEmail) {
        ShoppingList list = getOrCreateList(userEmail);
        return toResponse(list);
    }

    @Transactional
    public ShoppingListResponse addItem(String userEmail, ShoppingListItemRequest request) {
        ShoppingList list = getOrCreateList(userEmail);
        Item product = itemRepository.findById(request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + request.getProductId()));

        ShoppingListItem item = shoppingListItemRepository
                .findByShoppingListIdAndProductId(list.getId(), product.getId())
                .orElse(null);

        if (item != null) {
            item.setQuantity(item.getQuantity() + request.getQuantity());
            shoppingListItemRepository.save(item);
        } else {
            ShoppingListItem newItem = new ShoppingListItem();
            newItem.setShoppingList(list);
            newItem.setProduct(product);
            newItem.setQuantity(request.getQuantity());
            list.getItems().add(newItem);
            shoppingListItemRepository.save(newItem);
        }

        return toResponse(shoppingListRepository.findById(list.getId()).orElse(list));
    }

    @Transactional
    public ShoppingListResponse updateItemQuantity(String userEmail, Long itemId, int quantity) {
        if (quantity < 1) {
            throw new BadRequestException("Quantity must be at least 1");
        }
        ShoppingList list = getOrCreateList(userEmail);
        ShoppingListItem item = shoppingListItemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Shopping list item not found"));
        if (!item.getShoppingList().getId().equals(list.getId())) {
            throw new ResourceNotFoundException("Shopping list item not found");
        }
        item.setQuantity(quantity);
        shoppingListItemRepository.save(item);
        return toResponse(shoppingListRepository.findById(list.getId()).orElse(list));
    }

    @Transactional
    public ShoppingListResponse removeItem(String userEmail, Long itemId) {
        ShoppingList list = getOrCreateList(userEmail);
        ShoppingListItem item = shoppingListItemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Shopping list item not found"));
        if (!item.getShoppingList().getId().equals(list.getId())) {
            throw new ResourceNotFoundException("Shopping list item not found");
        }
        list.getItems().remove(item);
        shoppingListItemRepository.delete(item);
        return toResponse(shoppingListRepository.findById(list.getId()).orElse(list));
    }

    @Transactional
    public ShoppingListResponse clearList(String userEmail) {
        ShoppingList list = getOrCreateList(userEmail);
        list.getItems().clear();
        shoppingListRepository.save(list);
        return toResponse(list);
    }

    private ShoppingList getOrCreateList(String userEmail) {
        User user = userRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return shoppingListRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    ShoppingList newList = new ShoppingList();
                    newList.setUser(user);
                    newList.setName("My Grocery List");
                    return shoppingListRepository.save(newList);
                });
    }

    private ShoppingListResponse toResponse(ShoppingList list) {
        List<ShoppingListItemDto> itemDtos = list.getItems().stream().map(sli -> {
            Item p = sli.getProduct();
            List<StoreProduct> prices = storeProductRepository.findActivePricesForProduct(p.getId()).stream()
                    .filter(StoreProduct::isInStock)
                    .toList();

            StoreProduct cheapest = prices.stream().min(Comparator.comparing(StoreProduct::getPrice)).orElse(null);
            BigDecimal lowestUnit = cheapest != null ? cheapest.getPrice() : BigDecimal.ZERO;
            BigDecimal highestUnit = prices.stream().map(StoreProduct::getPrice).max(BigDecimal::compareTo).orElse(lowestUnit);
            BigDecimal estLowest = lowestUnit.multiply(BigDecimal.valueOf(sli.getQuantity()));

            return ShoppingListItemDto.builder()
                    .id(sli.getId())
                    .productId(p.getId())
                    .productName(p.getName())
                    .brand(p.getBrand())
                    .unitSize(p.getUnitSize())
                    .imageUrl(p.getImageUrl())
                    .categoryName(p.getCategory() != null ? p.getCategory().getName() : null)
                    .quantity(sli.getQuantity())
                    .lowestUnitPrice(lowestUnit)
                    .highestUnitPrice(highestUnit)
                    .estimatedLowestTotal(estLowest)
                    .cheapestStoreName(cheapest != null ? cheapest.getStore().getName() : null)
                    .cheapestStoreLocality(cheapest != null ? cheapest.getStore().getLocality() : null)
                    .build();
        }).toList();

        BigDecimal totalLowest = itemDtos.stream()
                .map(ShoppingListItemDto::getEstimatedLowestTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalHighest = itemDtos.stream()
                .map(i -> i.getHighestUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int totalQty = itemDtos.stream().mapToInt(ShoppingListItemDto::getQuantity).sum();

        return ShoppingListResponse.builder()
                .id(list.getId())
                .name(list.getName())
                .totalItems(itemDtos.size())
                .totalQuantity(totalQty)
                .estimatedLowestTotal(totalLowest)
                .estimatedHighestTotal(totalHighest)
                .potentialSavings(totalHighest.subtract(totalLowest))
                .items(itemDtos)
                .build();
    }
}

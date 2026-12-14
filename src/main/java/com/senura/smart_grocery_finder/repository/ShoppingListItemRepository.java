package com.senura.smart_grocery_finder.repository;

import com.senura.smart_grocery_finder.entity.ShoppingListItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShoppingListItemRepository extends JpaRepository<ShoppingListItem, Long> {
    Optional<ShoppingListItem> findByShoppingListIdAndProductId(Long shoppingListId, Long productId);
}

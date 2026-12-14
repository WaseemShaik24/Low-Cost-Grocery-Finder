package com.senura.smart_grocery_finder.repository;

import com.senura.smart_grocery_finder.entity.ShoppingList;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShoppingListRepository extends JpaRepository<ShoppingList, Long> {
    Optional<ShoppingList> findByUserId(Long userId);
}

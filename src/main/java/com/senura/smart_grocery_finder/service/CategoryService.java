package com.senura.smart_grocery_finder.service;

import com.senura.smart_grocery_finder.dto.CategoryDto;
import com.senura.smart_grocery_finder.entity.Category;
import com.senura.smart_grocery_finder.exception.BadRequestException;
import com.senura.smart_grocery_finder.exception.DuplicateResourceException;
import com.senura.smart_grocery_finder.exception.ResourceNotFoundException;
import com.senura.smart_grocery_finder.repository.CategoryRepository;
import com.senura.smart_grocery_finder.repository.ItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ItemRepository itemRepository;

    public List<CategoryDto> getAllCategories() {
        return categoryRepository.findAllByOrderByDisplayOrderAscNameAsc().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public CategoryDto createCategory(CategoryDto request) {
        String name = request.getName().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("Category '" + name + "' already exists");
        }
        Category category = new Category();
        category.setName(name);
        category.setSlug(toSlug(request.getSlug() != null && !request.getSlug().isBlank() ? request.getSlug() : name));
        category.setDescription(request.getDescription());
        category.setIcon(request.getIcon() != null ? request.getIcon() : "bi-tag");
        category.setDisplayOrder(request.getDisplayOrder());
        return toDto(categoryRepository.save(category));
    }

    @Transactional
    public CategoryDto updateCategory(Long id, CategoryDto request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id));
        String name = request.getName().trim();
        categoryRepository.findByNameIgnoreCase(name).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new DuplicateResourceException("Category '" + name + "' already exists");
            }
        });
        category.setName(name);
        if (request.getSlug() != null && !request.getSlug().isBlank()) {
            category.setSlug(toSlug(request.getSlug()));
        }
        category.setDescription(request.getDescription());
        if (request.getIcon() != null) {
            category.setIcon(request.getIcon());
        }
        category.setDisplayOrder(request.getDisplayOrder());
        return toDto(categoryRepository.save(category));
    }

    @Transactional
    public void deleteCategory(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id));
        long count = itemRepository.countByCategoryId(id);
        if (count > 0) {
            throw new BadRequestException("Cannot delete category with " + count + " existing products");
        }
        categoryRepository.delete(category);
    }

    private CategoryDto toDto(Category c) {
        return CategoryDto.builder()
                .id(c.getId())
                .name(c.getName())
                .slug(c.getSlug())
                .description(c.getDescription())
                .icon(c.getIcon())
                .displayOrder(c.getDisplayOrder())
                .productCount(itemRepository.countByCategoryId(c.getId()))
                .build();
    }

    private String toSlug(String input) {
        return input.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
    }
}

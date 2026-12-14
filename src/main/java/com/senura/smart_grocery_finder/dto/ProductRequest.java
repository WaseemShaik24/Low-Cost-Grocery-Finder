package com.senura.smart_grocery_finder.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ProductRequest {
    @NotBlank(message = "Product name is required")
    private String name;

    private String description;

    @NotNull(message = "Category ID is required")
    private Long categoryId;

    private String brand;
    private String imageUrl;

    @NotBlank(message = "Unit or package size is required")
    private String unitSize;

    private boolean available = true;
}

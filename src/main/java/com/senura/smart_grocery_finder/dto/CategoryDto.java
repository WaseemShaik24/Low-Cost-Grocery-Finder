package com.senura.smart_grocery_finder.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryDto {
    private Long id;
    @NotBlank(message = "Category name is required")
    private String name;
    private String slug;
    private String description;
    private String icon;
    private int displayOrder;
    private long productCount;
}

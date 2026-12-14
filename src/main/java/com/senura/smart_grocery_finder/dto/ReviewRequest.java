package com.senura.smart_grocery_finder.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReviewRequest {
    private Long productId;
    private Long storeId;

    @Min(value = 1, message = "Rating must be between 1 and 5")
    @Max(value = 5, message = "Rating must be between 1 and 5")
    private int rating;

    @Size(max = 150, message = "Title must be at most 150 characters")
    private String title;

    @NotBlank(message = "Review comment is required")
    @Size(min = 5, max = 1000, message = "Review comment must be between 5 and 1000 characters")
    private String comment;
}

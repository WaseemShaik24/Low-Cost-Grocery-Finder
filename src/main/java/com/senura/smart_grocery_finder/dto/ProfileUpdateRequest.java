package com.senura.smart_grocery_finder.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProfileUpdateRequest {
    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
    private String fullName;

    @Size(max = 20, message = "Phone number is too long")
    private String phone;

    @Size(max = 100, message = "Locality is too long")
    private String preferredLocality;

    private String preferredState;
    private String preferredCity;
    private String preferredPincode;
}

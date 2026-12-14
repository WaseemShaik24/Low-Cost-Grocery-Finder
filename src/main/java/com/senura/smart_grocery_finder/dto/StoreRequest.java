package com.senura.smart_grocery_finder.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class StoreRequest {
    @NotBlank(message = "Store name is required")
    private String name;

    private String address;

    @NotBlank(message = "Locality is required")
    private String locality;

    private String city;
    private String state;
    private String postalCode;
    private Double latitude;
    private Double longitude;
    private double xCoordinate;
    private double yCoordinate;
    private String contactPhone;
    private String contactEmail;
    private String imageUrl;
    private String openingHours;
    private boolean active = true;
}

package com.senura.smart_grocery_finder.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StoreResponse {
    private Long id;
    private String name;
    private String address;
    private String locality;
    private String city;
    private String state;
    private String postalCode;
    private Double latitude;
    private Double longitude;
    @JsonProperty("xCoordinate")
    private double xCoordinate;
    @JsonProperty("yCoordinate")
    private double yCoordinate;
    private String contactPhone;
    private String contactEmail;
    private String imageUrl;
    private String openingHours;
    private double rating;
    private int reviewCount;
    private boolean active;
    private int productCount;
}

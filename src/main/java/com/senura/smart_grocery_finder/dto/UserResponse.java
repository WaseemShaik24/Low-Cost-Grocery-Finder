package com.senura.smart_grocery_finder.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserResponse {
    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private String preferredLocality;
    private String preferredState;
    private String preferredCity;
    private String preferredPincode;
    private Double latitude;
    private Double longitude;
    private boolean active;
    private List<String> roles;
    private LocalDateTime createdAt;
}

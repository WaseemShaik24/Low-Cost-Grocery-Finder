package com.senura.smart_grocery_finder.service;

import com.senura.smart_grocery_finder.dto.*;
import com.senura.smart_grocery_finder.entity.Role;
import com.senura.smart_grocery_finder.entity.User;
import com.senura.smart_grocery_finder.exception.DuplicateResourceException;
import com.senura.smart_grocery_finder.exception.ResourceNotFoundException;
import com.senura.smart_grocery_finder.repository.RoleRepository;
import com.senura.smart_grocery_finder.repository.UserRepository;
import com.senura.smart_grocery_finder.security.CustomUserDetails;
import com.senura.smart_grocery_finder.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final PanIndiaLocationService panIndiaLocationService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("An account with email '" + normalizedEmail + "' already exists");
        }

        Role userRole = roleRepository.findByName("ROLE_USER")
                .orElseGet(() -> roleRepository.save(new Role("ROLE_USER")));

        User user = new User();
        user.setFullName(request.getFullName().trim());
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone() != null ? request.getPhone().trim() : null);
        applyUserLocation(user, request.getPreferredState(), request.getPreferredCity(),
                request.getPreferredPincode(), request.getPreferredLocality());
        user.setActive(true);
        user.getRoles().add(userRole);

        User saved = userRepository.save(user);
        CustomUserDetails details = new CustomUserDetails(saved);
        String token = jwtService.generateToken(details);

        return AuthResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .user(toUserResponse(saved))
                .build();
    }

    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.getPassword())
        );

        CustomUserDetails userDetails = (CustomUserDetails) auth.getPrincipal();
        User user = userRepository.findByEmailIgnoreCase(userDetails.getEmail())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String token = jwtService.generateToken(userDetails);
        return AuthResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .user(toUserResponse(user))
                .build();
    }

    public UserResponse getCurrentUser(String email) {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return toUserResponse(user);
    }

    @Transactional
    public UserResponse updateProfile(String email, ProfileUpdateRequest request) {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setFullName(request.getFullName().trim());
        user.setPhone(request.getPhone() != null ? request.getPhone().trim() : null);
        applyUserLocation(user, request.getPreferredState(), request.getPreferredCity(),
                request.getPreferredPincode(), request.getPreferredLocality());
        return toUserResponse(userRepository.save(user));
    }

    private void applyUserLocation(User user, String state, String city, String pincode, String locality) {
        if ((pincode != null && !pincode.isBlank()) || (city != null && !city.isBlank())) {
            var resolved = panIndiaLocationService.resolveLocation(state, city, pincode);
            user.setPreferredState(resolved.getState());
            user.setPreferredCity(resolved.getCity());
            user.setPreferredPincode(resolved.getPincode());
            user.setPreferredLocality(resolved.getCity());
            user.setLatitude(resolved.getLatitude());
            user.setLongitude(resolved.getLongitude());
        } else if (locality != null && !locality.isBlank()) {
            user.setPreferredLocality(locality.trim());
        }
    }

    public UserResponse toUserResponse(User user) {
        List<String> roles = user.getRoles().stream()
                .map(Role::getName)
                .sorted()
                .toList();
        return UserResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .preferredLocality(user.getPreferredLocality())
                .preferredState(user.getPreferredState())
                .preferredCity(user.getPreferredCity())
                .preferredPincode(user.getPreferredPincode())
                .latitude(user.getLatitude())
                .longitude(user.getLongitude())
                .active(user.isActive())
                .roles(roles)
                .createdAt(user.getCreatedAt())
                .build();
    }
}

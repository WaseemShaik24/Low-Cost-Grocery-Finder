package com.senura.smart_grocery_finder.service;

import com.senura.smart_grocery_finder.dto.AdminStatsResponse;
import com.senura.smart_grocery_finder.dto.AdminTelemetryResponse;
import com.senura.smart_grocery_finder.dto.AdminTelemetryResponse.PincodeCoverageDto;
import com.senura.smart_grocery_finder.dto.UserResponse;
import com.senura.smart_grocery_finder.entity.*;
import com.senura.smart_grocery_finder.exception.BadRequestException;
import com.senura.smart_grocery_finder.exception.DuplicateResourceException;
import com.senura.smart_grocery_finder.exception.ResourceNotFoundException;
import com.senura.smart_grocery_finder.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final ItemRepository itemRepository;
    private final ShopRepository shopRepository;
    private final StoreProductRepository storeProductRepository;
    private final ReviewRepository reviewRepository;
    private final CategoryRepository categoryRepository;
    private final IndianStateRepository indianStateRepository;
    private final IndianCityRepository indianCityRepository;
    private final SupportedPlatformRepository supportedPlatformRepository;
    private final ApiSyncLogRepository apiSyncLogRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final LocationCacheRepository locationCacheRepository;
    private final PanIndiaLocationService panIndiaLocationService;
    private final AuthService authService;

    @Value("${quickcommerce.api.key:}")
    private String quickCommerceApiKey;

    public AdminStatsResponse getStats() {
        return AdminStatsResponse.builder()
                .totalUsers(userRepository.count())
                .totalProducts(itemRepository.count())
                .totalStores(shopRepository.count())
                .totalPriceRecords(storeProductRepository.count())
                .totalReviews(reviewRepository.count())
                .totalCategories(categoryRepository.count())
                .build();
    }

    public List<UserResponse> listUsers() {
        return userRepository.findAll().stream()
                .map(authService::toUserResponse)
                .toList();
    }

    @Transactional
    public UserResponse toggleUserActive(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        user.setActive(!user.isActive());
        return authService.toUserResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateUserRole(Long userId, String roleName) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        String normalized = roleName.startsWith("ROLE_") ? roleName.toUpperCase() : "ROLE_" + roleName.toUpperCase();
        Role role = roleRepository.findByName(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + normalized));
        user.getRoles().clear();
        user.getRoles().add(role);
        return authService.toUserResponse(userRepository.save(user));
    }

    public AdminTelemetryResponse getTelemetry() {
        List<SupportedPlatform> platforms = supportedPlatformRepository.findAllByOrderByIdAsc();
        List<ApiSyncLog> recentLogs = apiSyncLogRepository.findTop20ByOrderByCheckedAtDesc();
        long totalCalls = platforms.stream().mapToLong(SupportedPlatform::getTotalRequests).sum();
        long failedCalls = platforms.stream().mapToLong(SupportedPlatform::getFailedRequests).sum();
        LocalDateTime lastSync = apiSyncLogRepository.findTopByStatusOrderByCheckedAtDesc("OK")
                .map(ApiSyncLog::getCheckedAt)
                .orElse(null);
        String credits = recentLogs.stream()
                .map(ApiSyncLog::getCreditsRemaining)
                .filter(c -> c != null && !c.isBlank())
                .findFirst()
                .orElse(null);

        List<LocationCache> cachedLocations = locationCacheRepository.findAll();
        Map<String, List<ApiSyncLog>> byPin = recentLogs.stream()
                .filter(l -> l.getPincode() != null && !l.getPincode().isBlank())
                .collect(Collectors.groupingBy(ApiSyncLog::getPincode));
        List<PincodeCoverageDto> coverage = byPin.entrySet().stream()
                .map(e -> PincodeCoverageDto.builder()
                        .pincode(e.getKey())
                        .totalChecks(e.getValue().size())
                        .successfulPlatforms(e.getValue().stream().filter(l -> "OK".equals(l.getStatus())).count())
                        .lastCheckedAt(e.getValue().stream().map(ApiSyncLog::getCheckedAt).max(LocalDateTime::compareTo).orElse(null))
                        .build())
                .sorted(Comparator.comparing(PincodeCoverageDto::getLastCheckedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        return AdminTelemetryResponse.builder()
                .supportedStatesCount(indianStateRepository.count())
                .supportedCitiesCount(indianCityRepository.count())
                .cachedLocationCount(cachedLocations.size())
                .livePriceHistoryCount(priceHistoryRepository.count())
                .demoStorePriceCount(storeProductRepository.count())
                .totalApiCalls(totalCalls)
                .failedApiCalls(failedCalls)
                .lastSuccessfulSync(lastSync)
                .lastCreditsRemaining(credits)
                .apiKeyConfigured(quickCommerceApiKey != null && !quickCommerceApiKey.isBlank()
                        && !"YOUR_ACTUAL_API_KEY".equalsIgnoreCase(quickCommerceApiKey.trim()))
                .platforms(platforms)
                .recentLogs(recentLogs)
                .cachedLocations(cachedLocations)
                .pincodeCoverage(coverage)
                .build();
    }

    public List<IndianCity> listCities() {
        return indianCityRepository.findAllByOrderByNameAsc();
    }

    @Transactional
    public IndianCity createCity(Long stateId, String name, String defaultPincode, double latitude, double longitude) {
        if (!panIndiaLocationService.isValidIndianPincode(defaultPincode)) {
            throw new BadRequestException("Invalid 6-digit Indian PIN code: " + defaultPincode);
        }
        IndianState state = indianStateRepository.findById(stateId)
                .orElseThrow(() -> new ResourceNotFoundException("State not found with id: " + stateId));
        String cleanName = name.trim();
        if (indianCityRepository.findByNameIgnoreCase(cleanName).isPresent()) {
            throw new DuplicateResourceException("City '" + cleanName + "' already exists");
        }
        return indianCityRepository.save(new IndianCity(state, cleanName, defaultPincode.trim(), latitude, longitude));
    }

    @Transactional
    public IndianCity updateCity(Long id, Long stateId, String name, String defaultPincode, double latitude, double longitude) {
        if (!panIndiaLocationService.isValidIndianPincode(defaultPincode)) {
            throw new BadRequestException("Invalid 6-digit Indian PIN code: " + defaultPincode);
        }
        IndianCity city = indianCityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("City not found with id: " + id));
        IndianState state = indianStateRepository.findById(stateId)
                .orElseThrow(() -> new ResourceNotFoundException("State not found with id: " + stateId));
        city.setState(state);
        city.setName(name.trim());
        city.setDefaultPincode(defaultPincode.trim());
        city.setLatitude(latitude);
        city.setLongitude(longitude);
        return indianCityRepository.save(city);
    }

    @Transactional
    public void deleteCity(Long id) {
        IndianCity city = indianCityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("City not found with id: " + id));
        indianCityRepository.delete(city);
    }

    @Transactional
    public SupportedPlatform togglePlatformActive(Long id) {
        SupportedPlatform platform = supportedPlatformRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Platform not found with id: " + id));
        platform.setActive(!platform.isActive());
        return supportedPlatformRepository.save(platform);
    }
}

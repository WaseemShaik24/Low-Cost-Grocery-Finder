package com.senura.smart_grocery_finder.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.senura.smart_grocery_finder.dto.LiveComparisonResponse.LocationInfo;
import com.senura.smart_grocery_finder.entity.IndianCity;
import com.senura.smart_grocery_finder.entity.IndianState;
import com.senura.smart_grocery_finder.entity.LocationCache;
import com.senura.smart_grocery_finder.exception.BadRequestException;
import com.senura.smart_grocery_finder.repository.IndianCityRepository;
import com.senura.smart_grocery_finder.repository.IndianStateRepository;
import com.senura.smart_grocery_finder.repository.LocationCacheRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
@Slf4j
public class PanIndiaLocationService {

    private static final Pattern INDIAN_PIN_PATTERN = Pattern.compile("^[1-9][0-9]{5}$");

    private final IndianStateRepository stateRepository;
    private final IndianCityRepository cityRepository;
    private final LocationCacheRepository locationCacheRepository;
    private final RestClient geoClient;

    public PanIndiaLocationService(
            IndianStateRepository stateRepository,
            IndianCityRepository cityRepository,
            LocationCacheRepository locationCacheRepository,
            RestClient.Builder restClientBuilder) {
        this.stateRepository = stateRepository;
        this.cityRepository = cityRepository;
        this.locationCacheRepository = locationCacheRepository;
        this.geoClient = restClientBuilder
                .defaultHeader("User-Agent", "LowCostGroceryFinder/1.0")
                .build();
    }

    public List<IndianState> getAllStates() {
        return stateRepository.findAllByOrderByNameAsc();
    }

    public List<IndianCity> getCities(Long stateId, String search) {
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        return cityRepository.searchCities(stateId, cleanSearch);
    }

    public boolean isValidIndianPincode(String pincode) {
        return pincode != null && INDIAN_PIN_PATTERN.matcher(pincode.trim()).matches();
    }

    public LocationInfo resolveLocation(String state, String city, String pincode) {
        if (pincode != null && !pincode.isBlank()) {
            String cleanPin = pincode.trim();
            if (!isValidIndianPincode(cleanPin)) {
                throw new BadRequestException("Invalid Indian PIN code '" + cleanPin + "'. Must be a 6-digit number starting with 1-9.");
            }
            return resolveByPincode(cleanPin, state, city);
        }

        if (city != null && !city.isBlank()) {
            String cleanCity = city.trim();
            Optional<IndianCity> foundCity = cityRepository.findByNameIgnoreCase(cleanCity);
            if (foundCity.isPresent()) {
                IndianCity c = foundCity.get();
                return LocationInfo.builder()
                        .state(c.getState().getName())
                        .city(c.getName())
                        .locality(c.getName())
                        .pincode(c.getDefaultPincode())
                        .latitude(c.getLatitude())
                        .longitude(c.getLongitude())
                        .provider("INTERNAL_DIRECTORY")
                        .build();
            }
            return resolveUnlistedCity(state, cleanCity);
        }

        throw new BadRequestException("Please select an Indian state and city, or enter a valid 6-digit PIN code.");
    }

    private LocationInfo resolveByPincode(String pincode, String fallbackState, String fallbackCity) {
        Optional<LocationCache> cached = locationCacheRepository.findByPincode(pincode);
        if (cached.isPresent()) {
            LocationCache lc = cached.get();
            return LocationInfo.builder()
                    .state(lc.getStateName())
                    .city(lc.getCityName())
                    .locality(lc.getCityName())
                    .pincode(lc.getPincode())
                    .latitude(lc.getLatitude())
                    .longitude(lc.getLongitude())
                    .provider(lc.getProvider() + " (cached)")
                    .build();
        }

        Optional<IndianCity> cityMatch = cityRepository.findByDefaultPincode(pincode);
        if (cityMatch.isPresent()) {
            IndianCity c = cityMatch.get();
            saveCache(pincode, c.getState().getName(), c.getName(), c.getLatitude(), c.getLongitude(), "INTERNAL_DIRECTORY");
            return LocationInfo.builder()
                    .state(c.getState().getName())
                    .city(c.getName())
                    .locality(c.getName())
                    .pincode(pincode)
                    .latitude(c.getLatitude())
                    .longitude(c.getLongitude())
                    .provider("INTERNAL_DIRECTORY")
                    .build();
        }

        try {
            JsonNode results = geoClient.get()
                    .uri("https://nominatim.openstreetmap.org/search?postalcode={pin}&country=India&format=json&addressdetails=1&limit=1", pincode)
                    .retrieve()
                    .body(JsonNode.class);

            if (results != null && results.isArray() && !results.isEmpty()) {
                JsonNode first = results.get(0);
                double lat = Double.parseDouble(first.path("lat").asText());
                double lon = Double.parseDouble(first.path("lon").asText());
                JsonNode addr = first.path("address");
                String resolvedState = addr.path("state").asText(fallbackState != null ? fallbackState : "India");
                String resolvedCity = addr.path("city").asText(
                        addr.path("town").asText(
                                addr.path("state_district").asText(fallbackCity != null ? fallbackCity : "PIN " + pincode)));

                saveCache(pincode, resolvedState, resolvedCity, lat, lon, "NOMINATIM");
                return LocationInfo.builder()
                        .state(resolvedState)
                        .city(resolvedCity)
                        .locality(resolvedCity)
                        .pincode(pincode)
                        .latitude(lat)
                        .longitude(lon)
                        .provider("NOMINATIM")
                        .build();
            }
        } catch (Exception ex) {
            log.warn("Nominatim geocoding failed for PIN {}: {}", pincode, ex.getMessage());
        }

        throw new BadRequestException("Could not resolve coordinates for PIN code '" + pincode + "'. Please verify the PIN code or select a city.");
    }

    private LocationInfo resolveUnlistedCity(String state, String city) {
        try {
            String q = (state != null && !state.isBlank()) ? city + ", " + state.trim() + ", India" : city + ", India";
            JsonNode results = geoClient.get()
                    .uri("https://nominatim.openstreetmap.org/search?q={q}&format=json&addressdetails=1&limit=1", q)
                    .retrieve()
                    .body(JsonNode.class);

            if (results != null && results.isArray() && !results.isEmpty()) {
                JsonNode first = results.get(0);
                double lat = Double.parseDouble(first.path("lat").asText());
                double lon = Double.parseDouble(first.path("lon").asText());
                JsonNode addr = first.path("address");
                String resolvedState = addr.path("state").asText(state != null ? state : "India");
                String resolvedCity = addr.path("city").asText(addr.path("town").asText(city));
                String resolvedPin = addr.path("postcode").asText("").replaceAll("\\s+", "");
                if (!isValidIndianPincode(resolvedPin)) {
                    resolvedPin = null;
                }
                if (resolvedPin != null) {
                    saveCache(resolvedPin, resolvedState, resolvedCity, lat, lon, "NOMINATIM");
                }
                return LocationInfo.builder()
                        .state(resolvedState)
                        .city(resolvedCity)
                        .locality(resolvedCity)
                        .pincode(resolvedPin)
                        .latitude(lat)
                        .longitude(lon)
                        .provider("NOMINATIM")
                        .build();
            }
        } catch (Exception ex) {
            log.warn("Nominatim geocoding failed for unlisted city {}: {}", city, ex.getMessage());
        }

        throw new BadRequestException("Could not resolve location for city '" + city + "'. Please provide a 6-digit Indian PIN code.");
    }

    private void saveCache(String pincode, String state, String city, double lat, double lon, String provider) {
        LocationCache lc = locationCacheRepository.findByPincode(pincode).orElseGet(LocationCache::new);
        lc.setPincode(pincode);
        lc.setStateName(state);
        lc.setCityName(city);
        lc.setLatitude(lat);
        lc.setLongitude(lon);
        lc.setProvider(provider);
        lc.setResolvedAt(LocalDateTime.now());
        locationCacheRepository.save(lc);
    }
}

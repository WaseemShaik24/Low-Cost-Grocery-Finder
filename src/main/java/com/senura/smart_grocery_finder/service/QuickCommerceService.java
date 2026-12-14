package com.senura.smart_grocery_finder.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.senura.smart_grocery_finder.dto.LiveComparisonResponse;
import com.senura.smart_grocery_finder.dto.LiveComparisonResponse.LiveOfferDto;
import com.senura.smart_grocery_finder.dto.LiveComparisonResponse.LocationInfo;
import com.senura.smart_grocery_finder.dto.LiveComparisonResponse.PriceHistoryDto;
import com.senura.smart_grocery_finder.dto.PriceComparisonResponse;
import com.senura.smart_grocery_finder.entity.ApiSyncLog;
import com.senura.smart_grocery_finder.entity.Item;
import com.senura.smart_grocery_finder.entity.PriceHistory;
import com.senura.smart_grocery_finder.entity.SupportedPlatform;
import com.senura.smart_grocery_finder.exception.ResourceNotFoundException;
import com.senura.smart_grocery_finder.repository.ApiSyncLogRepository;
import com.senura.smart_grocery_finder.repository.ItemRepository;
import com.senura.smart_grocery_finder.repository.PriceHistoryRepository;
import com.senura.smart_grocery_finder.repository.SupportedPlatformRepository;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

@Service
@Slf4j
public class QuickCommerceService {

    private static final int MAX_429_RETRIES = 2;
    private static final long BASE_BACKOFF_MS = 800L;
    private static final long MAX_BACKOFF_MS = 5000L;

    private final RestClient restClient;
    private final ItemRepository itemRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final SupportedPlatformRepository platformRepository;
    private final ApiSyncLogRepository syncLogRepository;
    private final ProductService productService;
    private final PanIndiaLocationService locationService;
    private final ProductMatcher productMatcher;

    private final String apiKey;
    private final int cacheTtlMinutes;
    private final int rateLimitPerMinute;

    private final Map<String, CachedResult> cache = new ConcurrentHashMap<>();
    private final Deque<Instant> requestTimestamps = new ConcurrentLinkedDeque<>();

    public QuickCommerceService(
            RestClient.Builder restClientBuilder,
            ItemRepository itemRepository,
            PriceHistoryRepository priceHistoryRepository,
            SupportedPlatformRepository platformRepository,
            ApiSyncLogRepository syncLogRepository,
            ProductService productService,
            PanIndiaLocationService locationService,
            ProductMatcher productMatcher,
            @Value("${app.quickcommerce.base-url:https://api.quickcommerceapi.com}") String baseUrl,
            @Value("${quickcommerce.api.key:}") String apiKey,
            @Value("${app.quickcommerce.cache-ttl-minutes:15}") int cacheTtlMinutes,
            @Value("${app.quickcommerce.rate-limit-per-minute:60}") int rateLimitPerMinute) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
        this.itemRepository = itemRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.platformRepository = platformRepository;
        this.syncLogRepository = syncLogRepository;
        this.productService = productService;
        this.locationService = locationService;
        this.productMatcher = productMatcher;
        this.apiKey = normalizeApiKey(apiKey);
        this.cacheTtlMinutes = cacheTtlMinutes;
        this.rateLimitPerMinute = rateLimitPerMinute;
    }

    @PostConstruct
    public void validateApiKeyOnStartup() {
        if (apiKey.isEmpty()) {
            log.warn("QuickCommerceAPI key is not configured (set QUICKCOMMERCE_API_KEY or quickcommerce.api.key in application-local.properties). Live price lookups will return API_KEY_MISSING.");
        } else {
            log.info("QuickCommerceAPI key loaded successfully (value masked).");
        }
    }

    private static String normalizeApiKey(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        return "YOUR_ACTUAL_API_KEY".equalsIgnoreCase(trimmed) ? "" : trimmed;
    }

    public boolean isApiKeyConfigured() {
        return !apiKey.isEmpty();
    }

    @Transactional
    public LiveComparisonResponse compareLivePrices(Long productId, String state, String city, String pincode) {
        Item item = itemRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + productId));

        LocationInfo location = locationService.resolveLocation(state, city, pincode);
        PriceComparisonResponse demoComparison = productService.comparePricesForCity(productId, location.getCity());
        List<PriceHistoryDto> history = getRecentHistory(productId);

        List<SupportedPlatform> activePlatforms = platformRepository.findByActiveTrueOrderByIdAsc();
        if (activePlatforms.isEmpty()) {
            activePlatforms = List.of(
                    new SupportedPlatform("BlinkIt", "Blinkit", false),
                    new SupportedPlatform("Zepto", "Zepto", false),
                    new SupportedPlatform("Swiggy", "Swiggy Instamart", false),
                    new SupportedPlatform("BigBasket", "BigBasket", false),
                    new SupportedPlatform("DMart", "DMart Ready", true),
                    new SupportedPlatform("JioMart", "JioMart", true),
                    new SupportedPlatform("Minutes", "Flipkart Minutes", true)
            );
        }

        if (apiKey.isEmpty()) {
            Map<String, String> statuses = new LinkedHashMap<>();
            List<String> unavailable = new ArrayList<>();
            for (SupportedPlatform p : activePlatforms) {
                statuses.put(p.getDisplayName(), "API_KEY_MISSING");
                unavailable.add(p.getDisplayName() + " (API key not configured)");
            }
            return LiveComparisonResponse.builder()
                    .product(demoComparison.getProduct())
                    .location(location)
                    .liveStatus("API_KEY_MISSING")
                    .liveMessage("QuickCommerceAPI key is not configured on the backend. Live prices are unavailable.")
                    .cached(false)
                    .checkedAt(LocalDateTime.now())
                    .liveOffers(List.of())
                    .unavailablePlatforms(unavailable)
                    .platformStatuses(statuses)
                    .demoStoreComparison(demoComparison)
                    .priceHistory(history)
                    .build();
        }

        String cacheKey = productId + ":" + (location.getPincode() != null ? location.getPincode() : location.getCity());
        CachedResult cached = cache.get(cacheKey);
        if (cached != null && !cached.isExpired(cacheTtlMinutes)) {
            return LiveComparisonResponse.builder()
                    .product(demoComparison.getProduct())
                    .location(location)
                    .liveStatus(cached.status)
                    .liveMessage(cached.message)
                    .cached(true)
                    .checkedAt(cached.checkedAt)
                    .creditsRemaining(cached.creditsRemaining)
                    .cheapestLivePrice(cached.cheapestPrice)
                    .cheapestLivePlatform(cached.cheapestPlatform)
                    .liveOffers(cached.offers)
                    .unavailablePlatforms(cached.unavailablePlatforms)
                    .platformStatuses(cached.platformStatuses)
                    .demoStoreComparison(demoComparison)
                    .priceHistory(history)
                    .build();
        }

        if (!tryAcquireRateLimit(activePlatforms.size())) {
            Map<String, String> statuses = new LinkedHashMap<>();
            List<String> unavailable = new ArrayList<>();
            for (SupportedPlatform p : activePlatforms) {
                statuses.put(p.getDisplayName(), "RATE_LIMITED");
                unavailable.add(p.getDisplayName() + " (Local rate limit)");
            }
            return LiveComparisonResponse.builder()
                    .product(demoComparison.getProduct())
                    .location(location)
                    .liveStatus("RATE_LIMITED")
                    .liveMessage("Application request throttle reached (" + rateLimitPerMinute + " req/min). Please wait a moment and try again.")
                    .cached(false)
                    .checkedAt(LocalDateTime.now())
                    .liveOffers(List.of())
                    .unavailablePlatforms(unavailable)
                    .platformStatuses(statuses)
                    .demoStoreComparison(demoComparison)
                    .priceHistory(history)
                    .build();
        }

        LocalDateTime now = LocalDateTime.now();
        Map<String, String> platformStatuses = new LinkedHashMap<>();
        List<LiveOfferDto> matchedOffers = new ArrayList<>();
        List<String> unavailablePlatforms = new ArrayList<>();
        String creditsRemaining = null;
        String query = buildSearchQuery(item);
        boolean creditsExhausted = false;

        for (SupportedPlatform platform : activePlatforms) {
            String code = platform.getCode();
            String label = platform.getDisplayName();

            if (creditsExhausted) {
                platformStatuses.put(label, "CREDITS_EXHAUSTED");
                unavailablePlatforms.add(label + " (API credits exhausted)");
                continue;
            }

            PlatformCallResult callResult = executeWithRetry(platform, query, location);
            if (callResult.creditsRemaining != null) {
                creditsRemaining = callResult.creditsRemaining;
            }

            if ("CREDITS_EXHAUSTED".equals(callResult.errorStatus)) {
                creditsExhausted = true;
                platformStatuses.put(label, "CREDITS_EXHAUSTED");
                unavailablePlatforms.add(label + " (API credits exhausted)");
                recordPlatformTelemetry(platform, query, location.getPincode(), "CREDITS_EXHAUSTED", callResult.httpStatus, 0, creditsRemaining, callResult.errorMessage, now);
                continue;
            }

            if (callResult.errorStatus != null) {
                platformStatuses.put(label, callResult.errorStatus);
                unavailablePlatforms.add(label + " (" + callResult.errorStatus + ")");
                recordPlatformTelemetry(platform, query, location.getPincode(), callResult.errorStatus, callResult.httpStatus, 0, creditsRemaining, callResult.errorMessage, now);
                continue;
            }

            JsonNode body = callResult.body;
            if (isNotServiceableResponse(body)) {
                platformStatuses.put(label, "NOT_SERVICEABLE");
                unavailablePlatforms.add(label + " (Does not serve " + (location.getPincode() != null ? location.getPincode() : location.getCity()) + ")");
                recordPlatformTelemetry(platform, query, location.getPincode(), "NOT_SERVICEABLE", 200, 0, creditsRemaining, null, now);
                continue;
            }

            Optional<LiveOfferDto> bestMatch = extractBestMatch(item, label, body, now);
            if (bestMatch.isPresent()) {
                LiveOfferDto offer = bestMatch.get();
                matchedOffers.add(offer);
                String st = offer.isInStock() ? "OK" : "OUT_OF_STOCK";
                platformStatuses.put(label, st);
                savePriceHistory(item, location, offer);
                recordPlatformTelemetry(platform, query, location.getPincode(), st, 200, 1, creditsRemaining, null, now);
            } else {
                JsonNode arr = findProductsArray(body);
                String status = (arr == null || arr.isEmpty()) ? "NOT_SERVICEABLE" : "NO_EXACT_MATCH";
                String reason = "NOT_SERVICEABLE".equals(status)
                        ? "Does not serve " + (location.getPincode() != null ? location.getPincode() : location.getCity())
                        : "No exact match for " + item.getUnitSize();
                platformStatuses.put(label, status);
                unavailablePlatforms.add(label + " (" + reason + ")");
                recordPlatformTelemetry(platform, query, location.getPincode(), status, 200, 0, creditsRemaining, null, now);
            }
        }

        matchedOffers.sort(Comparator.comparing(LiveOfferDto::isInStock).reversed()
                .thenComparing(LiveOfferDto::getPrice));
        LiveOfferDto cheapest = matchedOffers.stream()
                .filter(LiveOfferDto::isInStock)
                .findFirst()
                .orElse(null);
        if (cheapest != null) {
            cheapest.setCheapest(true);
        }

        String liveStatus = computeOverallStatus(matchedOffers, platformStatuses);
        String liveMessage = buildStatusMessage(liveStatus, matchedOffers.size(), location);

        if (!"RATE_LIMITED".equals(liveStatus) && !"CREDITS_EXHAUSTED".equals(liveStatus)) {
            cache.put(cacheKey, new CachedResult(
                    liveStatus, liveMessage, now, creditsRemaining,
                    cheapest != null ? cheapest.getPrice() : null,
                    cheapest != null ? cheapest.getPlatform() : null,
                    List.copyOf(matchedOffers),
                    List.copyOf(unavailablePlatforms),
                    Map.copyOf(platformStatuses)
            ));
        }

        return LiveComparisonResponse.builder()
                .product(demoComparison.getProduct())
                .location(location)
                .liveStatus(liveStatus)
                .liveMessage(liveMessage)
                .cached(false)
                .checkedAt(now)
                .creditsRemaining(creditsRemaining)
                .cheapestLivePrice(cheapest != null ? cheapest.getPrice() : null)
                .cheapestLivePlatform(cheapest != null ? cheapest.getPlatform() : null)
                .liveOffers(matchedOffers)
                .unavailablePlatforms(unavailablePlatforms)
                .platformStatuses(platformStatuses)
                .demoStoreComparison(demoComparison)
                .priceHistory(getRecentHistory(productId))
                .build();
    }

    private PlatformCallResult executeWithRetry(SupportedPlatform platform, String query, LocationInfo location) {
        String code = platform.getCode();
        for (int attempt = 0; attempt <= MAX_429_RETRIES; attempt++) {
            try {
                ResponseEntity<JsonNode> entity = restClient.get()
                        .uri(uriBuilder -> {
                            var b = uriBuilder
                                    .path("/v1/search")
                                    .queryParam("q", query)
                                    .queryParam("platform", code)
                                    .queryParam("lat", location.getLatitude())
                                    .queryParam("lon", location.getLongitude());
                            if (location.getPincode() != null && !location.getPincode().isBlank()) {
                                b.queryParam("pincode", location.getPincode());
                            }
                            return b.build();
                        })
                        .header("X-API-Key", apiKey)
                        .retrieve()
                        .toEntity(JsonNode.class);

                JsonNode body = entity.getBody();
                String credits = extractCredits(entity, body);
                if ("0".equals(credits) && (findProductsArray(body) == null || findProductsArray(body).isEmpty())) {
                    return new PlatformCallResult(body, credits, "CREDITS_EXHAUSTED", 200, "Provider credits exhausted");
                }
                return new PlatformCallResult(body, credits, null, 200, null);
            } catch (RestClientResponseException ex) {
                int status = ex.getStatusCode().value();
                String respBody = ex.getResponseBodyAsString();
                if (isCreditExhaustion(status, respBody)) {
                    log.warn("QuickCommerceAPI credits exhausted for platform {} (HTTP {})", code, status);
                    return new PlatformCallResult(null, "0", "CREDITS_EXHAUSTED", status, "Provider API credits exhausted");
                }
                if (status == 429 && attempt < MAX_429_RETRIES) {
                    long delayMs = computeBackoffMs(ex.getResponseHeaders() != null ? ex.getResponseHeaders().getFirst("Retry-After") : null, attempt);
                    log.warn("QuickCommerceAPI HTTP 429 for platform {} (attempt {}/{}), backing off {} ms", code, attempt + 1, MAX_429_RETRIES + 1, delayMs);
                    sleepBackoff(delayMs);
                    continue;
                }
                String errStatus = (status == 429) ? "RATE_LIMITED"
                        : (status == 401 || status == 403) ? "AUTH_FAILED"
                        : "UNAVAILABLE";
                log.warn("QuickCommerceAPI HTTP {} for platform {}", status, code);
                return new PlatformCallResult(null, null, errStatus, status, "HTTP " + status);
            } catch (Exception ex) {
                log.warn("QuickCommerceAPI request failed for platform {}: {}", code, ex.getMessage());
                return new PlatformCallResult(null, null, "UNAVAILABLE", null, ex.getMessage());
            }
        }
        return new PlatformCallResult(null, null, "RATE_LIMITED", 429, "HTTP 429");
    }

    protected void sleepBackoff(long millis) {
        if (millis <= 0) return;
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    private long computeBackoffMs(String retryAfterHeader, int attempt) {
        if (retryAfterHeader != null && !retryAfterHeader.isBlank()) {
            try {
                long seconds = Long.parseLong(retryAfterHeader.trim());
                return Math.min(Math.max(seconds * 1000L, 200L), MAX_BACKOFF_MS);
            } catch (NumberFormatException ignored) {
                // Fall back to exponential backoff
            }
        }
        long exp = BASE_BACKOFF_MS * (1L << attempt);
        return Math.min(exp, MAX_BACKOFF_MS);
    }

    private boolean isCreditExhaustion(int status, String body) {
        if (status == 402) return true;
        if (body == null) return false;
        String lower = body.toLowerCase(Locale.ROOT);
        return lower.contains("credit") || lower.contains("quota") || lower.contains("insufficient") || lower.contains("exhausted");
    }

    private boolean isNotServiceableResponse(JsonNode body) {
        if (body == null) return false;
        String msg = (firstText(body, "message", "error", "detail") + " " +
                firstText(body.path("data"), "message", "status")).toLowerCase(Locale.ROOT);
        return msg.contains("not serviceable") || msg.contains("unsupported") || msg.contains("outside delivery");
    }

    private String extractCredits(ResponseEntity<JsonNode> entity, JsonNode body) {
        String hdr = entity.getHeaders().getFirst("X-Credits-Remaining");
        if (hdr != null && !hdr.isBlank()) return hdr.trim();
        if (body != null && !body.path("credits_remaining").isMissingNode() && !body.path("credits_remaining").isNull()) {
            return body.path("credits_remaining").asText();
        }
        return null;
    }

    private void recordPlatformTelemetry(
            SupportedPlatform platform,
            String query,
            String pincode,
            String status,
            Integer httpStatus,
            int resultCount,
            String creditsRemaining,
            String errorMessage,
            LocalDateTime now) {

        if (platform.getId() != null) {
            platform.setTotalRequests(platform.getTotalRequests() + 1);
            if ("OK".equals(status) || "OUT_OF_STOCK".equals(status)) {
                platform.setLastSuccessAt(now);
                platform.setLastError(null);
            } else if (!"NO_EXACT_MATCH".equals(status) && !"NOT_SERVICEABLE".equals(status)) {
                platform.setFailedRequests(platform.getFailedRequests() + 1);
                platform.setLastError(errorMessage != null ? truncate(errorMessage, 250) : status);
            }
            platformRepository.save(platform);
        }

        ApiSyncLog logEntry = new ApiSyncLog();
        logEntry.setPlatformCode(platform.getCode());
        logEntry.setQueryText(truncate(query, 190));
        logEntry.setPincode(pincode);
        logEntry.setStatus(status);
        logEntry.setHttpStatus(httpStatus);
        logEntry.setResultCount(resultCount);
        logEntry.setCreditsRemaining(creditsRemaining);
        logEntry.setErrorMessage(errorMessage != null ? truncate(errorMessage, 250) : null);
        logEntry.setCheckedAt(now);
        syncLogRepository.save(logEntry);
    }

    private Optional<LiveOfferDto> extractBestMatch(Item item, String platformLabel, JsonNode body, LocalDateTime now) {
        JsonNode productsNode = findProductsArray(body);
        if (productsNode == null || !productsNode.isArray() || productsNode.isEmpty()) {
            log.info("QuickCommerceAPI [{}]: 0 raw products returned for '{}'", platformLabel, item.getName());
            return Optional.empty();
        }
        log.info("QuickCommerceAPI [{}]: {} raw products returned for '{}'", platformLabel, productsNode.size(), item.getName());

        List<LiveOfferDto> candidates = new ArrayList<>();
        for (JsonNode node : productsNode) {
            String extName = firstText(node, "name", "title", "product_name", "productName");
            String extBrand = firstText(node, "brand", "brand_name", "brandName");
            String extWeight = firstText(node, "weight", "quantity", "unit", "pack_size", "packSize", "size");
            String extVariant = firstText(node, "variant", "flavour", "type");

            if (!productMatcher.isExactMatch(
                    item.getName(), item.getBrand(), item.getUnitSize(),
                    extName, extBrand, extWeight)) {
                continue;
            }

            BigDecimal offerPrice = firstDecimal(node, "offer_price", "selling_price", "price", "discounted_price", "sp");
            BigDecimal mrp = firstDecimal(node, "mrp", "original_price", "retail_price");
            if (offerPrice == null || offerPrice.compareTo(BigDecimal.ZERO) <= 0) {
                offerPrice = mrp;
            }
            if (offerPrice == null || offerPrice.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            if (mrp == null || mrp.compareTo(offerPrice) < 0) {
                mrp = offerPrice;
            }

            int discountPct = 0;
            if (mrp.compareTo(offerPrice) > 0) {
                discountPct = mrp.subtract(offerPrice)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(mrp, 0, RoundingMode.HALF_UP)
                        .intValue();
            }

            boolean inStock = node.has("available") ? node.path("available").asBoolean(true)
                    : node.has("in_stock") ? node.path("in_stock").asBoolean(true)
                    : node.path("inStock").asBoolean(true);
            String extId = firstText(node, "productId", "product_id", "id");
            String eta = firstText(node, "platform_sla", "eta", "delivery_time", "sla");
            if (eta == null) {
                eta = firstText(node.path("platform"), "sla", "eta");
            }
            String url = firstText(node, "url", "product_url", "deeplink", "link");
            String displayPack = (extWeight != null && !extWeight.isBlank()) ? extWeight : item.getUnitSize();

            candidates.add(LiveOfferDto.builder()
                    .platform(platformLabel)
                    .externalProductId(extId)
                    .productName(extName)
                    .brand(extBrand != null && !extBrand.isBlank() ? extBrand : item.getBrand())
                    .variant(extVariant)
                    .packageSize(displayPack)
                    .price(offerPrice.setScale(2, RoundingMode.HALF_UP))
                    .mrp(mrp.setScale(2, RoundingMode.HALF_UP))
                    .discountPercent(discountPct)
                    .inStock(inStock)
                    .eta(eta)
                    .productUrl(url)
                    .cheapest(false)
                    .checkedAt(now)
                    .build());
        }

        return candidates.stream()
                .min(Comparator.comparing(LiveOfferDto::isInStock).reversed()
                        .thenComparing(LiveOfferDto::getPrice));
    }

    private JsonNode findProductsArray(JsonNode body) {
        if (body == null) return null;
        if (body.isArray()) return body;
        JsonNode data = body.path("data");
        if (data.isArray()) return data;
        for (String key : List.of("products", "items", "results")) {
            if (data.path(key).isArray()) return data.path(key);
            if (body.path(key).isArray()) return body.path(key);
        }
        return null;
    }

    private String firstText(JsonNode node, String... keys) {
        if (node == null || node.isMissingNode() || node.isNull()) return null;
        for (String k : keys) {
            JsonNode child = node.path(k);
            if (!child.isMissingNode() && !child.isNull()) {
                String v = child.asText("").trim();
                if (!v.isEmpty()) return v;
            }
        }
        return null;
    }

    private BigDecimal firstDecimal(JsonNode node, String... keys) {
        for (String k : keys) {
            BigDecimal val = parseDecimal(node.path(k));
            if (val != null) return val;
        }
        return null;
    }

    private void savePriceHistory(Item item, LocationInfo location, LiveOfferDto offer) {
        PriceHistory ph = new PriceHistory();
        ph.setProduct(item);
        ph.setSourceType("LIVE_API");
        ph.setPlatform(offer.getPlatform());
        ph.setExternalProductId(offer.getExternalProductId());
        ph.setExternalProductName(offer.getProductName());
        ph.setBrand(offer.getBrand());
        ph.setVariant(offer.getVariant());
        ph.setPackageSize(offer.getPackageSize());
        ph.setStateName(location.getState());
        ph.setCityName(location.getCity());
        ph.setLocality(location.getCity());
        ph.setPostalCode(location.getPincode());
        ph.setProductUrl(offer.getProductUrl());
        ph.setEta(offer.getEta());
        ph.setPrice(offer.getPrice());
        ph.setMrp(offer.getMrp());
        ph.setInStock(offer.isInStock());
        ph.setObservedAt(offer.getCheckedAt());
        priceHistoryRepository.save(ph);
    }

    private List<PriceHistoryDto> getRecentHistory(Long productId) {
        return priceHistoryRepository.findTop30ByProductIdOrderByObservedAtDesc(productId).stream()
                .map(ph -> PriceHistoryDto.builder()
                        .id(ph.getId())
                        .sourceType(ph.getSourceType())
                        .platform(ph.getPlatform())
                        .externalProductName(ph.getExternalProductName())
                        .packageSize(ph.getPackageSize())
                        .stateName(ph.getStateName())
                        .cityName(ph.getCityName())
                        .locality(ph.getLocality())
                        .productUrl(ph.getProductUrl())
                        .eta(ph.getEta())
                        .price(ph.getPrice())
                        .mrp(ph.getMrp())
                        .inStock(ph.isInStock())
                        .observedAt(ph.getObservedAt())
                        .build())
                .toList();
    }

    private synchronized boolean tryAcquireRateLimit(int permits) {
        Instant cutoff = Instant.now().minus(1, ChronoUnit.MINUTES);
        while (!requestTimestamps.isEmpty() && requestTimestamps.peekFirst().isBefore(cutoff)) {
            requestTimestamps.pollFirst();
        }
        if (requestTimestamps.size() + permits > rateLimitPerMinute) {
            return false;
        }
        Instant now = Instant.now();
        for (int i = 0; i < permits; i++) {
            requestTimestamps.addLast(now);
        }
        return true;
    }

    private String buildSearchQuery(Item item) {
        return item.getName().replaceAll("\\s*\\([^)]*\\)", "").trim();
    }

    private BigDecimal parseDecimal(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) return null;
        try {
            return new BigDecimal(node.asText());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    private String computeOverallStatus(List<LiveOfferDto> offers, Map<String, String> statuses) {
        if (!offers.isEmpty()) {
            boolean anyError = statuses.values().stream()
                    .anyMatch(s -> s.equals("UNAVAILABLE") || s.equals("AUTH_FAILED") || s.equals("RATE_LIMITED"));
            return anyError ? "PARTIAL" : "OK";
        }
        if (statuses.values().stream().anyMatch("CREDITS_EXHAUSTED"::equals)) return "CREDITS_EXHAUSTED";
        if (statuses.values().stream().anyMatch("AUTH_FAILED"::equals)) return "AUTH_FAILED";
        if (statuses.values().stream().anyMatch("RATE_LIMITED"::equals)) return "RATE_LIMITED";
        if (statuses.values().stream().allMatch("NOT_SERVICEABLE"::equals)) return "NOT_SERVICEABLE";
        if (statuses.values().stream().anyMatch("NO_EXACT_MATCH"::equals)) return "NO_EXACT_MATCH";
        return "UNAVAILABLE";
    }

    private String buildStatusMessage(String status, int count, LocationInfo loc) {
        String locStr = loc.getCity() + ", " + loc.getState() + (loc.getPincode() != null ? " (" + loc.getPincode() + ")" : "");
        return switch (status) {
            case "OK" -> "Retrieved " + count + " live exact-match offer(s) for " + locStr + ".";
            case "PARTIAL" -> "Retrieved " + count + " live offer(s) for " + locStr + "; some platforms were unavailable or did not match.";
            case "CREDITS_EXHAUSTED" -> "QuickCommerceAPI credits are exhausted. Please top up your provider account.";
            case "NOT_SERVICEABLE" -> "No active quick-commerce platforms currently serve " + locStr + ".";
            case "NO_EXACT_MATCH" -> "No exact brand/variant/package-size match found on QuickCommerceAPI for " + locStr + ".";
            case "AUTH_FAILED" -> "QuickCommerceAPI rejected the configured API key.";
            case "RATE_LIMITED" -> "QuickCommerceAPI provider rate limit reached. Please wait briefly and try again.";
            default -> "Live quick-commerce platforms are currently unavailable for " + locStr + ".";
        };
    }

    private record PlatformCallResult(
            JsonNode body,
            String creditsRemaining,
            String errorStatus,
            Integer httpStatus,
            String errorMessage
    ) {}

    private record CachedResult(
            String status,
            String message,
            LocalDateTime checkedAt,
            String creditsRemaining,
            BigDecimal cheapestPrice,
            String cheapestPlatform,
            List<LiveOfferDto> offers,
            List<String> unavailablePlatforms,
            Map<String, String> platformStatuses
    ) {
        boolean isExpired(int ttlMinutes) {
            return checkedAt.plusMinutes(ttlMinutes).isBefore(LocalDateTime.now());
        }
    }
}

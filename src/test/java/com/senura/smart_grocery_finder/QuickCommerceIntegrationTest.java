package com.senura.smart_grocery_finder;

import com.senura.smart_grocery_finder.dto.LiveComparisonResponse;
import com.senura.smart_grocery_finder.dto.LiveComparisonResponse.LocationInfo;
import com.senura.smart_grocery_finder.entity.Item;
import com.senura.smart_grocery_finder.exception.BadRequestException;
import com.senura.smart_grocery_finder.repository.*;
import com.senura.smart_grocery_finder.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:panindiatestdb;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "app.seed.enabled=true",
        "quickcommerce.api.key="
})
class QuickCommerceIntegrationTest {

    @Autowired
    private ProductMatcher productMatcher;

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private PriceHistoryRepository priceHistoryRepository;

    @Autowired
    private SupportedPlatformRepository platformRepository;

    @Autowired
    private ApiSyncLogRepository syncLogRepository;

    @Autowired
    private ProductService productService;

    @Autowired
    private PanIndiaLocationService locationService;

    @Autowired
    private QuickCommerceService quickCommerceServiceWithoutKey;

    @Autowired
    private AdminService adminService;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void liveStatusEndpointShouldReportConfigurationWithoutExposingKey() throws Exception {
        assertFalse(quickCommerceServiceWithoutKey.isApiKeyConfigured());
        assertFalse(adminService.getTelemetry().isApiKeyConfigured());

        mockMvc.perform(get("/api/products/live-status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liveApiConfigured").value(false));
    }

    @Test
    void shouldValidateAndResolveMultiStateIndianPincodes() {
        assertFalse(locationService.isValidIndianPincode("012345"));
        assertFalse(locationService.isValidIndianPincode("12345"));
        assertThrows(BadRequestException.class, () -> locationService.resolveLocation(null, null, "012345"));

        LocationInfo mumbai = locationService.resolveLocation("Maharashtra", "Mumbai", "400001");
        assertEquals("Maharashtra", mumbai.getState());
        assertEquals("Mumbai", mumbai.getCity());

        LocationInfo bengaluru = locationService.resolveLocation(null, null, "560001");
        assertEquals("Karnataka", bengaluru.getState());
        assertEquals("Bengaluru", bengaluru.getCity());

        LocationInfo delhi = locationService.resolveLocation(null, null, "110001");
        assertEquals("Delhi", delhi.getState());

        LocationInfo kolkata = locationService.resolveLocation(null, null, "700001");
        assertEquals("West Bengal", kolkata.getState());
    }

    @Test
    void matcherShouldRejectDifferentPackageSizesAndVariants() {
        assertTrue(productMatcher.isExactMatch(
                "Aashirvaad Shudh Chakki Atta", "Aashirvaad", "5 kg",
                "Aashirvaad Shudh Chakki Whole Wheat Atta 5kg", "Aashirvaad", "5 kg"));

        assertFalse(productMatcher.isExactMatch(
                "Aashirvaad Shudh Chakki Atta", "Aashirvaad", "5 kg",
                "Aashirvaad Shudh Chakki Whole Wheat Atta 1kg", "Aashirvaad", "1 kg"));

        // Variant conflict: Top Load vs Front Load
        assertFalse(productMatcher.isExactMatch(
                "Surf Excel Matic Top Load", "Surf Excel", "2 kg",
                "Surf Excel Matic Front Load Detergent 2kg", "Surf Excel", "2 kg"));

        // Variant conflict: Sunflower vs Gingelly
        assertFalse(productMatcher.isExactMatch(
                "Fortune Sunlite Sunflower Oil", "Fortune", "1 L",
                "Fortune Gingelly Oil 1L", "Fortune", "1 L"));

        // Multipack normalization: 3 x 100 g == 300g
        assertTrue(productMatcher.isExactMatch(
                "Dove Cream Beauty Bathing Bar", "Dove", "3 x 100 g",
                "Dove Cream Beauty Bar Pack of 3", "Dove", "300 g"));
    }

    @Test
    void shouldNotSubstituteDemoPricesWhenApiKeyIsMissingAndShouldScopeDemoToCity() {
        Item atta = itemRepository.findByNameIgnoreCase("Aashirvaad Shudh Chakki Atta").orElseThrow();

        // Non-Chennai city (Bengaluru 560001) must NOT show Chennai demonstration prices
        LiveComparisonResponse blrRes = quickCommerceServiceWithoutKey.compareLivePrices(atta.getId(), "Karnataka", "Bengaluru", "560001");
        assertEquals("API_KEY_MISSING", blrRes.getLiveStatus());
        assertEquals("Bengaluru", blrRes.getLocation().getCity());
        assertTrue(blrRes.getLiveOffers().isEmpty());
        assertEquals(7, blrRes.getUnavailablePlatforms().size());
        assertTrue(blrRes.getDemoStoreComparison().getStorePrices().isEmpty());

        // Chennai (600017) should include historical Chennai demonstration prices
        LiveComparisonResponse chnRes = quickCommerceServiceWithoutKey.compareLivePrices(atta.getId(), "Tamil Nadu", "Chennai", "600017");
        assertEquals("Chennai", chnRes.getLocation().getCity());
        assertFalse(chnRes.getDemoStoreComparison().getStorePrices().isEmpty());
    }

    @Test
    void shouldSupport36StatesCitySearchAndAdminCityCrud() throws Exception {
        assertEquals(36, locationService.getAllStates().size());
        assertTrue(locationService.getCities(null, null).size() >= 75);
        assertFalse(locationService.getCities(null, "Tirupati").isEmpty());

        mockMvc.perform(get("/api/locations/states"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(36));

        mockMvc.perform(get("/api/locations/cities?search=Surat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Surat"));

        Long kaId = locationService.getAllStates().stream()
                .filter(s -> "Karnataka".equals(s.getName()))
                .findFirst().orElseThrow().getId();
        var created = adminService.createCity(kaId, "Tumakuru", "572101", 13.3379, 77.1173);
        assertNotNull(created.getId());
        var updated = adminService.updateCity(created.getId(), kaId, "Tumkur", "572101", 13.3379, 77.1173);
        assertEquals("Tumkur", updated.getName());
        adminService.deleteCity(created.getId());
    }

    @Test
    void shouldQueryAllSevenPlatformsWithPincodeForPanIndiaAndRecordTelemetry() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        QuickCommerceService svc = new QuickCommerceService(
                builder, itemRepository, priceHistoryRepository,
                platformRepository, syncLogRepository,
                productService, locationService, productMatcher,
                "https://api.quickcommerceapi.com", "test-secret-key", 15, 30
        );

        String blinkitJson = """
                {
                  "status": "success",
                  "data": {
                    "products": [
                      { "name": "Aashirvaad Shudh Chakki Atta 5kg", "brand": "Aashirvaad", "weight": "5 kg", "mrp": 295, "offer_price": 265, "available": true, "productId": "b-5kg", "platform_sla": "10 mins", "url": "https://blinkit.com/prn/b-5kg" }
                    ]
                  }
                }
                """;
        String dmartJson = """
                {
                  "status": "success",
                  "data": {
                    "products": [
                      { "name": "Aashirvaad Shudh Chakki Atta 5kg", "brand": "Aashirvaad", "weight": "5000 g", "mrp": 295, "offer_price": 252, "available": true, "productId": "dm-5kg", "platform_sla": "Next Day", "url": "https://dmart.in/p/dm-5kg" }
                    ]
                  }
                }
                """;
        String emptyJson = """
                { "status": "success", "data": { "products": [] } }
                """;

        server.expect(requestTo(containsString("platform=BlinkIt")))
                .andExpect(header("X-API-Key", "test-secret-key"))
                .andRespond(withSuccess(blinkitJson, MediaType.APPLICATION_JSON));
        server.expect(requestTo(containsString("platform=Zepto")))
                .andRespond(withSuccess(emptyJson, MediaType.APPLICATION_JSON));
        server.expect(requestTo(containsString("platform=Swiggy")))
                .andRespond(withSuccess(emptyJson, MediaType.APPLICATION_JSON));
        server.expect(requestTo(containsString("platform=BigBasket")))
                .andRespond(withServerError());
        server.expect(requestTo(containsString("platform=DMart")))
                .andExpect(requestTo(containsString("pincode=400001")))
                .andRespond(withSuccess(dmartJson, MediaType.APPLICATION_JSON));
        server.expect(requestTo(containsString("platform=JioMart")))
                .andExpect(requestTo(containsString("pincode=400001")))
                .andRespond(withSuccess(emptyJson, MediaType.APPLICATION_JSON));
        server.expect(requestTo(containsString("platform=Minutes")))
                .andExpect(requestTo(containsString("pincode=400001")))
                .andRespond(withSuccess(emptyJson, MediaType.APPLICATION_JSON));

        Item atta = itemRepository.findByNameIgnoreCase("Aashirvaad Shudh Chakki Atta").orElseThrow();
        LiveComparisonResponse res = svc.compareLivePrices(atta.getId(), "Maharashtra", "Mumbai", "400001");

        server.verify();
        assertEquals("PARTIAL", res.getLiveStatus());
        assertEquals("Mumbai", res.getLocation().getCity());
        assertEquals(2, res.getLiveOffers().size());
        assertEquals("DMart Ready", res.getCheapestLivePlatform());
        assertEquals(0, res.getCheapestLivePrice().compareTo(new BigDecimal("252.00")));
        assertEquals("https://dmart.in/p/dm-5kg", res.getLiveOffers().get(0).getProductUrl());
        assertEquals(5, res.getUnavailablePlatforms().size());

        var telemetry = adminService.getTelemetry();
        assertTrue(telemetry.getSupportedStatesCount() >= 30);
        assertTrue(telemetry.getSupportedCitiesCount() >= 25);
        assertTrue(telemetry.getTotalApiCalls() >= 7);
        assertNotNull(telemetry.getLastSuccessfulSync());
    }

    @Test
    void shouldMatchGuwahatiOnionAndHandle429RetryCreditExhaustionAndThrottle() {
        // 1. Exact match for Blinkit's real Guwahati response ("Onion (Piyaj)", "1 kg")
        assertTrue(productMatcher.isExactMatch(
                "Big Onions (Bellary)", "Farm Fresh", "1 kg",
                "Onion (Piyaj)", "Freshbury", "1 kg"));
        assertFalse(productMatcher.isExactMatch(
                "Big Onions (Bellary)", "Farm Fresh", "1 kg",
                "Onion (Piyaj)", "Freshbury", "500 g"));

        // 2. HTTP 429 with Retry-After -> retries and succeeds, plus genuine Guwahati payload
        RestClient.Builder retryBuilder = RestClient.builder();
        MockRestServiceServer retryServer = MockRestServiceServer.bindTo(retryBuilder).build();
        QuickCommerceService retrySvc = new QuickCommerceService(
                retryBuilder, itemRepository, priceHistoryRepository,
                platformRepository, syncLogRepository,
                productService, locationService, productMatcher,
                "https://api.quickcommerceapi.com", "test-secret-key", 15, 60
        ) {
            @Override
            protected void sleepBackoff(long millis) { /* no-op in test */ }
        };

        String guwahatiBlinkit = """
                {
                  "status": "success",
                  "credits_remaining": 75,
                  "data": {
                    "products": [
                      { "id": "530158", "name": "Onion (Piyaj)", "brand": "Freshbury", "available": true, "mrp": 73, "offer_price": 59, "quantity": "1 kg", "deeplink": "https://blinkit.com/prn/x/prid/530158" }
                    ]
                  }
                }
                """;
        String emptyJson = """
                { "status": "success", "data": { "products": [] } }
                """;

        HttpHeaders retryHdr = new HttpHeaders();
        retryHdr.add("Retry-After", "1");
        retryServer.expect(requestTo(containsString("platform=BlinkIt")))
                .andExpect(requestTo(containsString("pincode=781001")))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).headers(retryHdr));
        retryServer.expect(requestTo(containsString("platform=BlinkIt")))
                .andRespond(withSuccess(guwahatiBlinkit, MediaType.APPLICATION_JSON));
        for (int i = 0; i < 6; i++) {
            retryServer.expect(requestTo(containsString("pincode=781001")))
                    .andRespond(withSuccess(emptyJson, MediaType.APPLICATION_JSON));
        }

        Item onion = itemRepository.findByNameIgnoreCase("Big Onions (Bellary)").orElseThrow();
        LiveComparisonResponse ghyRes = retrySvc.compareLivePrices(onion.getId(), "Assam", "Guwahati", "781001");
        retryServer.verify();

        assertEquals("OK", ghyRes.getLiveStatus());
        assertEquals("Guwahati", ghyRes.getLocation().getCity());
        assertEquals("75", ghyRes.getCreditsRemaining());
        assertEquals(1, ghyRes.getLiveOffers().size());
        assertEquals("Blinkit", ghyRes.getCheapestLivePlatform());
        assertEquals(0, ghyRes.getCheapestLivePrice().compareTo(new BigDecimal("59.00")));
        assertEquals("https://blinkit.com/prn/x/prid/530158", ghyRes.getLiveOffers().get(0).getProductUrl());
        // Guwahati must NOT leak Chennai demo stores
        assertTrue(ghyRes.getDemoStoreComparison().getStorePrices().isEmpty());

        // 3. Provider credit exhaustion (HTTP 402) stops further platform calls
        RestClient.Builder creditBuilder = RestClient.builder();
        MockRestServiceServer creditServer = MockRestServiceServer.bindTo(creditBuilder).build();
        QuickCommerceService creditSvc = new QuickCommerceService(
                creditBuilder, itemRepository, priceHistoryRepository,
                platformRepository, syncLogRepository,
                productService, locationService, productMatcher,
                "https://api.quickcommerceapi.com", "test-secret-key", 15, 60
        );
        creditServer.expect(requestTo(containsString("platform=BlinkIt")))
                .andRespond(withStatus(HttpStatus.PAYMENT_REQUIRED)
                        .body("{\"error\":\"Insufficient credits\"}")
                        .contentType(MediaType.APPLICATION_JSON));

        LiveComparisonResponse credRes = creditSvc.compareLivePrices(onion.getId(), "Assam", "Guwahati", "781001");
        creditServer.verify();
        assertEquals("CREDITS_EXHAUSTED", credRes.getLiveStatus());

        // 4. Internal rate limiter when rateLimitPerMinute < activePlatforms.size()
        QuickCommerceService throttledSvc = new QuickCommerceService(
                RestClient.builder(), itemRepository, priceHistoryRepository,
                platformRepository, syncLogRepository,
                productService, locationService, productMatcher,
                "https://api.quickcommerceapi.com", "test-secret-key", 15, 3
        );
        LiveComparisonResponse thrRes = throttledSvc.compareLivePrices(onion.getId(), "Assam", "Guwahati", "781001");
        assertEquals("RATE_LIMITED", thrRes.getLiveStatus());
    }
}

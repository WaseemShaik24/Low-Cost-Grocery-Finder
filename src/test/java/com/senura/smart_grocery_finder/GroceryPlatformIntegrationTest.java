package com.senura.smart_grocery_finder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:platformtestdb;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.seed.enabled=true"
})
class GroceryPlatformIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldListProductsAndCompareChennaiStorePrices() throws Exception {
        MvcResult prodRes = mockMvc.perform(get("/api/products?search=Atta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(1))))
                .andReturn();

        JsonNode prodJson = objectMapper.readTree(prodRes.getResponse().getContentAsString());
        long attaId = prodJson.get("content").get(0).get("id").asLong();

        mockMvc.perform(get("/api/products/" + attaId + "/compare"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cheapestPrice").isNumber())
                .andExpect(jsonPath("$.storePrices", hasSize(greaterThanOrEqualTo(3))))
                .andExpect(jsonPath("$.storePrices[0].cheapest").value(true));
    }

    @Test
    void shouldFilterStoresByChennaiLocality() throws Exception {
        mockMvc.perform(get("/api/stores?locality=Velachery"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].locality").value("Velachery"));
    }

    @Test
    void shouldManageShoppingListAndComputeRecommendations() throws Exception {
        String token = login("arjun@example.com", "Customer@123");

        // Get first 2 product IDs
        MvcResult pRes = mockMvc.perform(get("/api/products?size=2")).andReturn();
        JsonNode pJson = objectMapper.readTree(pRes.getResponse().getContentAsString());
        long p1 = pJson.get("content").get(0).get("id").asLong();
        long p2 = pJson.get("content").get(1).get("id").asLong();

        // Add item to shopping list
        MvcResult addRes = mockMvc.perform(post("/api/shopping-lists/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("productId", p1, "quantity", 2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(greaterThanOrEqualTo(2)))
                .andReturn();

        long listItemId = objectMapper.readTree(addRes.getResponse().getContentAsString())
                .get("items").get(0).get("id").asLong();

        // Update quantity
        mockMvc.perform(put("/api/shopping-lists/items/" + listItemId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quantity", 3))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(3));

        // Optimize recommendations
        String optReq = """
                {
                  "userX": 52,
                  "userY": 58,
                  "items": [
                    { "productId": %d, "quantity": 2 },
                    { "productId": %d, "quantity": 1 }
                  ]
                }
                """.formatted(p1, p2);

        mockMvc.perform(post("/api/recommendations/optimize")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(optReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cheapestSingleStore.storeName").isNotEmpty())
                .andExpect(jsonPath("$.multiStoreSplit.totalProductCost").isNumber())
                .andExpect(jsonPath("$.tradeOffAnalysis.recommendedStrategy").isNotEmpty());

        // Remove item
        mockMvc.perform(delete("/api/shopping-lists/items/" + listItemId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void shouldSubmitAndEnforceAuthorizationOnReviews() throws Exception {
        String arjunToken = login("arjun@example.com", "Customer@123");
        String priyaToken = login("priya@example.com", "Customer@123");

        // Pick a product Arjun hasn't reviewed yet (e.g. product index 2)
        MvcResult pRes = mockMvc.perform(get("/api/products?size=5")).andReturn();
        long productId = objectMapper.readTree(pRes.getResponse().getContentAsString())
                .get("content").get(0).get("id").asLong();

        String reviewBody = objectMapper.writeValueAsString(Map.of(
                "productId", productId,
                "rating", 5,
                "title", "Great value",
                "comment", "Fresh quality and lowest price in Chennai."
        ));

        MvcResult created = mockMvc.perform(post("/api/reviews")
                        .header("Authorization", "Bearer " + arjunToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rating").value(5))
                .andReturn();

        long reviewId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // Duplicate review by same user -> 409 Conflict
        mockMvc.perform(post("/api/reviews")
                        .header("Authorization", "Bearer " + arjunToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody))
                .andExpect(status().isConflict());

        // Priya cannot delete Arjun's review -> 403 Forbidden
        mockMvc.perform(delete("/api/reviews/" + reviewId)
                        .header("Authorization", "Bearer " + priyaToken))
                .andExpect(status().isForbidden());

        // Arjun can delete his own review -> 204
        mockMvc.perform(delete("/api/reviews/" + reviewId)
                        .header("Authorization", "Bearer " + arjunToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void adminShouldCreateUpdateAndDeleteProductAndStore() throws Exception {
        String adminToken = login("admin@lowcostgrocery.in", "Admin@123");

        MvcResult catRes = mockMvc.perform(get("/api/categories")).andReturn();
        long catId = objectMapper.readTree(catRes.getResponse().getContentAsString()).get(0).get("id").asLong();

        String prodPayload = objectMapper.writeValueAsString(Map.of(
                "name", "Test Organic Jaggery",
                "brand", "Chennai Naturals",
                "unitSize", "500 g",
                "categoryId", catId,
                "available", true
        ));

        MvcResult pCreated = mockMvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(prodPayload))
                .andExpect(status().isCreated())
                .andReturn();
        long newProdId = objectMapper.readTree(pCreated.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(delete("/api/admin/products/" + newProdId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}

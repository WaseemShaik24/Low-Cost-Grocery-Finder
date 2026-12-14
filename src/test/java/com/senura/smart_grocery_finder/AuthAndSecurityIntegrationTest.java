package com.senura.smart_grocery_finder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.senura.smart_grocery_finder.entity.User;
import com.senura.smart_grocery_finder.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:authtestdb;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.seed.enabled=true"
})
class AuthAndSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void registerShouldEncryptPasswordAndPreventDuplicateEmail() throws Exception {
        String payload = """
                {
                  "fullName": "Karthik Subramanian",
                  "email": "karthik.test@example.com",
                  "password": "Password123",
                  "phone": "9840099999",
                  "preferredLocality": "Adyar"
                }
                """;

        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("karthik.test@example.com"))
                .andReturn();

        User saved = userRepository.findByEmailIgnoreCase("karthik.test@example.com").orElseThrow();
        assertNotEquals("Password123", saved.getPassword());
        assertTrue(passwordEncoder.matches("Password123", saved.getPassword()));

        // Duplicate email must fail with 409 Conflict
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict());
    }

    @Test
    void roleBasedAuthorizationShouldProtectAdminEndpoints() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(get("/api/admin/stats"))
                .andExpect(status().isUnauthorized());

        // Customer login -> 403 on /api/admin/stats
        String custToken = loginAndGetToken("priya@example.com", "Customer@123");
        mockMvc.perform(get("/api/admin/stats")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isForbidden());

        // Admin login -> 200 on /api/admin/stats
        String adminToken = loginAndGetToken("admin@lowcostgrocery.in", "Admin@123");
        mockMvc.perform(get("/api/admin/stats")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProducts").isNumber())
                .andExpect(jsonPath("$.totalStores").isNumber());
    }

    @Test
    void invalidLoginShouldReturn401() throws Exception {
        String payload = """
                { "email": "priya@example.com", "password": "WrongPassword" }
                """;
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized());
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(
                java.util.Map.of("email", email, "password", password));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }
}

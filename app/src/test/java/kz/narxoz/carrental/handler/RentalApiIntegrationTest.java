package kz.narxoz.carrental.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import kz.narxoz.carrental.config.Application;
import kz.narxoz.carrental.config.TokenService;
import kz.narxoz.carrental.persistence.RentalJpa;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(classes = Application.class)
@AutoConfigureMockMvc
class RentalApiIntegrationTest {

    private static final String BASE = "/api/v1/rental-requests";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private RentalJpa rentals;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private TokenService tokens;

    private String carId;

    private String customer() {
        return "Bearer " + tokens.issue("user", List.of("USER")).value();
    }

    private String manager() {
        return "Bearer " + tokens.issue("manager", List.of("MANAGER")).value();
    }

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("DELETE FROM rental_request");
        carId = jdbc.queryForObject("SELECT id::text FROM car WHERE brand = 'Toyota' AND model = 'Camry'",
                String.class);
    }

    private String json(String key, int fromDays, int nights) {
        String keyPart = key == null ? "" : "\"businessKey\":\"%s\",".formatted(key);
        return "{%s\"carId\":\"%s\",\"startDate\":\"%s\",\"endDate\":\"%s\"}".formatted(keyPart, carId,
                LocalDate.now().plusDays(fromDays), LocalDate.now().plusDays(fromDays + nights));
    }

    private String createRequest(String key, int fromDays) throws Exception {
        MvcResult created = mvc.perform(post(BASE).header("Authorization", manager())
                        .contentType(MediaType.APPLICATION_JSON).content(json(key, fromDays, 3)))
                .andExpect(status().isCreated())
                .andReturn();
        return created.getResponse().getHeader("Location");
    }

    @Test
    void createThenReadByLocation() throws Exception {
        String location = createRequest("RR-301", 40);
        mvc.perform(get(location).header("Authorization", manager()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.businessKey").value("RR-301"))
                .andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.carName").value("Toyota Camry"))
                .andExpect(jsonPath("$.totalPrice").value(79800.0));
        assertEquals(1, rentals.count("RR-301"));
    }

    @Test
    void theServerPricesTheBookingAndAssignsTheKey() throws Exception {
        mvc.perform(post(BASE).header("Authorization", customer()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(null, 50, 1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.businessKey").value(org.hamcrest.Matchers.startsWith("RR-")))
                .andExpect(jsonPath("$.customer").value("user"))
                .andExpect(jsonPath("$.totalPrice").value(28000.0));
    }

    @Test
    void secondPostOfSameKeyIs409AndCountStaysOne() throws Exception {
        mvc.perform(post(BASE).header("Authorization", manager()).contentType(MediaType.APPLICATION_JSON)
                        .content(json("RR-302", 60, 2)))
                .andExpect(status().isCreated());
        mvc.perform(post(BASE).header("Authorization", manager()).contentType(MediaType.APPLICATION_JSON)
                        .content(json("RR-302", 80, 2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE"));
        assertEquals(1, rentals.count("RR-302"));
    }

    @Test
    void unknownUuidIs404() throws Exception {
        mvc.perform(get(BASE + "/" + UUID.randomUUID()).header("Authorization", manager()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void endBeforeStartLeavesNoRow() throws Exception {
        String body = "{\"businessKey\":\"RR-303\",\"carId\":\"%s\",\"startDate\":\"%s\",\"endDate\":\"%s\"}"
                .formatted(carId, LocalDate.now().plusDays(10), LocalDate.now().plusDays(8));
        mvc.perform(post(BASE).header("Authorization", manager()).contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION"));
        assertEquals(0, rentals.count("RR-303"));
    }

    @Test
    void anonymousCreateIs401AndLeavesNoRow() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(json("RR-304", 20, 2)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("valid token required"));
        assertEquals(0, rentals.count("RR-304"));
    }

    @Test
    void customerCannotApproveAndTheRowStaysRequested() throws Exception {
        String location = createRequest("RR-305", 90);
        mvc.perform(post(location + "/approve").header("Authorization", customer()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("not allowed for your role"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());
        mvc.perform(get(location).header("Authorization", manager()))
                .andExpect(jsonPath("$.status").value("REQUESTED"));
    }

    @Test
    void managerApprovesOnceThenPolicySaysNo() throws Exception {
        String location = createRequest("RR-306", 100);
        mvc.perform(post(location + "/approve").header("Authorization", manager()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(get(location).header("Authorization", manager()))
                .andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(post(location + "/approve").header("Authorization", manager()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
        mvc.perform(get(location).header("Authorization", manager()))
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void managerRejectsAndAHandedOverRentalIsFinal() throws Exception {
        String rejected = createRequest("RR-310", 110);
        mvc.perform(post(rejected + "/reject").header("Authorization", manager()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
        mvc.perform(post(rejected + "/approve").header("Authorization", manager()))
                .andExpect(status().isConflict());

        String handed = createRequest("RR-311", 120);
        mvc.perform(post(handed + "/approve").header("Authorization", manager())).andExpect(status().isOk());
        mvc.perform(post(handed + "/rent").header("Authorization", manager()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RENTED"));
        mvc.perform(post(handed + "/cancel").header("Authorization", manager()))
                .andExpect(status().isConflict());
    }

    @Test
    void successResponseCarriesTheCorrelationId() throws Exception {
        mvc.perform(post(BASE).header("Authorization", manager()).header("X-Correlation-Id", "car-201")
                        .contentType(MediaType.APPLICATION_JSON).content(json("RR-308", 130, 2)))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Correlation-Id", "car-201"));
    }

    @Test
    void approveStaysSuccessWhenTheDownstreamIsDown() throws Exception {
        String location = createRequest("RR-309", 140);
        mvc.perform(post(location + "/approve").header("Authorization", manager()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(get(location).header("Authorization", manager()))
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void approveWithoutTokenIs401() throws Exception {
        String location = createRequest("RR-307", 150);
        mvc.perform(post(location + "/approve"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(get(location).header("Authorization", manager()))
                .andExpect(jsonPath("$.status").value("REQUESTED"));
    }

    @Test
    void approveUnknownIdIs404ForManager() throws Exception {
        mvc.perform(post(BASE + "/" + UUID.randomUUID() + "/approve").header("Authorization", manager()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void openApiListsStatuses() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/rental-requests'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/rental-requests'].post.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/rental-requests'].post.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/rental-requests/{id}'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/rental-requests/{id}'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/rental-requests/{id}/approve'].post.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/rental-requests/{id}/approve'].post.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/rental-requests/{id}/approve'].post.responses['403']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/cars'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/cars/{id}/quote'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/locations'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/me'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/me'].get.responses['401']").exists());
    }
}

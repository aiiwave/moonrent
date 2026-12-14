package kz.narxoz.carrental.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import kz.narxoz.carrental.config.Application;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(classes = Application.class)
@AutoConfigureMockMvc
class AccessFlowIntegrationTest {

    private static final String AUTH = "/api/v1/auth";
    private static final String RENTALS = "/api/v1/rental-requests";
    private static final String USERS = "/api/v1/users";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void cleanTestUsers() {
        jdbc.execute("DELETE FROM rental_request");
        jdbc.execute("DELETE FROM app_user WHERE username LIKE 'it-%'");
    }

    private String register(String name) throws Exception {
        String body = ("{\"username\":\"%s\",\"email\":\"%s@example.kz\",\"password\":\"s3cret-pass\","
                + "\"fullName\":\"Test %s\"}").formatted(name, name, name);
        String json = mvc.perform(post(AUTH + "/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private String login(String name, String password) throws Exception {
        String json = mvc.perform(post(AUTH + "/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(name, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(json, "$.accessToken");
    }

    private String booking(int fromDays, int nights) {
        String carId = jdbc.queryForObject("SELECT id::text FROM car WHERE brand = 'Kia' AND model = 'Rio'",
                String.class);
        return "{\"carId\":\"%s\",\"startDate\":\"%s\",\"endDate\":\"%s\"}".formatted(carId,
                java.time.LocalDate.now().plusDays(fromDays), java.time.LocalDate.now().plusDays(fromDays + nights));
    }

    @Test
    void registeredUserIsInTheTableWithABcryptHashAndCanLogIn() throws Exception {
        register("it-aigerim");
        String hash = jdbc.queryForObject("SELECT password_hash FROM app_user WHERE username = 'it-aigerim'", String.class);
        assertTrue(hash.startsWith("{bcrypt}"));
        assertFalse(hash.contains("s3cret-pass"));
        String role = jdbc.queryForObject("SELECT role FROM app_user WHERE username = 'it-aigerim'", String.class);
        assertEquals("USER", role);
        login("it-aigerim", "s3cret-pass");
    }

    @Test
    void sameUsernameOrEmailTwiceIs409() throws Exception {
        register("it-dup");
        mvc.perform(post(AUTH + "/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"IT-DUP\",\"email\":\"other@example.kz\",\"password\":\"s3cret-pass\","
                                + "\"fullName\":\"Again\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE"));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM app_user WHERE username = 'it-dup'", Integer.class));
    }

    @Test
    void aCustomerSeesOnlyTheirOwnRequestsAndStaffSeeAll() throws Exception {
        register("it-one");
        register("it-two");
        String one = login("it-one", "s3cret-pass");
        String two = login("it-two", "s3cret-pass");

        String created = mvc.perform(post(RENTALS).header("Authorization", one)
                        .contentType(MediaType.APPLICATION_JSON).content(booking(30, 3)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.businessKey").value(org.hamcrest.Matchers.startsWith("RR-")))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(created, "$.id");

        mvc.perform(get(RENTALS).header("Authorization", one))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get(RENTALS).header("Authorization", two))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get(RENTALS + "/" + id).header("Authorization", two))
                .andExpect(status().isNotFound());
        mvc.perform(get(RENTALS).header("Authorization", login("manager", "manager-dev")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get(RENTALS).header("Authorization", login("admin", "admin-dev")))
                .andExpect(status().isOk());
    }

    @Test
    void managerGivesAccessAndTheGrantIsStored() throws Exception {
        String id = register("it-promote");
        String manager = login("manager", "manager-dev");
        mvc.perform(patch(USERS + "/" + id + "/role").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"MANAGER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MANAGER"));
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM role_grant g JOIN app_user u ON u.id = g.user_id"
                        + " WHERE u.username = 'it-promote' AND g.old_role = 'USER' AND g.new_role = 'MANAGER'",
                Integer.class));

        mvc.perform(get("/api/me").header("Authorization", login("it-promote", "s3cret-pass")))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_MANAGER"));
    }

    @Test
    void aManagerCannotMakeAnAdminOrTouchOne() throws Exception {
        String id = register("it-nope");
        String manager = login("manager", "manager-dev");
        mvc.perform(patch(USERS + "/" + id + "/role").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        String adminId = jdbc.queryForObject("SELECT id::text FROM app_user WHERE username = 'admin'", String.class);
        mvc.perform(patch(USERS + "/" + adminId + "/status").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"BLOCKED\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch(USERS + "/" + UUID.randomUUID() + "/role").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"MANAGER\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void aBlockedUserCannotLogInAndAnUnblockedOneCan() throws Exception {
        String id = register("it-blocked");
        String manager = login("manager", "manager-dev");
        mvc.perform(patch(USERS + "/" + id + "/status").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"BLOCKED\"}"))
                .andExpect(status().isOk());
        mvc.perform(post(AUTH + "/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"it-blocked\",\"password\":\"s3cret-pass\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("bad username or password"));
        mvc.perform(patch(USERS + "/" + id + "/status").header("Authorization", manager)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk());
        login("it-blocked", "s3cret-pass");
    }

    @Test
    void customerCannotReadTheUserListOrApprove() throws Exception {
        register("it-plain");
        String token = login("it-plain", "s3cret-pass");
        mvc.perform(get(USERS).header("Authorization", token)).andExpect(status().isForbidden());
        mvc.perform(post(RENTALS + "/" + UUID.randomUUID() + "/approve").header("Authorization", token))
                .andExpect(status().isForbidden());
    }
}

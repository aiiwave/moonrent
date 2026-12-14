package kz.narxoz.carrental.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.util.List;
import kz.narxoz.carrental.config.Application;
import kz.narxoz.carrental.config.TokenService;
import org.junit.jupiter.api.AfterEach;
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
class BookingFlowIntegrationTest {

    private static final String CARS = "/api/v1/cars";
    private static final String RENTALS = "/api/v1/rental-requests";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private TokenService tokens;

    private String rioId;

    private String customer() {
        return "Bearer " + tokens.issue("user", List.of("USER")).value();
    }

    private String manager() {
        return "Bearer " + tokens.issue("manager", List.of("MANAGER")).value();
    }

    private static LocalDate day(int plus) {
        return LocalDate.now().plusDays(plus);
    }

    @BeforeEach
    void setUp() {
        jdbc.execute("DELETE FROM rental_request");
        jdbc.execute("DELETE FROM car WHERE brand = 'ItBrand'");
        jdbc.execute("UPDATE car SET active = true");
        rioId = jdbc.queryForObject("SELECT id::text FROM car WHERE brand = 'Kia' AND model = 'Rio'", String.class);
    }

    @AfterEach
    void tearDown() {
        jdbc.execute("DELETE FROM rental_request");
        jdbc.execute("DELETE FROM car WHERE brand = 'ItBrand'");
        jdbc.execute("UPDATE car SET active = true");
    }

    private String body(int from, int to) {
        return "{\"carId\":\"%s\",\"startDate\":\"%s\",\"endDate\":\"%s\"}".formatted(rioId, day(from), day(to));
    }

    @Test
    void theCatalogIsPublicAndHasPhotosAndPrices() throws Exception {
        mvc.perform(get(CARS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(16))
                .andExpect(jsonPath("$[0].photo").value(org.hamcrest.Matchers.startsWith("/img/cars/")))
                .andExpect(jsonPath("$[0].pricePerDay").isNumber());
    }

    @Test
    void filtersNarrowTheCatalog() throws Exception {
        mvc.perform(get(CARS).param("city", "Astana"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].city", org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("Astana"))));
        mvc.perform(get(CARS).param("carClass", "MINIVAN"))
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get(CARS).param("fuel", "ELECTRIC"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].model").value("Model 3"));
        mvc.perform(get(CARS).param("maxPrice", "13000"))
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get(CARS).param("sort", "price_desc"))
                .andExpect(jsonPath("$[0].brand").value("BMW"));
    }

    @Test
    void quoteMatchesWhatTheBookingCharges() throws Exception {
        mvc.perform(get(CARS + "/" + rioId + "/quote").param("start", day(30).toString())
                        .param("end", day(33).toString()).param("gps", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days").value(3))
                .andExpect(jsonPath("$.discountPercent").value(5))
                .andExpect(jsonPath("$.total").value(45750.0));
    }

    @Test
    void aBookedCarDisappearsFromThoseDatesAndCanNotBeBookedTwice() throws Exception {
        mvc.perform(post(RENTALS).header("Authorization", customer()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(30, 33)))
                .andExpect(status().isCreated());

        mvc.perform(get(CARS).param("start", day(31).toString()).param("end", day(32).toString())
                        .param("carClass", "ECONOMY").param("city", "Almaty"))
                .andExpect(jsonPath("$[?(@.id=='" + rioId + "')]").isEmpty());
        mvc.perform(get(CARS).param("start", day(40).toString()).param("end", day(41).toString())
                        .param("carClass", "ECONOMY").param("city", "Almaty"))
                .andExpect(jsonPath("$[?(@.id=='" + rioId + "')]").isNotEmpty());

        mvc.perform(post(RENTALS).header("Authorization", manager()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(32, 35)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CAR_UNAVAILABLE"));
        mvc.perform(post(RENTALS).header("Authorization", manager()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(33, 35)))
                .andExpect(status().isCreated());
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM rental_request", Integer.class));
    }

    @Test
    void cancellingFreesTheCar() throws Exception {
        String location = mvc.perform(post(RENTALS).header("Authorization", manager())
                        .contentType(MediaType.APPLICATION_JSON).content(body(50, 53)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        mvc.perform(post(location + "/cancel").header("Authorization", manager()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(post(RENTALS).header("Authorization", manager()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(50, 53)))
                .andExpect(status().isCreated());
    }

    @Test
    void aCustomerCanNotCancelSomebodyElsesBooking() throws Exception {
        String location = mvc.perform(post(RENTALS).header("Authorization", manager())
                        .contentType(MediaType.APPLICATION_JSON).content(body(60, 62)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        mvc.perform(post(location + "/cancel").header("Authorization", customer()))
                .andExpect(status().isNotFound());
        mvc.perform(get(location).header("Authorization", manager()))
                .andExpect(jsonPath("$.status").value("REQUESTED"));
    }

    @Test
    void startInThePastIs400() throws Exception {
        mvc.perform(post(RENTALS).header("Authorization", customer()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(-3, 2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("start date can not be in the past"));
    }

    @Test
    void aHiddenCarIsNotListedNorBookable() throws Exception {
        mvc.perform(patch(CARS + "/" + rioId + "/active").header("Authorization", manager())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(get(CARS).param("carClass", "ECONOMY"))
                .andExpect(jsonPath("$[?(@.id=='" + rioId + "')]").isEmpty());
        mvc.perform(post(RENTALS).header("Authorization", customer()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(70, 72)))
                .andExpect(status().isNotFound());
    }

    @Test
    void aManagerAddsACar() throws Exception {
        String locationId = jdbc.queryForObject("SELECT id::text FROM location WHERE name = 'Almaty Center'",
                String.class);
        String json = ("{\"brand\":\"ItBrand\",\"model\":\"One\",\"year\":2025,\"carClass\":\"ECONOMY\","
                + "\"transmission\":\"MANUAL\",\"fuel\":\"PETROL\",\"seats\":4,\"pricePerDay\":9000,"
                + "\"description\":\"Test car\",\"locationId\":\"%s\"}").formatted(locationId);
        String created = mvc.perform(post(CARS).header("Authorization", manager())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.photo").value("/img/cars/placeholder.svg"))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(created, "$.id");
        mvc.perform(get(CARS + "/" + id)).andExpect(status().isOk());
        mvc.perform(post(CARS).header("Authorization", customer()).contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isForbidden());
    }

    @Test
    void locationsCarryTheCarCounts() throws Exception {
        mvc.perform(get("/api/v1/locations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[?(@.name=='Almaty Center')].cars").value(4));
    }
}

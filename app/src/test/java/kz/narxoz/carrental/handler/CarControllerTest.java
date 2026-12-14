package kz.narxoz.carrental.handler;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import kz.narxoz.carrental.config.Application;
import kz.narxoz.carrental.config.CatalogService;
import kz.narxoz.carrental.config.SecurityConfig;
import kz.narxoz.carrental.domain.Car;
import kz.narxoz.carrental.domain.CarClass;
import kz.narxoz.carrental.domain.CarNotFound;
import kz.narxoz.carrental.domain.CarSearch;
import kz.narxoz.carrental.domain.Fuel;
import kz.narxoz.carrental.domain.Location;
import kz.narxoz.carrental.domain.PriceQuote;
import kz.narxoz.carrental.domain.Transmission;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({CarController.class, LocationController.class})
@ContextConfiguration(classes = Application.class)
@Import({SecurityConfig.class, CorrelationFilter.class})
class CarControllerTest {

    private static final String CARS = "/api/v1/cars";
    private static final UUID ID = UUID.randomUUID();

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private CatalogService catalog;
    @MockitoBean
    private JwtDecoder jwtDecoder;

    private static Car car() {
        return new Car(ID, "Toyota", "Camry", 2023, CarClass.COMFORT, Transmission.AUTOMATIC, Fuel.PETROL, 5,
                new BigDecimal("28000"), "/img/cars/toyota-camry.svg", "Quiet sedan", UUID.randomUUID(), "Almaty",
                "Almaty Center", true);
    }

    @Test
    void searchReturnsTheCatalogWithoutAToken() throws Exception {
        when(catalog.search(any(CarSearch.class))).thenReturn(List.of(car()));
        mvc.perform(get(CARS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Toyota Camry"))
                .andExpect(jsonPath("$[0].carClass").value("COMFORT"))
                .andExpect(jsonPath("$[0].city").value("Almaty"))
                .andExpect(jsonPath("$[0].pricePerDay").value(28000));
    }

    @Test
    void filtersReachTheService() throws Exception {
        when(catalog.search(any(CarSearch.class))).thenReturn(List.of());
        mvc.perform(get(CARS).param("city", "Astana").param("carClass", "SUV").param("transmission", "AUTOMATIC")
                        .param("fuel", "HYBRID").param("maxPrice", "50000").param("minSeats", "5")
                        .param("start", "2027-03-10").param("end", "2027-03-13").param("sort", "price_desc"))
                .andExpect(status().isOk());
        ArgumentCaptor<CarSearch> search = ArgumentCaptor.forClass(CarSearch.class);
        verify(catalog).search(search.capture());
        org.junit.jupiter.api.Assertions.assertEquals("Astana", search.getValue().city());
        org.junit.jupiter.api.Assertions.assertEquals(CarClass.SUV, search.getValue().carClass());
        org.junit.jupiter.api.Assertions.assertEquals(Fuel.HYBRID, search.getValue().fuel());
        org.junit.jupiter.api.Assertions.assertEquals(new BigDecimal("50000"), search.getValue().maxPrice());
        org.junit.jupiter.api.Assertions.assertEquals(3, search.getValue().period().days());
        org.junit.jupiter.api.Assertions.assertEquals("price_desc", search.getValue().sort());
    }

    @Test
    void unknownClassIs400() throws Exception {
        mvc.perform(get(CARS).param("carClass", "SPACESHIP"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION"));
        verifyNoInteractions(catalog);
    }

    @Test
    void onlyOneDateIs400() throws Exception {
        mvc.perform(get(CARS).param("start", "2027-03-10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("start and end dates are required"));
        verifyNoInteractions(catalog);
    }

    @Test
    void getByIdAndUnknownId() throws Exception {
        when(catalog.get(ID)).thenReturn(car());
        UUID missing = UUID.randomUUID();
        when(catalog.get(missing)).thenThrow(new CarNotFound(missing.toString()));
        mvc.perform(get(CARS + "/" + ID)).andExpect(status().isOk()).andExpect(jsonPath("$.model").value("Camry"));
        mvc.perform(get(CARS + "/" + missing))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void quoteShowsTheDiscountAndTheTotal() throws Exception {
        PriceQuote quote = new PriceQuote(3, new BigDecimal("84000"), 5, new BigDecimal("4200"),
                new BigDecimal("7500"), new BigDecimal("87300"));
        when(catalog.quote(eq(ID), any(), eq(true), eq(true))).thenReturn(new CatalogService.Quoted(car(), quote));
        mvc.perform(get(CARS + "/" + ID + "/quote").param("start", "2027-03-10").param("end", "2027-03-13")
                        .param("childSeat", "true").param("gps", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days").value(3))
                .andExpect(jsonPath("$.discountPercent").value(5))
                .andExpect(jsonPath("$.total").value(87300))
                .andExpect(jsonPath("$.currency").value("KZT"));
    }

    @Test
    void quoteWithEndBeforeStartIs400() throws Exception {
        mvc.perform(get(CARS + "/" + ID + "/quote").param("start", "2027-03-13").param("end", "2027-03-10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("end date must be after start date"));
        verifyNoInteractions(catalog);
    }

    @Test
    void locationsAreListedWithCoordinates() throws Exception {
        when(catalog.locations()).thenReturn(List.of(
                new Location(UUID.randomUUID(), "Almaty", "Almaty Center", "Dostyk Ave 120", 43.2389, 76.945, 4)));
        mvc.perform(get("/api/v1/locations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].city").value("Almaty"))
                .andExpect(jsonPath("$[0].lat").value(43.2389))
                .andExpect(jsonPath("$[0].cars").value(4));
    }

    @Test
    void creatingACarWithOneSeatIs400() throws Exception {
        String body = "{\"brand\":\"Kia\",\"model\":\"K5\",\"year\":2024,\"carClass\":\"COMFORT\","
                + "\"transmission\":\"AUTOMATIC\",\"fuel\":\"PETROL\",\"seats\":1,\"pricePerDay\":26000,"
                + "\"description\":\"Fresh\",\"locationId\":\"" + UUID.randomUUID() + "\"}";
        mvc.perform(post(CARS)
                        .with(jwt().jwt(j -> j.subject("manager")).authorities(new SimpleGrantedAuthority("ROLE_MANAGER")))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("seats must be at least 2"));
        verifyNoInteractions(catalog);
    }
}

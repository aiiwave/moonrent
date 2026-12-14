package kz.narxoz.carrental.handler;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import kz.narxoz.carrental.config.Application;
import kz.narxoz.carrental.config.RentalQueryService;
import kz.narxoz.carrental.config.RentalRegistrationService;
import kz.narxoz.carrental.config.RentalStatusService;
import kz.narxoz.carrental.config.SecurityConfig;
import kz.narxoz.carrental.domain.CarBooking;
import kz.narxoz.carrental.domain.CarNotFound;
import kz.narxoz.carrental.domain.CarUnavailable;
import kz.narxoz.carrental.domain.DuplicateRental;
import kz.narxoz.carrental.domain.InvalidTransition;
import kz.narxoz.carrental.domain.Rental;
import kz.narxoz.carrental.domain.RentalId;
import kz.narxoz.carrental.domain.RentalNotFound;
import kz.narxoz.carrental.domain.RentalStatus;
import kz.narxoz.carrental.domain.RentalView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(RentalController.class)
@ContextConfiguration(classes = Application.class)
@Import({SecurityConfig.class, CorrelationFilter.class})
class RentalControllerTest {

    private static final String BASE = "/api/v1/rental-requests";
    private static final UUID CAR = UUID.randomUUID();
    private static final LocalDate START = LocalDate.of(2027, 3, 10);

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private RentalRegistrationService registration;
    @MockitoBean
    private RentalQueryService query;
    @MockitoBean
    private RentalStatusService statusService;
    @MockitoBean
    private JwtDecoder jwtDecoder;

    private static RequestPostProcessor manager() {
        return jwt().jwt(j -> j.subject("manager")).authorities(new SimpleGrantedAuthority("ROLE_MANAGER"));
    }

    private static RequestPostProcessor customer() {
        return jwt().jwt(j -> j.subject("user")).authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }

    private static String json(String key, String car, String start, String end) {
        StringBuilder body = new StringBuilder("{");
        if (key != null) {
            body.append("\"businessKey\":\"").append(key).append("\",");
        }
        if (car != null) {
            body.append("\"carId\":\"").append(car).append("\",");
        }
        if (start != null) {
            body.append("\"startDate\":\"").append(start).append("\",");
        }
        if (end != null) {
            body.append("\"endDate\":\"").append(end).append("\",");
        }
        body.append("\"childSeat\":true}");
        return body.toString();
    }

    private static String valid(String key) {
        return json(key, CAR.toString(), START.toString(), START.plusDays(3).toString());
    }

    private static RentalView view(UUID id, String key, RentalStatus status, String customer) {
        return new RentalView(id, key, status, "Toyota Camry, 3 days", customer, null, CAR, "Toyota Camry",
                "/img/cars/toyota-camry.svg", "Almaty", START, START.plusDays(3), new BigDecimal("79800"),
                true, false);
    }

    @Test
    void validBodyIs201WithLocationAndThePriceFromTheServer() throws Exception {
        when(registration.book(any(RentalId.class), eq("RR-101"), any(CarBooking.class), eq("manager")))
                .thenReturn(view(UUID.randomUUID(), "RR-101", RentalStatus.REQUESTED, "manager"));
        mvc.perform(post(BASE).with(manager()).contentType(MediaType.APPLICATION_JSON).content(valid("RR-101")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("http://localhost" + BASE + "/")))
                .andExpect(jsonPath("$.businessKey").value("RR-101"))
                .andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.carName").value("Toyota Camry"))
                .andExpect(jsonPath("$.totalPrice").value(79800))
                .andExpect(jsonPath("$.startDate").value("2027-03-10"))
                .andExpect(jsonPath("$.customer").value("manager"));
    }

    @Test
    void theExtrasReachTheService() throws Exception {
        when(registration.book(any(RentalId.class), any(), any(CarBooking.class), eq("user")))
                .thenReturn(view(UUID.randomUUID(), "RR-1001", RentalStatus.REQUESTED, "user"));
        mvc.perform(post(BASE).with(customer()).contentType(MediaType.APPLICATION_JSON).content(valid(null)))
                .andExpect(status().isCreated());
        org.mockito.ArgumentCaptor<CarBooking> booking = org.mockito.ArgumentCaptor.forClass(CarBooking.class);
        verify(registration).book(any(RentalId.class), org.mockito.ArgumentMatchers.isNull(), booking.capture(),
                eq("user"));
        org.junit.jupiter.api.Assertions.assertTrue(booking.getValue().childSeat());
        org.junit.jupiter.api.Assertions.assertFalse(booking.getValue().gps());
        org.junit.jupiter.api.Assertions.assertEquals(3, booking.getValue().period().days());
    }

    @Test
    void missingCarIs400() throws Exception {
        mvc.perform(post(BASE).with(manager()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(null, null, START.toString(), START.plusDays(2).toString())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION"))
                .andExpect(jsonPath("$.message").value("car id must not be null"));
        verifyNoInteractions(registration);
    }

    @Test
    void missingStartDateIs400() throws Exception {
        mvc.perform(post(BASE).with(manager()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(null, CAR.toString(), null, START.toString())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("start date must not be null"));
        verifyNoInteractions(registration);
    }

    @Test
    void endBeforeStartIs400AndServiceIsNotCalled() throws Exception {
        mvc.perform(post(BASE).with(manager()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(null, CAR.toString(), START.toString(), START.minusDays(1).toString())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION"))
                .andExpect(jsonPath("$.message").value("end date must be after start date"));
        verifyNoInteractions(registration);
    }

    @Test
    void businessKeyOver40CharsIs400() throws Exception {
        mvc.perform(post(BASE).with(manager()).contentType(MediaType.APPLICATION_JSON)
                        .content(valid("K".repeat(41))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("business key size must be between 0 and 40"));
    }

    @Test
    void bodyThatIsNotJsonIs400() throws Exception {
        mvc.perform(post(BASE).with(manager()).contentType(MediaType.APPLICATION_JSON).content("not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("body must be JSON"));
    }

    @Test
    void wrongContentTypeIs415() throws Exception {
        mvc.perform(post(BASE).with(manager()).contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED"));
    }

    @Test
    void duplicateBusinessKeyIs409() throws Exception {
        when(registration.book(any(RentalId.class), eq("RR-101"), any(CarBooking.class), any()))
                .thenThrow(new DuplicateRental("RR-101"));
        mvc.perform(post(BASE).with(manager()).contentType(MediaType.APPLICATION_JSON).content(valid("RR-101")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE"));
    }

    @Test
    void aBookedCarIs409CarUnavailable() throws Exception {
        when(registration.book(any(RentalId.class), any(), any(CarBooking.class), any()))
                .thenThrow(new CarUnavailable("this car is already booked for the selected dates"));
        mvc.perform(post(BASE).with(customer()).contentType(MediaType.APPLICATION_JSON).content(valid(null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CAR_UNAVAILABLE"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());
    }

    @Test
    void unknownCarIs404() throws Exception {
        when(registration.book(any(RentalId.class), any(), any(CarBooking.class), any()))
                .thenThrow(new CarNotFound(CAR.toString()));
        mvc.perform(post(BASE).with(customer()).contentType(MediaType.APPLICATION_JSON).content(valid(null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void aCustomerListsWithStaffFalseAndAManagerWithStaffTrue() throws Exception {
        UUID id = UUID.randomUUID();
        when(query.list("user", false)).thenReturn(List.of(view(id, "RR-1", RentalStatus.REQUESTED, "user")));
        when(query.list("manager", true)).thenReturn(List.of(
                view(id, "RR-1", RentalStatus.REQUESTED, "user"),
                view(UUID.randomUUID(), "RR-2", RentalStatus.APPROVED, "someone")));
        mvc.perform(get(BASE).with(customer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].customer").value("user"));
        mvc.perform(get(BASE).with(manager()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void getReturns200() throws Exception {
        UUID id = UUID.randomUUID();
        when(query.getFor(id, "manager", true)).thenReturn(view(id, "RR-101", RentalStatus.APPROVED, "user"));
        mvc.perform(get(BASE + "/" + id).with(manager()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void somebodyElsesRequestIs404ForACustomer() throws Exception {
        UUID id = UUID.randomUUID();
        when(query.getFor(id, "user", false)).thenThrow(new RentalNotFound(id.toString()));
        mvc.perform(get(BASE + "/" + id).with(customer()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        verify(query).getFor(id, "user", false);
    }

    @Test
    void businessKeyInPathIs400NotUuid() throws Exception {
        mvc.perform(get(BASE + "/RR-101").with(manager()).header("X-Correlation-Id", "abc-123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("id must be a UUID"))
                .andExpect(jsonPath("$.correlationId").value("abc-123"));
    }

    @Test
    void unmappedBugIs500WithoutDetails() throws Exception {
        UUID id = UUID.randomUUID();
        when(query.getFor(id, "manager", true)).thenThrow(new IllegalStateException("secret internals"));
        mvc.perform(get(BASE + "/" + id).with(manager()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL"))
                .andExpect(jsonPath("$.message").value("unexpected error"));
    }

    @Test
    void managerRejectsAndHandsOver() throws Exception {
        UUID id = UUID.randomUUID();
        when(statusService.reject(id, "manager")).thenReturn(new Rental(id, "RR-1", RentalStatus.REJECTED, "x"));
        when(statusService.handOver(id, "manager")).thenReturn(new Rental(id, "RR-1", RentalStatus.RENTED, "x"));
        mvc.perform(post(BASE + "/" + id + "/reject").with(manager()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
        mvc.perform(post(BASE + "/" + id + "/rent").with(manager()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RENTED"));
    }

    @Test
    void aCustomerCancelsOwnAndAManagerAny() throws Exception {
        UUID id = UUID.randomUUID();
        when(statusService.cancel(id, "user", false)).thenReturn(new Rental(id, "RR-1", RentalStatus.CANCELLED, "x"));
        when(statusService.cancel(id, "manager", true)).thenReturn(new Rental(id, "RR-1", RentalStatus.CANCELLED, "x"));
        mvc.perform(post(BASE + "/" + id + "/cancel").with(customer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(post(BASE + "/" + id + "/cancel").with(manager()))
                .andExpect(status().isOk());
    }

    @Test
    void cancellingAFinalRequestIs409() throws Exception {
        UUID id = UUID.randomUUID();
        doThrow(new InvalidTransition("RENTED is final, can not move to CANCELLED"))
                .when(statusService).cancel(id, "user", false);
        mvc.perform(post(BASE + "/" + id + "/cancel").with(customer()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
    }
}

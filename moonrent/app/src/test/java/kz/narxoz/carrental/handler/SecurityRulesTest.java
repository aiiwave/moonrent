package kz.narxoz.carrental.handler;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import kz.narxoz.carrental.config.Application;
import kz.narxoz.carrental.config.CatalogService;
import kz.narxoz.carrental.config.RentalQueryService;
import kz.narxoz.carrental.config.RentalRegistrationService;
import kz.narxoz.carrental.config.RentalStatusService;
import kz.narxoz.carrental.config.SecurityConfig;
import kz.narxoz.carrental.config.UserService;
import kz.narxoz.carrental.domain.AccountStatus;
import kz.narxoz.carrental.domain.AppUser;
import kz.narxoz.carrental.domain.Car;
import kz.narxoz.carrental.domain.CarBooking;
import kz.narxoz.carrental.domain.CarClass;
import kz.narxoz.carrental.domain.Fuel;
import kz.narxoz.carrental.domain.Transmission;
import kz.narxoz.carrental.domain.RentalId;
import kz.narxoz.carrental.domain.RentalView;
import kz.narxoz.carrental.domain.Rental;
import kz.narxoz.carrental.domain.RentalStatus;
import kz.narxoz.carrental.domain.Role;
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

@WebMvcTest({RentalController.class, MeController.class, UserController.class, CarController.class,
        LocationController.class})
@ContextConfiguration(classes = Application.class)
@Import({SecurityConfig.class, CorrelationFilter.class})
class SecurityRulesTest {

    private static final String BASE = "/api/v1/rental-requests";
    private static final String USERS = "/api/v1/users";
    private static final String CARS = "/api/v1/cars";
    private static final java.util.UUID CAR = java.util.UUID.randomUUID();
    private static final String CREATE = "{\"carId\":\"%s\",\"startDate\":\"2027-03-10\",\"endDate\":\"2027-03-13\"}"
            .formatted(CAR);

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private RentalRegistrationService registration;
    @MockitoBean
    private RentalQueryService query;
    @MockitoBean
    private RentalStatusService statusService;
    @MockitoBean
    private UserService userService;
    @MockitoBean
    private CatalogService catalog;
    @MockitoBean
    private JwtDecoder jwtDecoder;

    private static RequestPostProcessor as(String name, String role) {
        return jwt().jwt(j -> j.subject(name)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static RequestPostProcessor customer() {
        return as("user", "USER");
    }

    private static RequestPostProcessor manager() {
        return as("manager", "MANAGER");
    }

    private static RequestPostProcessor admin() {
        return as("admin", "ADMIN");
    }

    private static AppUser someone(Role role) {
        return new AppUser(UUID.randomUUID(), "someone", "s@x.kz", "Some One", null, role,
                AccountStatus.ACTIVE, null);
    }

    private void stubBooking() {
        when(registration.book(any(RentalId.class), any(), any(CarBooking.class), any()))
                .thenReturn(new RentalView(java.util.UUID.randomUUID(), "RR-1", RentalStatus.REQUESTED, "Toyota Camry",
                        "user", null, CAR, "Toyota Camry", "/img/cars/toyota-camry.svg", "Almaty",
                        java.time.LocalDate.of(2027, 3, 10), java.time.LocalDate.of(2027, 3, 13),
                        java.math.BigDecimal.valueOf(79800), false, false));
    }

    @Test
    void noTokenIs401OnApiAndServicesAreNotCalled() throws Exception {
        mvc.perform(get(BASE)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("valid token required"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(CREATE))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(USERS)).andExpect(status().isUnauthorized());
        mvc.perform(get(USERS + "/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
        verifyNoInteractions(registration, query, userService);
    }

    @Test
    void correlationIdIsEchoedOn401() throws Exception {
        mvc.perform(get(BASE).header("X-Correlation-Id", "abc-401"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.correlationId").value("abc-401"));
    }

    @Test
    void onlyAManagerMayApprove() throws Exception {
        String url = BASE + "/" + UUID.randomUUID() + "/approve";
        for (RequestPostProcessor who : List.of(customer(), admin())) {
            mvc.perform(post(url).with(who))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                    .andExpect(jsonPath("$.message").value("not allowed for your role"));
        }
        mvc.perform(post(url)).andExpect(status().isUnauthorized());
        verifyNoInteractions(statusService);
    }

    @Test
    void managerApprovesAndTheActorIsTheTokenName() throws Exception {
        UUID id = UUID.randomUUID();
        when(statusService.approve(id, "manager"))
                .thenReturn(new Rental(id, "RR-1", RentalStatus.APPROVED, "Toyota Camry"));
        mvc.perform(post(BASE + "/" + id + "/approve").with(manager())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actor\":\"someone-else\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        verify(statusService).approve(id, "manager");
    }

    @Test
    void adminOnlyReadsRentalRequests() throws Exception {
        mvc.perform(get(BASE).with(admin())).andExpect(status().isOk());
        mvc.perform(post(BASE).with(admin()).contentType(MediaType.APPLICATION_JSON).content(CREATE))
                .andExpect(status().isForbidden());
        verifyNoInteractions(registration);
    }

    @Test
    void customerAndManagerMayCreate() throws Exception {
        stubBooking();
        for (RequestPostProcessor who : List.of(customer(), manager())) {
            mvc.perform(post(BASE).with(who).contentType(MediaType.APPLICATION_JSON).content(CREATE))
                    .andExpect(status().isCreated());
        }
    }

    @Test
    void userListIsForManagerAndAdminOnly() throws Exception {
        when(userService.list()).thenReturn(List.of(someone(Role.USER)));
        mvc.perform(get(USERS).with(manager())).andExpect(status().isOk());
        mvc.perform(get(USERS).with(admin())).andExpect(status().isOk());
        mvc.perform(get(USERS).with(customer())).andExpect(status().isForbidden());
    }

    @Test
    void everyRoleReadsItsOwnProfile() throws Exception {
        when(userService.profile("user")).thenReturn(someone(Role.USER));
        mvc.perform(get(USERS + "/me").with(customer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void onlyAManagerGrantsRolesAndBlocks() throws Exception {
        UUID id = UUID.randomUUID();
        String role = "{\"role\":\"MANAGER\"}";
        String block = "{\"status\":\"BLOCKED\"}";
        for (RequestPostProcessor who : List.of(customer(), admin())) {
            mvc.perform(patch(USERS + "/" + id + "/role").with(who).contentType(MediaType.APPLICATION_JSON)
                            .content(role))
                    .andExpect(status().isForbidden());
            mvc.perform(patch(USERS + "/" + id + "/status").with(who).contentType(MediaType.APPLICATION_JSON)
                            .content(block))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(userService);
        when(userService.changeRole("manager", id, Role.MANAGER)).thenReturn(someone(Role.MANAGER));
        mvc.perform(patch(USERS + "/" + id + "/role").with(manager()).contentType(MediaType.APPLICATION_JSON)
                        .content(role))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MANAGER"));
    }

    private static Car car() {
        return new Car(CAR, "Toyota", "Camry", 2023, CarClass.COMFORT, Transmission.AUTOMATIC, Fuel.PETROL, 5,
                java.math.BigDecimal.valueOf(28000), "/img/cars/toyota-camry.svg", "Quiet sedan",
                java.util.UUID.randomUUID(), "Almaty", "Almaty Center", true);
    }

    private static final String NEW_CAR = "{\"brand\":\"Kia\",\"model\":\"K5\",\"year\":2024,\"carClass\":\"COMFORT\","
            + "\"transmission\":\"AUTOMATIC\",\"fuel\":\"PETROL\",\"seats\":5,\"pricePerDay\":26000,"
            + "\"description\":\"Fresh sedan\",\"locationId\":\"%s\"}".formatted(java.util.UUID.randomUUID());

    @Test
    void catalogAndLocationsArePublic() throws Exception {
        when(catalog.search(any())).thenReturn(List.of(car()));
        when(catalog.get(CAR)).thenReturn(car());
        mvc.perform(get(CARS)).andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Toyota Camry"));
        mvc.perform(get(CARS + "/" + CAR)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/locations")).andExpect(status().isOk());
    }

    @Test
    void theWholeFleetIsForManagerAndAdminOnly() throws Exception {
        when(catalog.search(any())).thenReturn(List.of(car()));
        mvc.perform(get(CARS + "/all")).andExpect(status().isUnauthorized());
        mvc.perform(get(CARS + "/all").with(customer())).andExpect(status().isForbidden());
        mvc.perform(get(CARS + "/all").with(manager())).andExpect(status().isOk());
        mvc.perform(get(CARS + "/all").with(admin())).andExpect(status().isOk());
    }

    @Test
    void onlyAManagerAddsAndHidesCars() throws Exception {
        when(catalog.create(any(), any(), anyInt(), any(), any(), any(), anyInt(), any(), any(), any(), any()))
                .thenReturn(car());
        when(catalog.setActive(CAR, false)).thenReturn(car());
        mvc.perform(post(CARS).contentType(MediaType.APPLICATION_JSON).content(NEW_CAR))
                .andExpect(status().isUnauthorized());
        for (RequestPostProcessor who : List.of(customer(), admin())) {
            mvc.perform(post(CARS).with(who).contentType(MediaType.APPLICATION_JSON).content(NEW_CAR))
                    .andExpect(status().isForbidden());
            mvc.perform(patch(CARS + "/" + CAR + "/active").with(who).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"active\":false}"))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(post(CARS).with(manager()).contentType(MediaType.APPLICATION_JSON).content(NEW_CAR))
                .andExpect(status().isCreated());
        mvc.perform(patch(CARS + "/" + CAR + "/active").with(manager()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk());
    }

    @Test
    void rejectAndHandOverAreManagerOnly() throws Exception {
        String id = UUID.randomUUID().toString();
        for (String verb : List.of("reject", "rent")) {
            for (RequestPostProcessor who : List.of(customer(), admin())) {
                mvc.perform(post(BASE + "/" + id + "/" + verb).with(who)).andExpect(status().isForbidden());
            }
            mvc.perform(post(BASE + "/" + id + "/" + verb)).andExpect(status().isUnauthorized());
        }
        verifyNoInteractions(statusService);
    }

    @Test
    void cancelIsForCustomersAndManagersNotForAdmin() throws Exception {
        UUID id = UUID.randomUUID();
        when(statusService.cancel(any(), any(), anyBoolean()))
                .thenReturn(new Rental(id, "RR-1", RentalStatus.CANCELLED, "Toyota Camry"));
        mvc.perform(post(BASE + "/" + id + "/cancel").with(admin())).andExpect(status().isForbidden());
        mvc.perform(post(BASE + "/" + id + "/cancel")).andExpect(status().isUnauthorized());
        mvc.perform(post(BASE + "/" + id + "/cancel").with(customer())).andExpect(status().isOk());
        mvc.perform(post(BASE + "/" + id + "/cancel").with(manager())).andExpect(status().isOk());
    }

    @Test
    void everyRoleMayEditItsOwnProfileButAnonymousMayNot() throws Exception {
        when(userService.updateProfile(any(), any(), any())).thenReturn(someone(Role.USER));
        String body = "{\"fullName\":\"Aigerim Sarsen\",\"phone\":\"+7 701 000 00 00\"}";
        mvc.perform(patch(USERS + "/me").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        for (RequestPostProcessor who : List.of(customer(), manager(), admin())) {
            mvc.perform(patch(USERS + "/me").with(who).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void me() throws Exception {
        mvc.perform(get("/api/me").with(customer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("user"))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_USER"));
    }

    @Test
    void unknownUrlIsDenied() throws Exception {
        mvc.perform(get("/something-else")).andExpect(status().isUnauthorized());
        mvc.perform(get("/something-else").with(manager())).andExpect(status().isForbidden());
    }

    @Test
    void forgedTokenIsRejectedBeforeTheController() throws Exception {
        when(jwtDecoder.decode(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new org.springframework.security.oauth2.jwt.BadJwtException("bad signature"));
        mvc.perform(get(BASE).header("Authorization", "Bearer a.b.c"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        verifyNoInteractions(query);
    }
}

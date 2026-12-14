package kz.narxoz.carrental.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import kz.narxoz.carrental.config.Application;
import kz.narxoz.carrental.config.RentalQueryService;
import kz.narxoz.carrental.config.RentalRegistrationService;
import kz.narxoz.carrental.config.RentalStatusService;
import kz.narxoz.carrental.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(RentalController.class)
@ContextConfiguration(classes = Application.class)
@Import({SecurityConfig.class, CorrelationFilter.class})
class CorrelationFilterTest {

    private static final String BASE = "/api/v1/rental-requests";
    private static final String HEADER = "X-Correlation-Id";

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

    private static RequestPostProcessor customer() {
        return jwt().jwt(j -> j.subject("user")).authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }

    private static String bodyId(MvcResult result) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.correlationId");
    }

    @Test
    void cleanHeaderIsEchoedInHeaderAndBody() throws Exception {
        MvcResult result = mvc.perform(get(BASE + "/RR-101").with(customer()).header(HEADER, "car-4421"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.correlationId").value("car-4421"))
                .andReturn();
        assertEquals("car-4421", result.getResponse().getHeader(HEADER));
    }

    @Test
    void missingHeaderIsReplacedByOneUuidUsedEverywhere() throws Exception {
        MvcResult result = mvc.perform(get(BASE + "/RR-101").with(customer()))
                .andExpect(status().isBadRequest())
                .andReturn();
        String header = result.getResponse().getHeader(HEADER);
        assertNotNull(header);
        UUID.fromString(header);
        assertEquals(header, bodyId(result));
    }

    @Test
    void headerOf65CharsIsReplacedAndBodyMatchesHeader() throws Exception {
        String tooLong = "x".repeat(65);
        MvcResult result = mvc.perform(get(BASE + "/RR-101").with(customer()).header(HEADER, tooLong))
                .andExpect(status().isBadRequest())
                .andReturn();
        String header = result.getResponse().getHeader(HEADER);
        assertNotEquals(tooLong, header);
        assertEquals(header, bodyId(result));
    }

    @Test
    void headerWithASpaceIsReplaced() throws Exception {
        MvcResult result = mvc.perform(get(BASE + "/RR-101").with(customer()).header(HEADER, "has space"))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertNotEquals("has space", result.getResponse().getHeader(HEADER));
        assertEquals(result.getResponse().getHeader(HEADER), bodyId(result));
    }

    @Test
    void blankHeaderIsReplaced() throws Exception {
        MvcResult result = mvc.perform(get(BASE + "/RR-101").with(customer()).header(HEADER, "   "))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertEquals(result.getResponse().getHeader(HEADER), bodyId(result));
    }

    @Test
    void the401UsesTheIdTheFilterChose() throws Exception {
        MvcResult result = mvc.perform(get(BASE + "/" + UUID.randomUUID()).header(HEADER, "car-401"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.correlationId").value("car-401"))
                .andReturn();
        assertEquals("car-401", result.getResponse().getHeader(HEADER));
    }

    @Test
    void the401WithoutAHeaderMintsExactlyOneId() throws Exception {
        MvcResult result = mvc.perform(get(BASE + "/" + UUID.randomUUID()))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertEquals(result.getResponse().getHeader(HEADER), bodyId(result));
    }

    @Test
    void the403UsesTheIdTheFilterChose() throws Exception {
        MvcResult result = mvc.perform(post(BASE + "/" + UUID.randomUUID() + "/approve")
                        .with(customer()).header(HEADER, "car-403"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.correlationId").value("car-403"))
                .andReturn();
        assertEquals("car-403", result.getResponse().getHeader(HEADER));
    }
}

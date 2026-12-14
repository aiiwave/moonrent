package kz.narxoz.carrental.handler;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import kz.narxoz.carrental.config.Application;
import kz.narxoz.carrental.config.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(classes = Application.class)
@AutoConfigureMockMvc
class ActuatorTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TokenService tokens;

    @Test
    void healthIsUp() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void infoCarriesTheProductName() throws Exception {
        mvc.perform(get("/actuator/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app.name").value("MoonRent"));
    }

    @Test
    void notExposedEndpointsAre404() throws Exception {
        mvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/beans")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/heapdump")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/metrics")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/shutdown")).andExpect(status().isNotFound());
    }

    @Test
    void notExposedEndpointsStayClosedEvenWithAToken() throws Exception {
        String token = "Bearer " + tokens.issue("manager", List.of("MANAGER")).value();
        mvc.perform(get("/actuator/env").header("Authorization", token)).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/heapdump").header("Authorization", token)).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/metrics").header("Authorization", token)).andExpect(status().isNotFound());
    }
}

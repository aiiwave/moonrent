package kz.narxoz.carrental.handler;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import kz.narxoz.carrental.config.Application;
import kz.narxoz.carrental.config.IssuedToken;
import kz.narxoz.carrental.config.SecurityConfig;
import kz.narxoz.carrental.config.TokenService;
import kz.narxoz.carrental.config.UserService;
import kz.narxoz.carrental.domain.AccountStatus;
import kz.narxoz.carrental.domain.AppUser;
import kz.narxoz.carrental.domain.DuplicateUser;
import kz.narxoz.carrental.domain.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@ContextConfiguration(classes = Application.class)
@Import({SecurityConfig.class, CorrelationFilter.class})
class AuthControllerTest {

    private static final String LOGIN = "/api/v1/auth/login";
    private static final String REGISTER = "/api/v1/auth/register";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private AuthenticationManager authenticationManager;
    @MockitoBean
    private TokenService tokens;
    @MockitoBean
    private UserService users;
    @MockitoBean
    private JwtDecoder jwtDecoder;

    private static String login(String user, String password) {
        return "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(user, password);
    }

    private static String signUp(String username, String email, String password) {
        return ("{\"username\":\"%s\",\"email\":\"%s\",\"password\":\"%s\",\"fullName\":\"Aigerim S\"}")
                .formatted(username, email, password);
    }

    @Test
    void goodLoginIs200WithABearerToken() throws Exception {
        var checked = UsernamePasswordAuthenticationToken.authenticated(
                "user", null, AuthorityUtils.createAuthorityList("ROLE_USER"));
        when(authenticationManager.authenticate(any())).thenReturn(checked);
        when(tokens.issue(checked)).thenReturn(new IssuedToken("t.o.k", 900));
        mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(login("user", "user-dev")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("t.o.k"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void badCredentialsAreOneAnonymous401() throws Exception {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("x"));
        mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(login("user", "wrong")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("bad username or password"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());
    }

    @Test
    void aBlockedAccountGetsTheSame401() throws Exception {
        when(authenticationManager.authenticate(any())).thenThrow(new DisabledException("blocked"));
        mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(login("blocked", "whatever1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("bad username or password"));
    }

    @Test
    void blankUsernameIs400() throws Exception {
        mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(login(" ", "user-dev")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION"))
                .andExpect(jsonPath("$.message").value("username must not be blank"));
        verifyNoInteractions(authenticationManager);
    }

    @Test
    void registerIs201AndNeverEchoesThePassword() throws Exception {
        AppUser created = new AppUser(UUID.randomUUID(), "aigerim", "a@x.kz", "Aigerim S", null,
                Role.USER, AccountStatus.ACTIVE, null);
        when(users.register(eq("aigerim"), eq("a@x.kz"), eq("s3cret-pass"), eq("Aigerim S"), any()))
                .thenReturn(created);
        mvc.perform(post(REGISTER).contentType(MediaType.APPLICATION_JSON)
                        .content(signUp("aigerim", "a@x.kz", "s3cret-pass")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("aigerim"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        verify(users).register(eq("aigerim"), eq("a@x.kz"), eq("s3cret-pass"), eq("Aigerim S"), any());
    }

    @Test
    void shortPasswordIs400() throws Exception {
        mvc.perform(post(REGISTER).contentType(MediaType.APPLICATION_JSON)
                        .content(signUp("aigerim", "a@x.kz", "short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION"))
                .andExpect(jsonPath("$.message").value("password size must be between 8 and 72"));
        verifyNoInteractions(users);
    }

    @Test
    void badEmailIs400() throws Exception {
        mvc.perform(post(REGISTER).contentType(MediaType.APPLICATION_JSON)
                        .content(signUp("aigerim", "not-an-email", "s3cret-pass")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("email must be a valid email"));
        verifyNoInteractions(users);
    }

    @Test
    void duplicateUserIs409() throws Exception {
        doThrow(new DuplicateUser()).when(users).register(any(), any(), any(), any(), any());
        mvc.perform(post(REGISTER).contentType(MediaType.APPLICATION_JSON)
                        .content(signUp("aigerim", "a@x.kz", "s3cret-pass")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());
    }
}

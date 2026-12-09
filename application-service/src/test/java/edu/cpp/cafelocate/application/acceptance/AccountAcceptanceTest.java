package edu.cpp.cafelocate.application.acceptance;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.application.application.AccountService;
import edu.cpp.cafelocate.application.application.CafeRetrievalService;
import edu.cpp.cafelocate.application.domain.account.User;
import edu.cpp.cafelocate.application.domain.exception.AccountAlreadyExistsException;
import edu.cpp.cafelocate.application.infrastructure.event.CafeEventProducer;
import edu.cpp.cafelocate.application.infrastructure.persistence.UserRepository;
import edu.cpp.cafelocate.application.web.dto.RegistrationRequest;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real Spring MVC, Spring Security and H2; actual cookie/header CSRF flow, no standalone broker. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountAcceptanceTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository repository;
    @Autowired PasswordEncoder encoder;
    @Autowired AccountService accounts;
    @MockitoBean CafeRetrievalService retrieval;
    @MockitoBean CafeEventProducer producer;
    private static final String PASSWORD = "Coffee!123";
    private static final String CONTEXT = HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;
    private static final String CSRF = "XSRF-TOKEN";

    @BeforeEach void cleanDatabase() { repository.deleteAll(); }

    @Test void ac11RegistrationPersistsHashAndAutomaticallySignsIn() throws Exception {
        Cookie token = bootstrap();
        MvcResult result = mvc.perform(accountPost("/api/accounts", token, registration("Jo@Example.Test", "Cafe_User")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.userId").isString())
                .andExpect(jsonPath("$.username").value("cafe_user"))
                .andExpect(jsonPath("$.email").value("jo@example.test"))
                .andExpect(jsonPath("$.password").doesNotExist()).andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(authenticated().withUsername("cafe_user")).andReturn();
        User saved = repository.findByEmail("jo@example.test").orElseThrow();
        assertEquals(saved.getUserId().toString(), mapper.readTree(result.getResponse().getContentAsString()).get("userId").asText());
        assertNotEquals(PASSWORD, saved.getPasswordHash());
        assertTrue(encoder.matches(PASSWORD, saved.getPasswordHash()));
        assertEquals(1, repository.count());
        var session = session(result);
        var context = (SecurityContext) session.getAttribute(CONTEXT);
        assertEquals("cafe_user", context.getAuthentication().getPrincipal());
        assertNull(context.getAuthentication().getCredentials());
        mvc.perform(get("/index.html").session(session))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "name=\"session-username\" content=\"cafe_user\"")));
        assertNotEquals(token.getValue(), rotated(result).getValue());
        verifyNoInteractions(producer);
        when(retrieval.submitSearch(any())).thenReturn(UUID.randomUUID());
        mvc.perform(post("/api/cafes/nearby").session(session).contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\":34.05,\"longitude\":-117.75}"))
                .andExpect(status().isAccepted()).andExpect(authenticated().withUsername("cafe_user"));
    }

    @Test void ac12DuplicateEmailIsCaseInsensitiveAndReturns409() throws Exception {
        register("Jo@Example.Test", "first_user");
        mvc.perform(accountPost("/api/accounts", bootstrap(), registration(" jo@example.test ", "other_user")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_ALREADY_EXISTS"));
        assertEquals(1, repository.count());
    }

    @Test void duplicateUsernameReturnsFieldError() throws Exception {
        register("a@example.test", "Cafe_User");
        mvc.perform(accountPost("/api/accounts", bootstrap(), registration("b@example.test", "CAFE_USER")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("USERNAME_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.fieldErrors.username").isString());
        assertEquals(1, repository.count());
    }

    @Test void ac13MissingOrMalformedAccountInputsDoNotCreateAccount() throws Exception {
        mvc.perform(accountPost("/api/accounts", bootstrap(), "{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_ACCOUNT_INPUT"))
                .andExpect(jsonPath("$.fieldErrors.firstName").isString()).andExpect(jsonPath("$.fieldErrors.password").isString());
        mvc.perform(accountPost("/api/accounts", bootstrap(), "{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_ACCOUNT_INPUT"));
        assertEquals(0, repository.count());
    }

    @Test void loginWorksByEmailAndUsernameAndRotatesExistingSession() throws Exception {
        register("jo@example.test", "cafe_user");
        for (String identifier : new String[]{"JO@EXAMPLE.TEST", "CAFE_USER"}) {
            MockHttpSession old = new MockHttpSession();
            String oldId = old.getId();
            Cookie token = bootstrap();
            var login = accountPost("/api/accounts/login", token, credentials(identifier, PASSWORD)).session(old)
                    .with(request -> { request.setRequestedSessionId(oldId); request.setRequestedSessionIdValid(true); return request; });
            MvcResult result = mvc.perform(login).andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("cafe_user")).andExpect(authenticated().withUsername("cafe_user"))
                    .andExpect(jsonPath("$.passwordHash").doesNotExist()).andReturn();
            assertNotEquals(oldId, session(result).getId());
            assertNotEquals(token.getValue(), rotated(result).getValue());
        }
    }

    @Test void incorrectCredentialsAreIndistinguishableAndMissingFieldsAre400() throws Exception {
        register("jo@example.test", "cafe_user");
        for (String identifier : new String[]{"cafe_user", "unknown"}) {
            mvc.perform(accountPost("/api/accounts/login", bootstrap(), credentials(identifier, "wrong-password")))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                    .andExpect(jsonPath("$.message").value("Incorrect email or username or password."))
                    .andExpect(unauthenticated());
        }
        mvc.perform(accountPost("/api/accounts/login", bootstrap(), "{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_ACCOUNT_INPUT"))
                .andExpect(jsonPath("$.fieldErrors.identifier").isString());
    }

    @Test void logoutInvalidatesSessionAndExpiredSessionLogoutIsIdempotent() throws Exception {
        MvcResult registered = register("jo@example.test", "cafe_user");
        var session = session(registered);
        Cookie token = rotated(registered);
        MvcResult loggedOut = mvc.perform(post("/api/accounts/logout").session(session).cookie(token).header("X-XSRF-TOKEN", token.getValue()))
                .andExpect(status().isNoContent()).andExpect(content().string("")).andExpect(unauthenticated()).andReturn();
        assertTrue(session.isInvalid());
        assertNotEquals(token.getValue(), rotated(loggedOut).getValue());
        Cookie next = rotated(loggedOut);
        // Browser still has a CSRF token but no server session (e.g., expired session).
        mvc.perform(post("/api/accounts/logout").cookie(next).header("X-XSRF-TOKEN", next.getValue()))
                .andExpect(status().isNoContent()).andExpect(unauthenticated());
        assertEquals(1, repository.count());
        when(retrieval.submitSearch(any())).thenReturn(UUID.randomUUID());
        mvc.perform(post("/api/cafes/nearby").contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\":34.05,\"longitude\":-117.75}"))
                .andExpect(status().isAccepted()).andExpect(unauthenticated());
    }

    @Test void accountPostsRequireCsrfButSearchRemainsPublic() throws Exception {
        mvc.perform(post("/api/accounts").contentType(MediaType.APPLICATION_JSON).content(registration("jo@example.test", "cafe_user")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(post("/api/accounts/login").contentType(MediaType.APPLICATION_JSON).content(credentials("cafe_user", PASSWORD)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/accounts/logout")).andExpect(status().isForbidden());
        Cookie token = bootstrap();
        mvc.perform(post("/api/accounts").cookie(token).header("X-XSRF-TOKEN", "wrong")
                .contentType(MediaType.APPLICATION_JSON).content(registration("jo@example.test", "cafe_user")))
                .andExpect(status().isForbidden());
        assertEquals(0, repository.count());
        when(retrieval.submitSearch(any())).thenReturn(UUID.randomUUID());
        mvc.perform(post("/api/cafes/nearby").contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\":34.05,\"longitude\":-117.75}"))
                .andExpect(status().isAccepted()).andExpect(unauthenticated());
    }

    @Test void databaseEnforcesBothUniqueConstraintsIndependently() {
        String hash = encoder.encode(PASSWORD);
        repository.saveAndFlush(new User("A", "B", "a@example.test", "user_a", hash));
        assertThrows(DataIntegrityViolationException.class,
                () -> repository.saveAndFlush(new User("A", "B", "a@example.test", "user_b", hash)));
        assertThrows(DataIntegrityViolationException.class,
                () -> repository.saveAndFlush(new User("A", "B", "b@example.test", "user_a", hash)));
        assertEquals(1, repository.count());
    }

    @Test void concurrentRegistrationsWithSameEmailCannotCreateTwoAccounts() throws Exception {
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            Callable<Boolean> first = racingRegistration("user_a", ready, start);
            Callable<Boolean> second = racingRegistration("user_b", ready, start);
            var a = executor.submit(first); var b = executor.submit(second);
            boolean bothReady = ready.await(5, TimeUnit.SECONDS);
            start.countDown();
            assertTrue(bothReady);
            assertNotEquals(a.get(10, TimeUnit.SECONDS), b.get(10, TimeUnit.SECONDS));
        }
        assertEquals(1, repository.count());
    }

    private Callable<Boolean> racingRegistration(String username, CountDownLatch ready, CountDownLatch start) {
        return () -> {
            ready.countDown();
            if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Start deadline");
            try { accounts.createAccount(new RegistrationRequest("Jo", "Lee", "same@example.test", username, PASSWORD)); return true; }
            catch (AccountAlreadyExistsException ex) { return false; }
        };
    }
    private MvcResult register(String email, String username) throws Exception {
        return mvc.perform(accountPost("/api/accounts", bootstrap(), registration(email, username)))
                .andExpect(status().isCreated()).andReturn();
    }
    private String registration(String email, String username) throws Exception {
        // Construct input JSON explicitly; the password is write-only on the request DTO.
        return mapper.writeValueAsString(Map.of("firstName", "Jo", "lastName", "Lee", "email", email, "username", username, "password", PASSWORD));
    }
    private String credentials(String identifier, String password) throws Exception {
        return mapper.writeValueAsString(Map.of("identifier", identifier, "password", password));
    }
    private Cookie bootstrap() throws Exception {
        // Existing HTML page GET issues a CSRF cookie; no extra API endpoint.
        return rotated(mvc.perform(get("/index.html")).andReturn());
    }
    private Cookie rotated(MvcResult result) {
        Cookie cookie = result.getResponse().getCookie(CSRF);
        assertNotNull(cookie, "CSRF cookie must be issued");
        assertFalse(cookie.getValue().isBlank());
        assertFalse(cookie.isHttpOnly()); // JS reads only this CSRF cookie, never the session cookie.
        return cookie;
    }
    private MockHttpServletRequestBuilder accountPost(String path, Cookie token, String body) {
        return post(path).cookie(token).header("X-XSRF-TOKEN", token.getValue())
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }
    private MockHttpSession session(MvcResult result) {
        var session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session);
        return session;
    }
}

package com.gym.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gym.config.SecurityConfig;
import com.gym.config.TenantInterceptor;
import com.gym.config.WebConfig;
import com.gym.controller.AuthController;
import com.gym.domain.public_.entity.RefreshToken;
import com.gym.domain.public_.entity.User;
import com.gym.enums.Role;
import com.gym.exception.GlobalExceptionHandler;
import com.gym.repository.public_.RefreshTokenRepository;
import com.gym.repository.public_.UserRepository;
import com.gym.service.auth.impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Login, refresh and logout over a real embedded server with the real security filter,
 * JwtUtil and AuthService. Only the repositories are mocked.
 */
@SpringBootTest(classes = AuthTokenFlowTest.App.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"jwt.secret=" + AuthTokenFlowTest.SECRET,
                "jwt.access-token-expiration=60000",
                "jwt.refresh-token-expiration=3600000"})
class AuthTokenFlowTest {

    static final String SECRET = "auth-flow-test-secret-key-auth-flow-test-secret-key";
    private static final String EMAIL = "admin@gym.test";

    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = {DataSourceAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class, FlywayAutoConfiguration.class})
    @Import({AuthController.class, AuthServiceImpl.class, GlobalExceptionHandler.class, SecurityConfig.class,
            WebConfig.class, TenantInterceptor.class, JwtAuthenticationEntryPoint.class,
            JwtAuthenticationFilter.class, JwtUtil.class, CustomUserDetailsService.class})
    static class App {
    }

    @LocalServerPort
    private int port;
    @Autowired
    private JwtUtil jwtUtil;

    @MockBean
    private UserRepository userRepository;
    @MockBean
    private RefreshTokenRepository refreshTokenRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, RefreshToken> storedTokens = new HashMap<>();
    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setEmail(EMAIL);
        user.setPassword("unused");
        user.setRole(Role.ADMIN);
        user.setTenant("gym_test");
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(refreshTokenRepository.findByToken(any()))
                .thenAnswer(call -> Optional.ofNullable(storedTokens.get(call.<String>getArgument(0))));
        when(refreshTokenRepository.save(any())).thenAnswer(call -> {
            RefreshToken token = call.getArgument(0);
            storedTokens.put(token.getToken(), token);
            return token;
        });
    }

    @Test
    void accessTokenAuthenticates() throws Exception {
        assertEquals(200, me(accessToken()).statusCode());
    }

    @Test
    void accessTokenOfADisabledUserIsRejected() throws Exception {
        String access = accessToken();
        user.setEnabled(false);

        assertEquals(401, me(access).statusCode());
    }

    @Test
    void refreshTokenIsRejectedAsBearer() throws Exception {
        assertEquals(401, me(storedRefreshToken()).statusCode());
    }

    @Test
    void accessTokenIsRejectedByRefreshEvenIfStored() throws Exception {
        String access = accessToken();
        store(access);

        assertEquals(401, post("refresh", access, null).statusCode());
        assertEquals(false, storedTokens.get(access).getRevoked());
    }

    @ParameterizedTest
    @ValueSource(strings = {"none", "expired"})
    void refreshWorksWithoutAValidAccessToken(String bearer) throws Exception {
        String refresh = storedRefreshToken();

        HttpResponse<String> response = post("refresh", refresh, bearer(bearer));

        assertEquals(200, response.statusCode());
        JsonNode body = objectMapper.readTree(response.body());
        assertEquals(200, me(body.get("accessToken").asText()).statusCode());
        assertTrue(storedTokens.get(refresh).getRevoked());
        assertEquals(200, post("refresh", body.get("refreshToken").asText(), null).statusCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {"none", "expired"})
    void logoutWorksWithoutAValidAccessToken(String bearer) throws Exception {
        String refresh = storedRefreshToken();

        assertEquals(200, post("logout", refresh, bearer(bearer)).statusCode());
        assertTrue(storedTokens.get(refresh).getRevoked());
        assertEquals(401, post("refresh", refresh, null).statusCode());
    }

    @Test
    void usedRefreshTokenIsRejected() throws Exception {
        String refresh = storedRefreshToken();

        assertEquals(200, post("refresh", refresh, null).statusCode());
        assertEquals(401, post("refresh", refresh, null).statusCode());
    }

    @Test
    void refreshOfADisabledUserIsRejected() throws Exception {
        String refresh = storedRefreshToken();
        user.setEnabled(false);

        assertEquals(401, post("refresh", refresh, null).statusCode());
    }

    @Test
    void expiredRefreshTokenIsRejected() throws Exception {
        String refresh = storedRefreshToken();
        storedTokens.get(refresh).setExpiryDate(LocalDateTime.now().minusMinutes(1));

        assertEquals(401, post("refresh", refresh, null).statusCode());
    }

    @Test
    void refreshTokenMissingFromTheDatabaseIsRejected() throws Exception {
        assertEquals(401, post("refresh", jwtUtil.generateRefreshToken(EMAIL), null).statusCode());
    }

    @Test
    void refreshTokenSignedWithAnotherKeyIsRejected() throws Exception {
        String forged = new JwtUtil("another-test-secret-key-another-test-secret-key", 60000L, 60000L)
                .generateRefreshToken(EMAIL);
        store(forged);

        assertEquals(401, post("refresh", forged, null).statusCode());
    }

    private String accessToken() {
        return jwtUtil.generateAccessToken(EMAIL, "ADMIN", "gym_test");
    }

    private String bearer(String kind) {
        return kind.equals("none") ? null
                : new JwtUtil(SECRET, -1000L, -1000L).generateAccessToken(EMAIL, "ADMIN", "gym_test");
    }

    private String storedRefreshToken() {
        String token = jwtUtil.generateRefreshToken(EMAIL);
        store(token);
        return token;
    }

    private void store(String value) {
        RefreshToken token = new RefreshToken();
        token.setToken(value);
        token.setUser(user);
        token.setExpiryDate(LocalDateTime.now().plusDays(7));
        token.setRevoked(false);
        storedTokens.put(value, token);
    }

    private HttpResponse<String> me(String bearer) throws Exception {
        return send(request("me", bearer).GET());
    }

    private HttpResponse<String> post(String path, String refreshToken, String bearer) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("refreshToken", refreshToken));
        return send(request(path, bearer)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)));
    }

    private HttpRequest.Builder request(String path, String bearer) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + "/api/auth/" + path));
        return bearer == null ? builder : builder.header("Authorization", "Bearer " + bearer);
    }

    private HttpResponse<String> send(HttpRequest.Builder builder) throws Exception {
        return HttpClient.newHttpClient().send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}

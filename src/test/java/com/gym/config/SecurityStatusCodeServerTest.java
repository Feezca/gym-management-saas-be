package com.gym.config;

import com.gym.controller.MemberController;
import com.gym.domain.public_.entity.User;
import com.gym.enums.Role;
import com.gym.exception.GlobalExceptionHandler;
import com.gym.security.JwtAuthenticationEntryPoint;
import com.gym.security.JwtAuthenticationFilter;
import com.gym.security.JwtUtil;
import com.gym.security.UserPrincipal;
import com.gym.service.tenant.MemberService;
import com.gym.service.tenant.RoutineService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Status codes over a real embedded server, without a database. MockMvc cannot check these
 * because it does not perform the internal forward to /error.
 */
@SpringBootTest(classes = SecurityStatusCodeServerTest.App.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SecurityStatusCodeServerTest {

    // Not a @SpringBootApplication: only the web and security beans listed here are loaded.
    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = {DataSourceAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class, FlywayAutoConfiguration.class})
    @Import({MemberController.class, GlobalExceptionHandler.class, SecurityConfig.class, WebConfig.class,
            TenantInterceptor.class, JwtAuthenticationEntryPoint.class, JwtAuthenticationFilter.class})
    static class App {
    }

    @LocalServerPort
    private int port;

    @MockBean
    private MemberService memberService;
    @MockBean
    private RoutineService routineService;
    @MockBean
    private JwtUtil jwtUtil;
    @MockBean
    private UserDetailsService userDetailsService;

    @ParameterizedTest(name = "{1} on {0} returns {2}")
    @CsvSource({
            "/api/member/statistics, ADMIN,      200",
            // Denied by @PreAuthorize
            "/api/member/statistics, TRAINER,    403",
            // Denied by the URL rules in SecurityConfig
            "/api/member/statistics, SUPERADMIN, 403",
            "/api/payment/any,       MEMBER,     403",
            "/api/super-admin/any,   ADMIN,      403"
    })
    void shouldReturnTheExpectedStatus(String path, Role role, int expected) throws Exception {
        User user = new User();
        user.setEmail("user@gym.test");
        user.setPassword("unused");
        user.setRole(role);
        if (role != Role.SUPERADMIN) {
            user.setTenant("gym_test");
        }
        authenticate(user);

        assertEquals(expected, status(request(path).header("Authorization", "Bearer token")));
    }

    @ParameterizedTest(name = "{1} without a gym on {0} returns 403")
    @CsvSource({
            "/api/member/statistics, ADMIN",
            "/api/member/recent,     TRAINER"
    })
    void shouldRejectTenantOperationsWithoutATenant(String path, Role role) throws Exception {
        User user = new User();
        user.setEmail("user@gym.test");
        user.setPassword("unused");
        user.setRole(role);
        authenticate(user);

        assertEquals(403, status(request(path).header("Authorization", "Bearer token")));
        verifyNoInteractions(memberService, routineService);
    }

    private void authenticate(User user) {
        when(jwtUtil.extractEmail("token")).thenReturn(user.getEmail());
        when(jwtUtil.isTokenValid("token", user.getEmail())).thenReturn(true);
        when(userDetailsService.loadUserByUsername(user.getEmail())).thenReturn(new UserPrincipal(user));
    }

    @ParameterizedTest
    @CsvSource({"/api/member/statistics", "/api/payment/any", "/error"})
    void shouldReturn401WithoutToken(String path) throws Exception {
        assertEquals(401, status(request(path)));
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private int status(HttpRequest.Builder request) throws Exception {
        return HttpClient.newHttpClient()
                .send(request.build(), HttpResponse.BodyHandlers.discarding())
                .statusCode();
    }
}

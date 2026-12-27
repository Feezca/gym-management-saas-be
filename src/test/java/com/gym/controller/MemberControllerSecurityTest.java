package com.gym.controller;

import com.gym.config.SecurityConfig;
import com.gym.config.TenantInterceptor;
import com.gym.security.JwtAuthenticationEntryPoint;
import com.gym.security.JwtAuthenticationFilter;
import com.gym.security.JwtUtil;
import com.gym.service.tenant.MemberService;
import com.gym.service.tenant.RoutineService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@WebMvcTest(MemberController.class)
@Import({SecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtAuthenticationFilter.class,
        TenantInterceptor.class})
class MemberControllerSecurityTest {

    private static final Set<String> ADMIN_ONLY = Set.of("ADMIN");
    private static final Set<String> STAFF = Set.of("ADMIN", "TRAINER");
    private static final List<String> ROLES = List.of("ADMIN", "TRAINER", "MEMBER", "SUPERADMIN");

    private static final String BODY = """
            {"id": 1, "name": "Ana", "email": "ana@gym.test", "joinDate": "2026-01-01",
             "status": "ACTIVE", "trainerId": 1}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MemberService memberService;
    @MockBean
    private RoutineService routineService;
    @MockBean
    private JwtUtil jwtUtil;
    @MockBean
    private UserDetailsService userDetailsService;
    /** Required by @EnableJpaAuditing on the application class; this slice has no JPA. */
    @MockBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    private record Endpoint(HttpMethod method, String path, Set<String> allowed, int successStatus) {
        @Override
        public String toString() {
            return method + " " + path;
        }
    }

    private static List<Endpoint> endpoints() {
        return List.of(
                new Endpoint(HttpMethod.POST, "/api/member", ADMIN_ONLY, 200),
                new Endpoint(HttpMethod.PUT, "/api/member", ADMIN_ONLY, 200),
                new Endpoint(HttpMethod.DELETE, "/api/member/1", ADMIN_ONLY, 204),
                new Endpoint(HttpMethod.GET, "/api/member/statistics", ADMIN_ONLY, 200),
                new Endpoint(HttpMethod.GET, "/api/member", STAFF, 200),
                new Endpoint(HttpMethod.GET, "/api/member/1", STAFF, 200),
                new Endpoint(HttpMethod.GET, "/api/member/search", STAFF, 200),
                new Endpoint(HttpMethod.GET, "/api/member/recent", STAFF, 200),
                new Endpoint(HttpMethod.GET, "/api/member/routines", STAFF, 200),
                new Endpoint(HttpMethod.GET, "/api/member/routines/1", STAFF, 200));
    }

    private static Stream<Arguments> endpointsByRole() {
        return endpoints().stream()
                .flatMap(endpoint -> ROLES.stream().map(role -> Arguments.of(endpoint, role)));
    }

    // SUPERADMIN is rejected by the URL rule in SecurityConfig. MockMvc does not reproduce the
    // /error dispatch of a real server; SecurityStatusCodeServerTest covers that.
    @ParameterizedTest(name = "{0} as {1}")
    @MethodSource("endpointsByRole")
    void shouldAllowOnlyTheExpectedRoles(Endpoint endpoint, String role) throws Exception {
        int status = mockMvc.perform(build(endpoint).with(user("user@gym.test").roles(role)))
                .andReturn().getResponse().getStatus();

        if (endpoint.allowed().contains(role)) {
            assertEquals(endpoint.successStatus(), status);
            assertFalse(Arrays.stream(new Object[]{memberService, routineService})
                    .allMatch(service -> mockingDetails(service).getInvocations().isEmpty()));
        } else {
            assertEquals(403, status);
            verifyNoInteractions(memberService, routineService);
        }
    }

    @ParameterizedTest
    @MethodSource("endpoints")
    void shouldRejectAnonymousRequests(Endpoint endpoint) throws Exception {
        int status = mockMvc.perform(build(endpoint)).andReturn().getResponse().getStatus();

        assertEquals(401, status);
        verifyNoInteractions(memberService, routineService);
    }

    private static MockHttpServletRequestBuilder build(Endpoint endpoint) {
        MockHttpServletRequestBuilder builder = request(endpoint.method(), endpoint.path());
        if (endpoint.method() == HttpMethod.POST || endpoint.method() == HttpMethod.PUT) {
            builder.contentType(MediaType.APPLICATION_JSON).content(BODY);
        }
        return builder;
    }
}

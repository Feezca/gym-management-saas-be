package com.gym.controller;

import com.gym.config.SecurityConfig;
import com.gym.config.TenantInterceptor;
import com.gym.security.JwtAuthenticationEntryPoint;
import com.gym.security.JwtAuthenticationFilter;
import com.gym.security.JwtUtil;
import com.gym.service.SuperAdminService;
import com.gym.service.gym.GymService;
import com.gym.service.tenant.ExerciseService;
import com.gym.service.tenant.MemberService;
import com.gym.service.tenant.ProductService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** The platform (SUPERADMIN) and the gym operation (ADMIN) do not share endpoints. */
@WebMvcTest({AdminController.class, SuperAdminController.class})
@Import({SecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtAuthenticationFilter.class,
        TenantInterceptor.class})
class SuperAdminSeparationSecurityTest {

    private static final String BODY = """
            {"name": "Ana", "email": "ana@gym.test", "password": "secret-123", "adminUserId": 1}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SuperAdminService superAdminService;
    @MockBean
    private GymService gymService;
    @MockBean
    private MemberService memberService;
    @MockBean
    private ProductService productService;
    @MockBean
    private ExerciseService exerciseService;
    @MockBean
    private JwtUtil jwtUtil;
    @MockBean
    private UserDetailsService userDetailsService;
    /** Required by @EnableJpaAuditing on the application class; this slice has no JPA. */
    @MockBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @ParameterizedTest(name = "{0} {1} as {2}")
    @CsvSource({
            "GET,    /api/admin/staff,                SUPERADMIN",
            "DELETE, /api/admin/members/1,            SUPERADMIN",
            "POST,   /api/super-admin/register-admin, ADMIN",
            "POST,   /api/super-admin/register-gym,   ADMIN",
            "POST,   /api/super-admin/register-gym,   TRAINER"
    })
    void shouldForbid(String method, String path, String role) throws Exception {
        assertEquals(403, status(method, path, role));
        verifyNoInteractions(superAdminService, gymService, memberService);
    }

    @ParameterizedTest(name = "{0} {1} as {2}")
    @CsvSource({
            "GET,    /api/admin/staff,                ADMIN",
            "DELETE, /api/admin/members/1,            ADMIN",
            "POST,   /api/super-admin/register-admin, SUPERADMIN",
            "POST,   /api/super-admin/register-gym,   SUPERADMIN"
    })
    void shouldAllow(String method, String path, String role) throws Exception {
        int status = status(method, path, role);

        assertTrue(status >= 200 && status < 300, "status " + status);
    }

    private int status(String method, String path, String role) throws Exception {
        return mockMvc.perform(request(HttpMethod.valueOf(method), path)
                        .with(user("user@gym.test").roles(role))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andReturn().getResponse().getStatus();
    }
}

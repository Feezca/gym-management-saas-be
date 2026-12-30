package com.gym.controller;

import com.gym.config.SecurityConfig;
import com.gym.config.TenantInterceptor;
import com.gym.exception.ConflictException;
import com.gym.security.JwtAuthenticationEntryPoint;
import com.gym.security.JwtAuthenticationFilter;
import com.gym.security.JwtUtil;
import com.gym.service.SuperAdminService;
import com.gym.service.gym.GymService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SuperAdminController.class)
@Import({SecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtAuthenticationFilter.class,
        TenantInterceptor.class})
class SuperAdminRegisterAdminTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SuperAdminService superAdminService;
    @MockBean
    private GymService gymService;
    @MockBean
    private JwtUtil jwtUtil;
    @MockBean
    private UserDetailsService userDetailsService;
    /** Required by @EnableJpaAuditing on the application class; this slice has no JPA. */
    @MockBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @Test
    void shouldReturn201WhenTheAdminIsCreated() throws Exception {
        register("secret-123").andExpect(status().isCreated());
    }

    @Test
    void shouldReturn409WhenTheEmailIsTaken() throws Exception {
        when(superAdminService.createAdmin(any())).thenThrow(new ConflictException("Email already registered"));

        register("secret-123").andExpect(status().isConflict());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "1234567"})
    void shouldReturn400WhenThePasswordIsTooShort(String password) throws Exception {
        register(password).andExpect(status().isBadRequest());

        verifyNoInteractions(superAdminService);
    }

    private ResultActions register(String password) throws Exception {
        String body = """
                {"name": "Ana", "email": "ana@gym.test", "password": "%s"}
                """.formatted(password);

        return mockMvc.perform(post("/api/super-admin/register-admin")
                .with(user("root@gym.test").roles("SUPERADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}

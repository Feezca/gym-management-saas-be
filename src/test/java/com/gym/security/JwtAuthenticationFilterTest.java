package com.gym.security;

import com.gym.util.TenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.userdetails.UserDetailsService;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class JwtAuthenticationFilterTest {

    @Test
    void shouldRunTheChainOnceAndClearTheTenantWhenTheChainFails() throws Exception {
        JwtUtil jwtUtil = mock(JwtUtil.class);
        when(jwtUtil.extractEmail("bad")).thenThrow(new IllegalArgumentException("bad token"));
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtUtil, mock(UserDetailsService.class));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/member");
        request.addHeader("Authorization", "Bearer bad");
        FilterChain chain = mock(FilterChain.class);
        doAnswer(call -> {
            TenantContext.setTenant("gym_test");
            throw new ServletException("downstream");
        }).when(chain).doFilter(any(), any());

        assertThrows(ServletException.class,
                () -> filter.doFilter(request, new MockHttpServletResponse(), chain));

        verify(chain, times(1)).doFilter(any(), any());
        assertNull(TenantContext.getTenant());
    }
}

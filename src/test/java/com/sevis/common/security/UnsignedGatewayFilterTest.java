package com.sevis.common.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.ArgumentMatchers.any;

class UnsignedGatewayFilterTest {

    @Test
    void acceptsIdentityHeadersWhenUnsignedModeEnabled() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/x");
        req.addHeader("X-User-Id", "9");
        req.addHeader("X-User-Role", "MANAGER");
        req.addHeader("X-Dealer-Id", "4");
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        GatewayAuthFilter.unsigned().doFilter(req, res, chain);
        verify(chain).doFilter(any(), any());
        assertEquals(200, res.getStatus());
    }

    @Test
    void rejectsMissingIdentityInUnsignedMode() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/x");
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        GatewayAuthFilter.unsigned().doFilter(req, res, chain);
        verifyNoInteractions(chain);
        assertEquals(401, res.getStatus());
    }
}

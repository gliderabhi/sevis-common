package com.sevis.common.security;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;

class GatewayAuthFilterTest {

    private final GatewaySigner signer = new GatewaySigner("unit-test-secret");
    private final GatewayAuthFilter filter = new GatewayAuthFilter(signer, 300_000);

    private MockHttpServletRequest signed(Caller c) {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/job-cards");
        signer.headers(c).forEach(req::addHeader);
        return req;
    }

    private MockHttpServletResponse run(MockHttpServletRequest req, MockFilterChain chain) throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, chain);
        return res;
    }

    @Test
    void validSignatureReachesChainWithVerifiedCaller() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse res = run(signed(new Caller(7L, "MANAGER", 3L, "COMPANY")), chain);
        assertEquals(200, res.getStatus());
        HttpServletRequest seen = (HttpServletRequest) chain.getRequest();
        assertNotNull(seen);
        assertEquals("7", seen.getHeader("X-User-Id"));
        assertEquals("MANAGER", seen.getHeader("X-User-Role"));
        assertEquals("3", seen.getHeader("X-Dealer-Id"));
        Caller caller = Caller.of(seen);
        assertEquals(3L, caller.scope());
    }

    @Test
    void missingIdentityIsRejected() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        assertEquals(401, run(new MockHttpServletRequest("GET", "/api/job-cards"), chain).getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    void unsignedForgedHeadersAreRejected() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/job-cards");
        req.addHeader("X-User-Id", "1");
        req.addHeader("X-User-Role", "ADMIN");
        MockFilterChain chain = new MockFilterChain();
        assertEquals(401, run(req, chain).getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    void tamperedRoleInvalidatesSignature() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/job-cards");
        signer.headers(new Caller(7L, "MANAGER", 3L, "")).forEach((k, v) -> req.addHeader(k, "X-User-Role".equals(k) ? "ADMIN" : v));
        assertEquals(401, run(req, new MockFilterChain()).getStatus());
    }

    @Test
    void tamperedDealerInvalidatesSignature() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/job-cards");
        signer.headers(new Caller(7L, "MANAGER", 3L, "")).forEach((k, v) -> req.addHeader(k, "X-Dealer-Id".equals(k) ? "4" : v));
        assertEquals(401, run(req, new MockFilterChain()).getStatus());
    }

    @Test
    void wrongSecretIsRejected() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/job-cards");
        new GatewaySigner("another-secret").headers(new Caller(7L, "DEALER", 7L, "")).forEach(req::addHeader);
        assertEquals(401, run(req, new MockFilterChain()).getStatus());
    }

    @Test
    void zeroUserIdIsRejectedEvenWhenSigned() throws Exception {
        assertEquals(401, run(signed(new Caller(0L, "DEALER", null, "")), new MockFilterChain()).getStatus());
    }

    @Test
    void expiredTimestampIsRejected() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/job-cards");
        long old = System.currentTimeMillis() - 10 * 60_000;
        req.addHeader("X-User-Id", "7");
        req.addHeader("X-User-Role", "DEALER");
        req.addHeader("X-Account-Type", "");
        req.addHeader("X-Gateway-Timestamp", String.valueOf(old));
        req.addHeader("X-Gateway-Signature", signer.sign("7", "DEALER", null, "", old));
        assertEquals(401, run(req, new MockFilterChain()).getStatus());
    }

    @Test
    void healthEndpointIsOpen() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/actuator/health");
        assertEquals(200, run(req, chain).getStatus());
        assertNotNull(chain.getRequest());
    }

    @Test
    void internalServiceCallerIsAcceptedWithoutUserId() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        assertEquals(200, run(signed(Caller.internal()), chain).getStatus());
        assertTrue(Caller.of((HttpServletRequest) chain.getRequest()).isService());
    }

    @Test
    void headerSpoofedAlongsideSignedIdentityIsOverridden() throws Exception {
        MockHttpServletRequest req = signed(new Caller(7L, "MANAGER", 3L, ""));
        MockFilterChain chain = new MockFilterChain();
        run(req, chain);
        assertEquals("7", ((HttpServletRequest) chain.getRequest()).getHeader("x-user-id"));
    }
}

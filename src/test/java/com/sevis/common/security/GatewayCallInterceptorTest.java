package com.sevis.common.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GatewayCallInterceptorTest {

    private final GatewaySigner signer = new GatewaySigner("interceptor-secret");

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
    }

    private HttpHeaders call(HttpHeaders extra) {
        RestTemplate rt = new RestTemplate();
        AtomicReference<HttpHeaders> seen = new AtomicReference<>();
        ClientHttpRequestInterceptor capture = (HttpRequest req, byte[] body, org.springframework.http.client.ClientHttpRequestExecution ex) -> {
            seen.set(new HttpHeaders(req.getHeaders()));
            return ex.execute(req, body);
        };
        rt.getInterceptors().add(new GatewayCallInterceptor(signer));
        rt.getInterceptors().add(capture);
        MockRestServiceServer server = MockRestServiceServer.bindTo(rt).build();
        server.expect(requestTo("http://inventory-service/x")).andRespond(withSuccess());
        rt.exchange("http://inventory-service/x", HttpMethod.GET, new org.springframework.http.HttpEntity<>(extra), Void.class);
        return seen.get();
    }

    private boolean verifies(HttpHeaders h) {
        return signer.verify(h.getFirst("X-User-Id"), h.getFirst("X-User-Role"), h.getFirst("X-Dealer-Id"),
                h.getFirst("X-Account-Type"), h.getFirst("X-Gateway-Timestamp"), h.getFirst("X-Gateway-Signature"),
                System.currentTimeMillis(), 60_000);
    }

    @Test
    void explicitActingDealerHeaderIsSignedAsThatDealer() {
        HttpHeaders extra = new HttpHeaders();
        extra.set("X-User-Id", "42");
        HttpHeaders h = call(extra);
        assertTrue(verifies(h));
        assertEquals("42", h.getFirst("X-User-Id"));
        assertEquals("42", h.getFirst("X-Dealer-Id"));
    }

    @Test
    void currentRequestIdentityIsForwardedWhenNoExplicitHeader() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setAttribute(Caller.ATTRIBUTE, new Caller(9L, "MANAGER", 4L, "COMPANY"));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
        HttpHeaders h = call(new HttpHeaders());
        assertTrue(verifies(h));
        assertEquals("9", h.getFirst("X-User-Id"));
        assertEquals("MANAGER", h.getFirst("X-User-Role"));
        assertEquals("4", h.getFirst("X-Dealer-Id"));
    }

    @Test
    void backgroundCallsAreSignedAsInternalService() {
        HttpHeaders h = call(new HttpHeaders());
        assertTrue(verifies(h));
        assertEquals("SERVICE", h.getFirst("X-User-Role"));
    }
}

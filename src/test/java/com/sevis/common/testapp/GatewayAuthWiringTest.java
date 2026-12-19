package com.sevis.common.testapp;

import com.sevis.common.security.Caller;
import com.sevis.common.security.GatewaySigner;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TestApp.class, properties = {
        "sevis.security.gateway-auth.enabled=true",
        "sevis.security.gateway-secret=wiring-test-secret"
})
@AutoConfigureMockMvc
class GatewayAuthWiringTest {

    @Autowired MockMvc mvc;

    private MockHttpServletRequestBuilder signed(Caller c) {
        MockHttpServletRequestBuilder b = get("/api/probe");
        new GatewaySigner("wiring-test-secret").headers(c).forEach(b::header);
        return b;
    }

    @Test
    void anonymousRequestIs401() throws Exception {
        mvc.perform(get("/api/probe")).andExpect(status().isUnauthorized());
    }

    @Test
    void forgedPlainHeadersAre401() throws Exception {
        mvc.perform(get("/api/probe").header("X-User-Id", "1").header("X-User-Role", "ADMIN")).andExpect(status().isUnauthorized());
    }

    @Test
    void signedRequestIsServedWithVerifiedIdentity() throws Exception {
        mvc.perform(signed(new Caller(7L, "DEALER", 7L, "COMPANY"))).andExpect(status().isOk()).andExpect(content().string("id=7"));
    }

    @Test
    void signedZeroIdentityIs401() throws Exception {
        mvc.perform(signed(new Caller(0L, "DEALER", null, ""))).andExpect(status().isUnauthorized());
    }

    @Test
    void healthIsOpenWithoutIdentity() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void unknownPathWithoutIdentityIs401NotLeaked() throws Exception {
        mvc.perform(get("/api/nope").header(HttpHeaders.ACCEPT, "application/json")).andExpect(status().isUnauthorized());
    }
}

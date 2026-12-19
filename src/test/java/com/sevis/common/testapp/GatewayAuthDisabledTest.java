package com.sevis.common.testapp;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TestApp.class)
@AutoConfigureMockMvc
class GatewayAuthDisabledTest {

    @Autowired MockMvc mvc;

    @Test
    void servicesThatDoNotOptInKeepPermitAllBehaviour() throws Exception {
        mvc.perform(get("/api/probe")).andExpect(status().isOk());
    }
}

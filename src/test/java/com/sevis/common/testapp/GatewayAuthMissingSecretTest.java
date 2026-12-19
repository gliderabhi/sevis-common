package com.sevis.common.testapp;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;

import static org.junit.jupiter.api.Assertions.assertThrows;

class GatewayAuthMissingSecretTest {

    @Test
    void enabledWithoutSecretFailsStartup() {
        assertThrows(Exception.class, () -> SpringApplication.run(TestApp.class,
                "--sevis.security.gateway-auth.enabled=true", "--server.port=0", "--spring.main.web-application-type=servlet"));
    }
}

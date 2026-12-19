package com.sevis.common.testapp;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication(scanBasePackages = "com.sevis.common")
public class TestApp {

    @RestController
    static class Probe {
        @GetMapping("/api/probe")
        String probe(@org.springframework.web.bind.annotation.RequestHeader(value = "X-User-Id", required = false) String id) {
            return "id=" + id;
        }

        @GetMapping("/actuator/health")
        String health() {
            return "UP";
        }
    }
}

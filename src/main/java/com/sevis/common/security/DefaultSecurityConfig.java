package com.sevis.common.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@ConditionalOnMissingBean(SecurityFilterChain.class)
public class DefaultSecurityConfig {

    @Value("${sevis.security.gateway-auth.enabled:false}")
    private boolean gatewayAuthEnabled;

    @Value("${sevis.security.trust-unsigned-gateway-headers:false}")
    private boolean trustUnsignedHeaders;

    @Value("${sevis.security.gateway-secret:}")
    private String gatewaySecret;

    @Value("${sevis.security.gateway-auth.max-skew-seconds:300}")
    private long maxSkewSeconds;

    @Bean
    public SecurityFilterChain defaultFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        if (!gatewayAuthEnabled && trustUnsignedHeaders) {
            http
                .addFilterBefore(GatewayAuthFilter.unsigned(), UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info", "/error").permitAll()
                    .anyRequest().authenticated());
            return http.build();
        }
        if (!gatewayAuthEnabled) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }
        if (gatewaySecret == null || gatewaySecret.isBlank()) {
            throw new IllegalStateException("sevis.security.gateway-auth.enabled=true but sevis.security.gateway-secret is not set");
        }
        http
            .addFilterBefore(new GatewayAuthFilter(new GatewaySigner(gatewaySecret), maxSkewSeconds * 1000), UsernamePasswordAuthenticationFilter.class)
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info", "/error").permitAll()
                .anyRequest().authenticated());
        return http.build();
    }

    @Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "sevis.security.gateway-auth.enabled", havingValue = "true")
    public GatewayCallInterceptor gatewayCallInterceptor() {
        return new GatewayCallInterceptor(new GatewaySigner(gatewaySecret));
    }
}

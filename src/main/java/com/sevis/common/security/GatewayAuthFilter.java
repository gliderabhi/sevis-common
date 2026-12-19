package com.sevis.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class GatewayAuthFilter extends OncePerRequestFilter {

    private final GatewaySigner signer;
    private final long maxSkewMillis;

    public static GatewayAuthFilter unsigned() {
        return new GatewayAuthFilter(null, 0);
    }

    public GatewayAuthFilter(GatewaySigner signer, long maxSkewMillis) {
        this.signer = signer;
        this.maxSkewMillis = maxSkewMillis;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String p = request.getRequestURI();
        return p.equals("/actuator/health") || p.startsWith("/actuator/health/") || p.equals("/actuator/info") || p.equals("/error");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String userId = request.getHeader(GatewaySigner.USER_ID);
        String role = request.getHeader(GatewaySigner.ROLE);
        String dealerId = request.getHeader(GatewaySigner.DEALER_ID);
        String accountType = request.getHeader(GatewaySigner.ACCOUNT_TYPE);
        boolean ok = signer == null
                ? userId != null && role != null
                : signer.verify(userId, role, dealerId, accountType,
                        request.getHeader(GatewaySigner.TIMESTAMP), request.getHeader(GatewaySigner.SIGNATURE),
                        System.currentTimeMillis(), maxSkewMillis);
        Caller caller = ok ? parse(userId, role, dealerId, accountType) : null;
        if (caller == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getOutputStream().write("{\"status\":401,\"error\":\"Unauthenticated\"}".getBytes(StandardCharsets.UTF_8));
            return;
        }
        request.setAttribute(Caller.ATTRIBUTE, caller);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                caller, null, List.of(new SimpleGrantedAuthority("ROLE_" + caller.role()))));
        try {
            chain.doFilter(new VerifiedHeaders(request, caller), response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    static Caller parse(String userId, String role, String dealerId, String accountType) {
        if (role == null || role.isBlank()) return null;
        long uid;
        try {
            uid = Long.parseLong(userId.trim());
        } catch (RuntimeException e) {
            return null;
        }
        boolean service = Caller.ROLE_SERVICE.equals(role);
        if (uid <= 0 && !service) return null;
        Long did = null;
        if (dealerId != null && !dealerId.isBlank()) {
            try {
                did = Long.parseLong(dealerId.trim());
            } catch (NumberFormatException e) {
                return null;
            }
            if (did <= 0) return null;
        }
        return new Caller(uid, role, did, accountType == null ? "" : accountType);
    }

    private static final class VerifiedHeaders extends HttpServletRequestWrapper {
        private final Map<String, String> values = new HashMap<>();

        VerifiedHeaders(HttpServletRequest request, Caller caller) {
            super(request);
            values.put(GatewaySigner.USER_ID.toLowerCase(Locale.ROOT), String.valueOf(caller.userId()));
            values.put(GatewaySigner.ROLE.toLowerCase(Locale.ROOT), caller.role());
            if (caller.dealerId() != null) values.put(GatewaySigner.DEALER_ID.toLowerCase(Locale.ROOT), String.valueOf(caller.dealerId()));
            values.put(GatewaySigner.ACCOUNT_TYPE.toLowerCase(Locale.ROOT), caller.accountType());
        }

        @Override
        public String getHeader(String name) {
            String v = values.get(name.toLowerCase(Locale.ROOT));
            return v != null ? v : isIdentityHeader(name) ? null : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            String v = values.get(name.toLowerCase(Locale.ROOT));
            if (v != null) return Collections.enumeration(List.of(v));
            return isIdentityHeader(name) ? Collections.emptyEnumeration() : super.getHeaders(name);
        }

        private static boolean isIdentityHeader(String name) {
            String n = name.toLowerCase(Locale.ROOT);
            return n.equals("x-user-id") || n.equals("x-user-role") || n.equals("x-dealer-id") || n.equals("x-account-type");
        }
    }
}

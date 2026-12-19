package com.sevis.common.security;

import com.sevis.common.role.RoleTiers;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.server.ResponseStatusException;

public record Caller(Long userId, String role, Long dealerId, String accountType) {

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_SERVICE = "SERVICE";
    public static final String ATTRIBUTE = "com.sevis.common.security.Caller";

    public static Caller current() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        Object c = attrs == null ? null : attrs.getAttribute(ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        if (c instanceof Caller caller) return caller;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing user identity");
    }

    public static Caller of(HttpServletRequest request) {
        Object c = request.getAttribute(ATTRIBUTE);
        if (c instanceof Caller caller) return caller;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing user identity");
    }

    public static Caller dealer(Long dealerId) {
        return new Caller(dealerId, "DEALER", dealerId, "");
    }

    public static Caller internal() {
        return new Caller(-1L, ROLE_SERVICE, null, "");
    }

    public boolean isAdmin() {
        return ROLE_ADMIN.equals(role);
    }

    public boolean isService() {
        return ROLE_SERVICE.equals(role);
    }

    public boolean isStaff() {
        return RoleTiers.isStaff(role);
    }

    public boolean isManagement() {
        return RoleTiers.isManagement(role);
    }

    public Long tenantId() {
        if ("DEALER".equals(role) || isAdmin()) return userId;
        return dealerId != null ? dealerId : userId;
    }

    public Long scope() {
        return isAdmin() ? null : tenantId();
    }

    public boolean owns(Long ownerId) {
        Long s = scope();
        return s == null || (ownerId != null && s.equals(ownerId));
    }

    public void requireOwner(Long ownerId) {
        if (!owns(ownerId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
    }

    public boolean isWorkshopUser() {
        return isAdmin() || isManagement() || isStaff() || isService();
    }

    public void requireWorkshopUser() {
        if (!isWorkshopUser()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
    }

    public void requireManagement() {
        if (!isAdmin() && !isManagement() && !isService()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
    }

    public void requireAdminOrManagement() {
        if (!isAdmin() && !isManagement()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
    }

    public void requireRole(String... allowed) {
        if (isAdmin()) return;
        for (String r : allowed) if (r.equals(role)) return;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
    }
}

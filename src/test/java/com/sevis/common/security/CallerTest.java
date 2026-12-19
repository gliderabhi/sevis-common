package com.sevis.common.security;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

class CallerTest {

    @Test
    void dealerScopeIsOwnUserId() {
        assertEquals(5L, new Caller(5L, "DEALER", 5L, "").scope());
        assertEquals(5L, new Caller(5L, "DEALER", null, "").scope());
    }

    @Test
    void staffScopeIsTheirDealer() {
        assertEquals(5L, new Caller(9L, "TECHNICIAN", 5L, "").scope());
        assertEquals(9L, new Caller(9L, "MANAGER", null, "").scope());
    }

    @Test
    void adminHasNoScope() {
        Caller admin = new Caller(1L, "ADMIN", null, "");
        assertNull(admin.scope());
        assertTrue(admin.owns(99L));
    }

    @Test
    void ownershipCheckRejectsOtherDealerAndNull() {
        Caller dealer = new Caller(5L, "DEALER", 5L, "");
        assertTrue(dealer.owns(5L));
        assertFalse(dealer.owns(6L));
        assertFalse(dealer.owns(null));
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> dealer.requireOwner(6L)).getStatusCode().value());
    }

    @Test
    void managementGateRejectsStaffAndUnknownRoles() {
        assertDoesNotThrow(() -> new Caller(1L, "OWNER", 1L, "").requireAdminOrManagement());
        assertDoesNotThrow(() -> new Caller(1L, "ADMIN", null, "").requireAdminOrManagement());
        assertThrows(ResponseStatusException.class, () -> new Caller(1L, "HELPER", 1L, "").requireAdminOrManagement());
        assertThrows(ResponseStatusException.class, () -> new Caller(1L, "USER", null, "").requireAdminOrManagement());
    }
}

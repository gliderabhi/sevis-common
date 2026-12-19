package com.sevis.common.security;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

public final class GatewaySigner {

    public static final String USER_ID = "X-User-Id";
    public static final String ROLE = "X-User-Role";
    public static final String DEALER_ID = "X-Dealer-Id";
    public static final String ACCOUNT_TYPE = "X-Account-Type";
    public static final String TIMESTAMP = "X-Gateway-Timestamp";
    public static final String SIGNATURE = "X-Gateway-Signature";

    private final byte[] key;

    public GatewaySigner(String secret) {
        if (secret == null || secret.isBlank()) throw new IllegalArgumentException("gateway signing secret is empty");
        this.key = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String sign(String userId, String role, String dealerId, String accountType, long timestamp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            String canonical = nz(userId) + "\n" + nz(role) + "\n" + nz(dealerId) + "\n" + nz(accountType) + "\n" + timestamp;
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public boolean verify(String userId, String role, String dealerId, String accountType, String timestamp, String signature, long now, long maxSkewMillis) {
        if (signature == null || timestamp == null) return false;
        long ts;
        try {
            ts = Long.parseLong(timestamp.trim());
        } catch (NumberFormatException e) {
            return false;
        }
        if (Math.abs(now - ts) > maxSkewMillis) return false;
        byte[] expected = sign(userId, role, dealerId, accountType, ts).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, signature.trim().getBytes(StandardCharsets.UTF_8));
    }

    public Map<String, String> headers(Caller caller) {
        long now = System.currentTimeMillis();
        String userId = String.valueOf(caller.userId());
        String dealerId = caller.dealerId() == null ? null : String.valueOf(caller.dealerId());
        Map<String, String> h = new LinkedHashMap<>();
        h.put(USER_ID, userId);
        h.put(ROLE, caller.role());
        if (dealerId != null) h.put(DEALER_ID, dealerId);
        h.put(ACCOUNT_TYPE, nz(caller.accountType()));
        h.put(TIMESTAMP, String.valueOf(now));
        h.put(SIGNATURE, sign(userId, caller.role(), dealerId, nz(caller.accountType()), now));
        return h;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}

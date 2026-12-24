package edu.cst3492.tripsync.shared;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Request fingerprint for idempotent commands. The same key with a different fingerprint is a
 * conflict, never a silent replay.
 */
public final class Fingerprints {

    private Fingerprints() {
    }

    public static String of(String... parts) {
        StringBuilder joined = new StringBuilder();
        for (String part : parts) {
            joined.append(part == null ? "" : part).append('\u0001');
        }
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(joined.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (Exception failure) {
            throw new IllegalStateException("SHA-256 is not available", failure);
        }
    }
}

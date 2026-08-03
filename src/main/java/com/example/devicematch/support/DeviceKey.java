package com.example.devicematch.support;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * Computes a deterministic device identifier from a device's distinguishing
 * characteristics (OS name/version, browser name/version).
 *
 * <p>This is the heart of the "deterministic key" matching strategy: two requests
 * describing the same device always hash to the same {@code deviceId}, so a match is
 * a single point read in Aerospike with no secondary lookup and no risk of duplicate
 * profiles. The values are normalised (trimmed, lower-cased, internal whitespace
 * collapsed) before hashing so that cosmetic differences do not create distinct keys.
 */
public final class DeviceKey {

    private static final char SEPARATOR = '\u0001'; // control char unlikely to appear in UA fields

    private DeviceKey() {
    }

    public static String from(String osName, String osVersion, String browserName, String browserVersion) {
        String canonical = String.join(String.valueOf(SEPARATOR),
                normalise(osName),
                normalise(osVersion),
                normalise(browserName),
                normalise(browserVersion));
        return sha256Hex(canonical);
    }

    private static String normalise(String value) {
        if (value == null) {
            return "";
        }
        return value.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is mandated by the Java platform, so this should never happen.
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}
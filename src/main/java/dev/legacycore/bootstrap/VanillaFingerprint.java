package dev.legacycore.bootstrap;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

final class VanillaFingerprint {
    private VanillaFingerprint() {}
    static boolean matches(byte[] bytes, String expected) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte value : hash) {
                hex.append(Character.forDigit((value & 255) >>> 4, 16));
                hex.append(Character.forDigit(value & 15, 16));
            }
            return expected.equals(hex.toString());
        } catch (NoSuchAlgorithmException unavailable) {
            return false;
        }
    }
}

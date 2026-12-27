package com.demo;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PasswordEncoderTest {

    private final PasswordEncoder encoder = new PasswordEncoder();

    @Test
    @DisplayName("TC-07 存储值是加盐哈希，不是明文或 MD5（NFR-02）")
    void tc07_storedValueIsSaltedHash() throws Exception {
        String stored = LoginService.VALID_PASS_HASH;
        byte[] md5 = MessageDigest.getInstance("MD5").digest("password123".getBytes(StandardCharsets.UTF_8));
        assertFalse(stored.contains("password123"));
        assertNotEquals(String.format("%032x", new BigInteger(1, md5)), stored);
        assertTrue(encoder.matches("password123", stored));
    }

    @Test
    @DisplayName("TC-07 同一密码两次编码结果不同，但都能校验（NFR-02）")
    void tc07_saltIsRandom() {
        String a = encoder.encode("password123");
        String b = encoder.encode("password123");
        assertNotEquals(a, b);
        assertTrue(encoder.matches("password123", a));
        assertTrue(encoder.matches("password123", b));
        assertFalse(encoder.matches("wrongpass", a));
    }
}

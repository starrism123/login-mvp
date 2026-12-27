package com.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.demo.LoginResult.Status;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class LoginServiceTest {

    private static final String USER = "admin";
    private static final String PASS = "password123";

    private final LoginService service = new LoginService();

    @BeforeEach
    void clearAttempts() {
        LoginService.resetAttempts();
    }

    @Test
    @DisplayName("TC-01 正确账号密码返回 Token（AC1.1）")
    void tc01_validLogin() {
        LoginResult r = service.authenticate(USER, PASS);
        assertEquals(Status.SUCCESS, r.getStatus());
        assertNotNull(r.getToken());
        assertTrue(r.getToken().startsWith("TOKEN-"));
        assertNotNull(service.login(USER, PASS));
    }

    @Test
    @DisplayName("TC-02 密码错误返回 null，不说明哪个错（AC1.2）")
    void tc02_wrongPassword() {
        LoginResult r = service.authenticate(USER, "wrongpass");
        assertNull(r.getToken());
        assertEquals(Status.REJECTED, r.getStatus());
        assertTrue(r.getMessage().contains("账号或密码错误"));
        assertNull(service.login(USER, "wrongpass"));
    }

    @ParameterizedTest(name = "{0} / {1} → {2}")
    @CsvSource({
        "admin,        password123, SUCCESS",
        "admin,        wrongpass,   REJECTED",
        "unknown_user, password123, REJECTED",
        "unknown_user, wrongpass,   REJECTED"
    })
    @DisplayName("TC-02 回归：账号和密码必须同时正确（缺陷 LOGIN-10）")
    void tc02_bothMustMatch(String username, String password, Status expected) {
        assertEquals(expected, service.authenticate(username, password).getStatus());
    }

    @ParameterizedTest(name = "账号=[{0}]")
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("TC-03 账号为空时提示（AC1.3）")
    void tc03_blankUsername(String username) {
        LoginResult r = service.authenticate(username, PASS);
        assertNull(r.getToken());
        assertEquals("请输入账号", r.getMessage());
    }

    @ParameterizedTest(name = "密码=[{0}]")
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("TC-03 密码为空时提示（AC1.3）")
    void tc03_blankPassword(String password) {
        LoginResult r = service.authenticate(USER, password);
        assertNull(r.getToken());
        assertEquals("请输入密码", r.getMessage());
    }

    @Test
    @DisplayName("TC-03 非法输入不计入失败次数（AC1.3、AC1.5）")
    void tc03_invalidInputNotCounted() {
        for (int i = 0; i < 3; i++) {
            service.authenticate(USER, "");
            service.authenticate(USER, "p".repeat(65));
        }
        assertEquals(Status.SUCCESS, service.authenticate(USER, PASS).getStatus());
    }

    @Test
    @DisplayName("TC-08 账号不存在时，提示和密码错误完全相同（AC1.4）")
    void tc08_unknownUser() {
        LoginResult unknown = service.authenticate("unknown_user", PASS);
        LoginResult wrong = service.authenticate(USER, "wrongpass");
        assertNull(unknown.getToken());
        assertEquals(wrong.getStatus(), unknown.getStatus());
        assertEquals(wrong.getMessage(), unknown.getMessage());
    }

    @ParameterizedTest(name = "账号 {0} 位、密码 {1} 位 → {2}")
    @CsvSource({"32, 8, REJECTED", "33, 8, INVALID_INPUT", "5, 64, REJECTED", "5, 65, INVALID_INPUT"})
    @DisplayName("TC-09 长度边界（AC1.5）")
    void tc09_lengthBoundary(int userLen, int passLen, Status expected) {
        assertEquals(expected, service.authenticate("u".repeat(userLen), "p".repeat(passLen)).getStatus());
    }

    @Test
    @DisplayName("TC-12 单次登录不超过 1 秒（NFR-01）")
    void tc12_responseTime() {
        assertTimeout(Duration.ofSeconds(1), () -> service.authenticate(USER, PASS));
    }

    @Test
    @DisplayName("TC-13 内部异常时返回友好提示，不抛异常（NFR-04）")
    void tc13_internalError() {
        LoginService broken = new LoginService(new PasswordEncoder() {
            @Override
            public boolean matches(String password, String stored) {
                throw new IllegalStateException("模拟故障");
            }
        }, Clock.systemUTC());
        LoginResult r = broken.authenticate(USER, PASS);
        assertEquals(Status.ERROR, r.getStatus());
        assertEquals("系统繁忙，请稍后再试", r.getMessage());
    }
}

package com.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.demo.LoginResult.Status;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-02 账户锁定。用可拨动的时钟代替真实等待 15 分钟。 */
class LoginLockTest {

    private static final String USER = "admin";
    private static final String PASS = "password123";

    private final MutableClock clock = new MutableClock();
    private final LoginService service = new LoginService(new PasswordEncoder(), clock);

    @BeforeEach
    void clearAttempts() {
        LoginService.resetAttempts();
    }

    @ParameterizedTest(name = "第 {0} 次输错 → {1}，{2}")
    @CsvSource({
        "4, REJECTED, 还可尝试 1 次",    // TC-04 边界内，不锁
        "5, LOCKED,   请 15 分钟后再试", // TC-05 恰好到阈值，锁
        "6, LOCKED,   请 15 分钟后再试"  // TC-06 超过阈值，仍锁
    })
    @DisplayName("TC-04、05、06 锁定阈值边界（AC2.1～AC2.3）")
    void tc04to06_lockBoundary(int times, Status expected, String hint) {
        LoginResult last = failTimes(USER, times);
        assertEquals(expected, last.getStatus());
        assertNull(last.getToken());
        assertTrue(last.getMessage().contains(hint), last.getMessage());
    }

    @Test
    @DisplayName("TC-04 错 4 次后输入正确密码仍能登录（AC2.1）")
    void tc04_successAfterFourFailures() {
        failTimes(USER, 4);
        assertEquals(Status.SUCCESS, tryLogin(USER, PASS).getStatus());
    }

    @ParameterizedTest(name = "账号 {0}")
    @ValueSource(strings = {USER, "unknown_user"})
    @DisplayName("TC-06 锁定期内正确密码也被拒绝，不存在的账号规则相同（AC2.3）")
    void tc06_lockedRejectsCorrectPassword(String username) {
        failTimes(username, 5);
        LoginResult r = tryLogin(username, PASS);
        assertEquals(Status.LOCKED, r.getStatus());
        assertNull(r.getToken());
    }

    @Test
    @DisplayName("TC-10 14 分 59 秒仍锁定，满 15 分钟自动解锁（AC2.4）")
    void tc10_unlockBoundary() {
        failTimes(USER, 5);
        clock.advance(Duration.ofMinutes(15).minusSeconds(1));
        assertEquals("账号已锁定，请 1 分钟后再试", tryLogin(USER, PASS).getMessage());
        clock.advance(Duration.ofSeconds(1));
        assertTrue(tryLogin(USER, "wrongpass").getMessage().contains("还可尝试 4 次"));
        assertEquals(Status.SUCCESS, tryLogin(USER, PASS).getStatus());
    }

    @Test
    @DisplayName("TC-11 登录成功后失败计数清零（AC2.5）")
    void tc11_successClearsFailures() {
        failTimes(USER, 4);
        tryLogin(USER, PASS);
        assertTrue(tryLogin(USER, "wrongpass").getMessage().contains("还可尝试 4 次"));
    }

    /** CR-001 之后，第 4 次起要带验证码；这里每次都带正确的，只测锁定规则。 */
    private LoginResult tryLogin(String username, String password) {
        String id = service.newCaptcha().getId();
        return service.authenticate(username, password, id, service.captchaAnswer(id));
    }

    private LoginResult failTimes(String username, int times) {
        LoginResult last = null;
        for (int i = 0; i < times; i++) {
            last = tryLogin(username, "wrongpass");
        }
        return last;
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-27T00:00:00Z");

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}

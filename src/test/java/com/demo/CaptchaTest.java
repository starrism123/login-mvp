package com.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.demo.LoginResult.Status;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.time.Clock;
import java.time.Duration;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** FR-04 图形验证码（变更 CR-001）。 */
class CaptchaTest {

    private static final String USER = "admin";
    private static final String PASS = "password123";

    private final LoginService service = new LoginService();

    @BeforeEach
    void clearAttempts() {
        LoginService.resetAttempts();
    }

    @ParameterizedTest(name = "已输错 {0} 次，不带验证码 → {1}")
    @CsvSource({"2, SUCCESS", "3, CAPTCHA_REQUIRED"})
    @DisplayName("TC-14 满 3 次才要求验证码（AC4.1、AC4.2）")
    void tc14_captchaBoundary(int failures, Status expected) {
        fail(failures);
        LoginResult r = service.authenticate(USER, PASS);
        assertEquals(expected, r.getStatus());
        if (expected == Status.CAPTCHA_REQUIRED) {
            assertNull(r.getToken());
            assertEquals("请输入正确的验证码", r.getMessage());
            assertEquals(Status.SUCCESS, withCaptcha(PASS).getStatus());
        }
    }

    @Test
    @DisplayName("TC-14 不存在的账号同样要求验证码，不暴露账号是否存在（AC4.2）")
    void tc14_unknownUserAlsoNeedsCaptcha() {
        for (int i = 0; i < 3; i++) {
            service.authenticate("unknown_user", "wrongpass");
        }
        assertEquals(Status.CAPTCHA_REQUIRED, service.authenticate("unknown_user", PASS).getStatus());
    }

    @Test
    @DisplayName("TC-15 验证码错误不计入失败次数（AC4.2）")
    void tc15_wrongCaptchaNotCounted() {
        fail(3);
        for (int i = 0; i < 5; i++) {
            LoginResult r = service.authenticate(USER, PASS, service.newCaptcha().getId(), "错误");
            assertEquals(Status.CAPTCHA_REQUIRED, r.getStatus());
        }
        assertTrue(withCaptcha("wrongpass").getMessage().contains("还可尝试 1 次"));
    }

    @Test
    @DisplayName("TC-16 验证码只能用一次（AC4.3）")
    void tc16_oneTimeUse() {
        CaptchaService captchas = new CaptchaService(new MutableClock());
        String id = captchas.create().getId();
        String answer = captchas.answerOf(id);
        assertTrue(captchas.verify(id, answer.toLowerCase()));
        assertFalse(captchas.verify(id, answer));
    }

    @ParameterizedTest(name = "生成后 {0} 秒 → {1}")
    @CsvSource({"299, true", "300, false"})
    @DisplayName("TC-16 验证码 5 分钟过期（AC4.3）")
    void tc16_expiry(long seconds, boolean expected) {
        MutableClock clock = new MutableClock();
        CaptchaService captchas = new CaptchaService(clock);
        String id = captchas.create().getId();
        String answer = captchas.answerOf(id);
        clock.advance(Duration.ofSeconds(seconds));
        assertEquals(expected, captchas.verify(id, answer));
    }

    @Test
    @DisplayName("TC-16 图片是 120×40 的 PNG，答案 4 位且没有易混字符（AC4.4）")
    void tc16_image() throws Exception {
        CaptchaService captchas = new CaptchaService(Clock.systemUTC());
        CaptchaService.Captcha c = captchas.create();
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(c.getPng()));
        assertEquals(CaptchaService.WIDTH, image.getWidth());
        assertEquals(CaptchaService.HEIGHT, image.getHeight());
        assertTrue(captchas.answerOf(c.getId()).matches("[A-HJ-NP-Z2-9]{4}"));
    }

    private void fail(int times) {
        for (int i = 0; i < times; i++) {
            service.authenticate(USER, "wrongpass");
        }
    }

    private LoginResult withCaptcha(String password) {
        String id = service.newCaptcha().getId();
        return service.authenticate(USER, password, id, service.captchaAnswer(id));
    }
}

package com.demo;

import com.demo.LoginResult.Status;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** 用户登录验证。预置凭证放在类内部常量里，模拟数据库。 */
public class LoginService {

    static final String VALID_USER = "admin";
    static final String VALID_PASS_HASH =
            "2YbFahm6b6rin3LhGQo2Yg==:5/MXmx0kewCUWERuJN4vaMHto+vOZCLz932QEpbyyWU=";

    private static final System.Logger LOG = System.getLogger(LoginService.class.getName());
    private static final int MAX_USERNAME = 32;
    private static final int MAX_PASSWORD = 64;
    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK_TIME = Duration.ofMinutes(15);

    /** 账号 → 失败记录，模拟数据库。读写都在 synchronized (ATTEMPTS) 里。 */
    private static final Map<String, Attempt> ATTEMPTS = new HashMap<>();

    private final PasswordEncoder encoder;
    private final Clock clock;

    public LoginService() {
        this(new PasswordEncoder(), Clock.systemUTC());
    }

    LoginService(PasswordEncoder encoder, Clock clock) {
        this.encoder = encoder;
        this.clock = clock;
    }

    /** 简化入口：成功返回 Token，失败一律返回 null。 */
    public String login(String username, String password) {
        return authenticate(username, password).getToken();
    }

    /** 完整入口：返回状态、Token 和提示，字段含义见 docs/design/login-design.md 第 2 节。 */
    public LoginResult authenticate(String username, String password) {
        if (isBlank(username)) {
            return LoginResult.fail(Status.INVALID_INPUT, "请输入账号"); // AC1.3
        }
        if (isBlank(password)) {
            return LoginResult.fail(Status.INVALID_INPUT, "请输入密码"); // AC1.3
        }
        if (username.length() > MAX_USERNAME || password.length() > MAX_PASSWORD) {
            return LoginResult.fail(Status.INVALID_INPUT, "账号或密码过长"); // AC1.5
        }
        try {
            synchronized (ATTEMPTS) {
                return verify(username, password);
            }
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.ERROR, "登录校验异常", e);
            return LoginResult.fail(Status.ERROR, "系统繁忙，请稍后再试"); // NFR-04
        }
    }

    private LoginResult verify(String username, String password) {
        Instant now = clock.instant();
        Attempt attempt = ATTEMPTS.computeIfAbsent(username, k -> new Attempt());
        if (attempt.lockedUntil != null) {
            if (now.isBefore(attempt.lockedUntil)) {
                return locked(now, attempt.lockedUntil); // AC2.3
            }
            attempt.reset(); // AC2.4
        }
        // 先算哈希再判断：账号存不存在耗时都一样，避免从响应时间猜出账号
        boolean passwordOk = encoder.matches(password, VALID_PASS_HASH);
        if (VALID_USER.equals(username) && passwordOk) {
            ATTEMPTS.remove(username); // AC2.5
            return LoginResult.success("TOKEN-" + clock.millis()); // AC1.1
        }
        attempt.failures++;
        if (attempt.failures >= MAX_FAILURES) {
            attempt.lockedUntil = now.plus(LOCK_TIME);
            return locked(now, attempt.lockedUntil); // AC2.2
        }
        return LoginResult.fail(Status.REJECTED, // AC1.2、AC1.4、AC2.1
                "账号或密码错误，还可尝试 " + (MAX_FAILURES - attempt.failures) + " 次");
    }

    private static LoginResult locked(Instant now, Instant until) {
        long minutes = (Duration.between(now, until).toMillis() + 59_999) / 60_000; // 向上取整
        return LoginResult.fail(Status.LOCKED, "账号已锁定，请 " + minutes + " 分钟后再试");
    }

    /** 仅供测试清空失败记录。 */
    static void resetAttempts() {
        synchronized (ATTEMPTS) {
            ATTEMPTS.clear();
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static final class Attempt {
        private int failures;
        private Instant lockedUntil;

        private void reset() {
            failures = 0;
            lockedUntil = null;
        }
    }
}

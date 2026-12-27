package com.demo;

import com.demo.LoginResult.Status;

/** 用户登录验证。预置凭证放在类内部常量里，模拟数据库。 */
public class LoginService {

    static final String VALID_USER = "admin";
    static final String VALID_PASS_HASH =
            "2YbFahm6b6rin3LhGQo2Yg==:5/MXmx0kewCUWERuJN4vaMHto+vOZCLz932QEpbyyWU=";

    private static final System.Logger LOG = System.getLogger(LoginService.class.getName());
    private static final int MAX_USERNAME = 32;
    private static final int MAX_PASSWORD = 64;

    private final PasswordEncoder encoder;

    public LoginService() {
        this(new PasswordEncoder());
    }

    LoginService(PasswordEncoder encoder) {
        this.encoder = encoder;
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
            return verify(username, password);
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.ERROR, "登录校验异常", e);
            return LoginResult.fail(Status.ERROR, "系统繁忙，请稍后再试"); // NFR-04
        }
    }

    private LoginResult verify(String username, String password) {
        // 先算哈希再判断：账号存不存在耗时都一样，避免从响应时间猜出账号
        boolean passwordOk = encoder.matches(password, VALID_PASS_HASH);
        if (VALID_USER.equals(username) && passwordOk) {
            return LoginResult.success("TOKEN-" + System.currentTimeMillis()); // AC1.1
        }
        return LoginResult.fail(Status.REJECTED, "账号或密码错误"); // AC1.2、AC1.4
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}

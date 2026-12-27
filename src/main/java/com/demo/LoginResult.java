package com.demo;

/** 登录结果：状态、Token（只有成功时非空）和给用户看的提示。 */
public final class LoginResult {

    public enum Status { SUCCESS, REJECTED, CAPTCHA_REQUIRED, LOCKED, INVALID_INPUT, ERROR }

    private final Status status;
    private final String token;
    private final String message;

    private LoginResult(Status status, String token, String message) {
        this.status = status;
        this.token = token;
        this.message = message;
    }

    static LoginResult success(String token) {
        return new LoginResult(Status.SUCCESS, token, "登录成功");
    }

    static LoginResult fail(Status status, String message) {
        return new LoginResult(status, null, message);
    }

    public Status getStatus() {
        return status;
    }

    public String getToken() {
        return token;
    }

    public String getMessage() {
        return message;
    }
}

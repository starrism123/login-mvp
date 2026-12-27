# 登录模块设计

## 1 范围

实现基线 v1.1 的 FR-01、FR-02、FR-04 和非功能需求。本期是类库加单元测试，没有网络服务和页面；§2 的 HTTP 契约是以后部署成服务时的约定，返回字段和 `LoginResult` 一一对应。

## 2 接口契约

`POST /login`，对应方法 `LoginService.authenticate(username, password, captchaId, captchaAnswer)`；不带验证码的两个参数版本保留。

请求字段：

| 字段 | 类型 | 必填 | 约束 |
|---|---|---|---|
| username | string | 是 | 1～32 个字符，不能全是空格 |
| password | string | 是 | 1～64 个字符，不能全是空格 |
| captchaId | string | 连续输错满 3 次后必填 | `GET /captcha` 返回的编号 |
| captchaAnswer | string | 连续输错满 3 次后必填 | 图片上的 4 位字符，不区分大小写 |

响应字段：

| 字段 | 类型 | 说明 |
|---|---|---|
| status | string | 见下表 |
| token | string 或 null | 只有 SUCCESS 时非空，以 `TOKEN-` 开头 |
| message | string | 给用户看的提示 |

| status | HTTP 状态码 | message | 对应 AC |
|---|---|---|---|
| SUCCESS | 200 | 登录成功 | AC1.1 |
| REJECTED | 401 | 账号或密码错误，还可尝试 n 次 | AC1.2、AC1.4、AC2.1 |
| INVALID_INPUT | 400 | 请输入账号 / 请输入密码 / 账号或密码过长 | AC1.3、AC1.5 |
| CAPTCHA_REQUIRED | 403 | 请输入正确的验证码 | AC4.2 |
| LOCKED | 423 | 账号已锁定，请 n 分钟后再试（n 向上取整，剩 14 分 59 秒显示 15） | AC2.2、AC2.3 |
| ERROR | 500 | 系统繁忙，请稍后再试 | NFR-04 |

`GET /captcha`，对应方法 `LoginService.newCaptcha()`：返回 `id` 和 120×40 的 PNG 图片。验证码一次有效，5 分钟过期。

`LoginService.login(username, password)` 是指导书要求的简化入口：成功返回 Token，其余一律返回 null。

## 3 时序图

```mermaid
sequenceDiagram
    actor U as 用户
    participant S as LoginService
    participant A as ATTEMPTS（失败计数）
    participant C as CaptchaService
    participant E as PasswordEncoder
    U->>S: authenticate(账号, 密码)
    S->>S: 校验非空和长度
    alt 输入不合法
        S-->>U: INVALID_INPUT，不计数
    else 输入合法
        S->>A: 查询锁定状态
        alt 仍在锁定期
            S-->>U: LOCKED，剩余时间
        else 已连续输错满 3 次，且验证码缺失或错误
            S->>C: verify(编号, 答案)，随即作废
            S-->>U: CAPTCHA_REQUIRED，不计数
        else 未锁定，验证码通过或不需要
            S->>E: matches(密码, 预置哈希)
            alt 账号和密码都正确
                S->>A: 清零
                S-->>U: SUCCESS，Token
            else 任意一个不对
                S->>A: 失败次数加 1，满 5 次则锁定
                S-->>U: REJECTED 或 LOCKED
            end
        end
    end
```

## 4 状态转换图

```mermaid
stateDiagram-v2
    [*] --> 未登录
    未登录 --> 未登录: 第 1、2 次输错 / 提示剩余次数
    未登录 --> 需要验证码: 第 3 次输错
    需要验证码 --> 需要验证码: 验证码不对（不计数）或第 4 次输错
    需要验证码 --> 登录成功: 验证码和账号密码都正确 / 计数清零
    未登录 --> 登录成功: 账号密码正确 / 计数清零
    需要验证码 --> 锁定: 第 5 次输错
    锁定 --> 锁定: 锁定期内任何尝试
    锁定 --> 未登录: 满 15 分钟 / 计数清零
    登录成功 --> [*]
```

## 5 安全设计

- 密码用 PBKDF2（HmacSHA256，12 万次迭代，16 字节随机盐）存成 `盐:哈希`，代码里没有明文。
- 账号不存在和密码错误返回同样的提示，计数和锁定规则也相同，避免别人试出哪些账号存在。

已知限制（极简实现的取舍，正式系统要改）：

| 限制 | 影响 | 正式系统怎么做 |
|---|---|---|
| 失败计数放在内存的 static Map 里 | 程序重启后清零 | 存数据库或缓存 |
| 不存在的账号也会被记录，条目数没有上限 | 用大量随机账号尝试时，内存会一直增长 | 给记录设过期时间和总数上限 |
| 计数和密码哈希在同一把锁里（`synchronized (ATTEMPTS)`） | 并发登录会排队；一次哈希在开发机上约 20 毫秒，自动审查的云端环境实测 143～212 毫秒 | 按账号分别加锁，哈希放到锁外 |

第三条的好处是判断和计数不会被并发打断，同一账号并发猜密码也绕不过 5 次上限。需求里没有并发指标，所以本期保留。

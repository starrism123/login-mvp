# login-mvp

《软件过程》综合项目实验：用户登录验证。重点是走完“需求 → 设计 → 编码 → 测试 → 缺陷 → 变更”的过程，代码保持最小。

| 内容 | 位置 |
|---|---|
| 需求基线 | [docs/requirements/srs.md](docs/requirements/srs.md) |
| 接口契约、时序图 | [docs/design/login-design.md](docs/design/login-design.md) |
| 业务代码 | `src/main/java/com/demo/` |
| 单元测试 | `src/test/java/com/demo/` |

运行测试：`mvn -B test`，覆盖率报告在 `target/site/jacoco/index.html`。

## 约定

- 分支：`feature/`、`fix/`、`docs/` 开头，末尾带 PingCode 工作项编号；`main` 只能通过 PR 合入（squash）。
- 提交：遵循 Conventional Commits，末尾带 `#LOGIN-n`。
- 基线：`req-baseline-v1.0`、`req-baseline-v1.1` 标需求，`v1.0`、`v1.1` 标代码。

# 贡献指南

## 先读

- [docs/design.md](docs/design.md)：视觉设计以这里为准，改设计先改文档。
- [docs/measurements.md](docs/measurements.md)：几何数值以这里为准，代码里不要另写一份不同的数字。

## 提交规范

- 默认分支 `main`；功能分支 `<type>/<kebab-name>`，例如 `feat/pill-overlay`。
- 提交标题用英文 Conventional Commits：`type(scope): summary`，type 取 `feat|fix|docs|test|chore|refactor|perf|ci|style|security`；正文可用中文。
- 一个问题一个提交，便于回滚。

## 构建与验证

代码尚未开始编写；加入 Gradle 工程后，本节会写明唯一的本地验证命令，CI 调用同一个命令。

## 安全

- **签名文件、`keystore.properties`、`*.jks` 永远不要提交**（已在 `.gitignore` 中排除）。
- 提交前先看 `git status`，不要用 `git add -A` 一把加入。
- 漏洞请按 [SECURITY.md](SECURITY.md) 私下报告。

## 许可证

提交即表示你同意以 [GPL-3.0](LICENSE) 授权你的贡献。

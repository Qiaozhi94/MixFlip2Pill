# MixFlip2Pill

小米 MIX Flip 2（代号 `bixi`）外屏增强的 LSPosed 模块：用一条**药丸形的线**把两颗后置镜头包起来，线条和两镜头之间的**竖条三角**组合显示时间、电量、步数等内容；同时提供外屏应用全屏去留白与输入法适配。

> **状态：设计已定稿，尚未开始编码。** 现在仓库里只有设计规格、实测数据和路线图，还没有可安装的 APK。

## 长什么样

- 摄像头上方：系统原生卡片（超级岛 / 小组件 / 常用应用），模组只调整卡片高度，不改卡片内容。
- 两颗镜头外：药丸线。左上、左下各有一段沿弧排的大号文字，线从字的断口出发，分别越过顶部、绕过底部到右侧中间。
- 两颗镜头之间：两个尖对尖的竖条三角，亮几根表示数值（例如电量）；左侧中间竖排精确值。
- 所有位置的内容、颜色（深色 / 浅色壁纸各一套）、字号都可以自定义。

交互式设计原型：[`docs/prototype/index.html`](docs/prototype/index.html)（下载后用浏览器打开）。

## 适用范围

| 项 | 要求 |
| --- | --- |
| 机型 | Xiaomi MIX Flip 2（`bixi`，2505APX7BC） |
| 系统 | HyperOS 4 |
| 框架 | 已 Root，LSPosed 支持 libxposed API 102 |

其他机型或系统版本不会安装任何 Hook。模块会 Hook 系统界面和外屏桌面，刷机或修改系统有风险，请先备份。

## 文档

| 文档 | 内容 |
| --- | --- |
| [docs/README.md](docs/README.md) | 文档索引与各文档负责的内容 |
| [docs/design.md](docs/design.md) | 设计规格（定稿） |
| [docs/measurements.md](docs/measurements.md) | 外屏与镜头的实测数据及测量方法 |
| [docs/roadmap.md](docs/roadmap.md) | 功能分批与开发顺序 |

## 致谢

- [jabe1122/MixFlip2Cover](https://github.com/jabe1122/MixFlip2Cover)（GPL-3.0）：外屏挂接方式、卡片锚定、输入法与全屏适配的思路来源。本项目从零编写，参考了它的实现思路。
- [yixing233/HyperDuo](https://github.com/yixing233/HyperDuo)：颜色设置的交互方式（深色 / 浅色背景分别配色 + 调色板）。
- 小米系统自带搜狗输入法的外屏候选栏素材：用于交叉印证镜头位置。

## 许可证

[GPL-3.0](LICENSE)。改版再分发时必须同样以 GPL-3.0 公开完整源码。

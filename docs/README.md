# 文档索引

每类信息只有一个负责的文档，其他地方只链接、不复制正文。

| 信息 | 唯一负责的文档 | 说明 |
| --- | --- | --- |
| 外屏、镜头、卡片的实测几何（像素坐标、半径、测量方法与误差） | [measurements.md](measurements.md) | 数值以这里为准；设计和代码引用这里 |
| 右列视觉设计（布局、线型、字号、颜色、内容目录） | [design.md](design.md) | 定稿规格；改设计先改这里 |
| 交互式原型 | [prototype/index.html](prototype/index.html) | 由 design.md 派生的可视化预览，不是规格来源；两者冲突时以 design.md 为准 |
| 功能范围、分批与开发顺序 | [roadmap.md](roadmap.md) | 做什么、先做什么 |
| 各版本的变化 | [releases/](releases/) | 每个版本一份，发布后不再改；当前进度以 roadmap.md 为准 |
| 许可证与致谢 | [../README.md](../README.md)、[../LICENSE](../LICENSE) | |

坐标约定（所有文档通用）：外屏物理像素，竖向正握，原点左上，x 向右、y 向下；外屏 1208 × 1392 px，520 dpi（3.25 px/dp），实测约 459.5 ppi（1 px ≈ 0.0553 mm）。角度从正上方开始顺时针计。

[中文](assets.md) · [English](assets.en.md) · [返回说明](README.md)

# 字体与插图

## 印刷层

图稿以 [WebP](../app/src/main/assets/almanac/illustrations) 保存。内置图像生成工具按逐幅文字描述创作新稿，原始资料只用于辨认题材、构图、字段和位置。新图保留生成尺寸，以质量 94 转码，APK 中的日历素材只包含这些图稿、离线数据和字体。黑白稿在绘制时按明暗转为当页油墨覆盖率，春牛图保留红绿双色。放大时会重新绘制图文。

| 资源 | 用途 |
| --- | --- |
| 以年内序号命名的 56 幅画 | 24 节气、纪念日、节日与正月初一至初三 |
| `early-autumn`、`drying-grain`、`cranes` | 与节日同页又独立取景的立秋、秋分、寒露小图 |
| `beasts-a`、`beasts-b` | 十二生肖，供两侧吉祥生肖和中间相冲图共用 |
| `signs-a`、`signs-b` | 十二星座，每幅六个独立图案 |
| `prayer`、`pasture` | 祈福／酬神人物和百岁图的春牛 |

[65 幅画的生成记录](illustrations.json) 按文件主名索引。提示词由 `prefixes[prefix]` 和 `prompt` 顺序拼接，前缀为空时只使用后者。`master` 和 `webp` 分别是生成稿和随包文件的 SHA-256。记录的宽高是实际像素。单元测试核对随包文件清单和摘要，设备测试解码检查像素尺寸。

[日期数字](../app/src/main/java/com/calendarmods/DateFigures.kt)、[农历和星期大字](../app/src/main/java/com/calendarmods/BlockType.kt)、[花纹与星座符号](../app/src/main/java/com/calendarmods/Ornaments.kt)、[灯笼、烟花与插图排布](../app/src/main/java/com/calendarmods/Illustrations.kt) 均使用 Android 图形路径或原生排版。春联、祈福牌和聚宝盆题字也独立排字。

## 字体

所有随包字体都从 Google Fonts 的 OFL 字体中提取本版所需字符，并重命名为 Almanac 系列。字号、字宽和纵横比例随栏目调整。

| 文件 | 字体来源 | 用途 |
| --- | --- | --- |
| Sans.ttf、Heavy.ttf | [Noto Sans SC](https://github.com/google/fonts/tree/main/ofl/notosanssc) 520、890 | 表格、英文和粗体标目 |
| Serif.ttf | [Noto Serif SC](https://github.com/google/fonts/tree/main/ofl/notoserifsc) 810 | 刊头、百岁图和部分小字 |
| Brush.ttf | [马善政楷体](https://github.com/google/fonts/tree/main/ofl/mashanzheng) | 民俗栏目、节日、春联 |
| Ink.ttf | [志莽行书](https://github.com/google/fonts/tree/main/ofl/zhimangxing) | 节气和风水题字 |

应用外围使用 Material 3 的主题、排版和组件。工具图标采用 Google Material Symbols Rounded 的 24 dp Android 矢量资源，删除 XML 的默认 tint，由 Compose Icon 根据组件状态着色。启动图标为自绘的自适应矢量图标，带单色层。

[第三方声明与许可](legal/third-party-notices.md)

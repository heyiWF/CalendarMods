[中文](README.md) · [English](README.en.md)

# 风生水起日历 2027

CalendarMods 的丁未年单主题版。全书含 365 张日页和一张百岁图，中文采用简体。无须登录或联网，适用于 Android 12 及以上。

<img src="docs/screenshots/day.png" width="260" alt="简体纸历和底部导航"> <img src="docs/screenshots/spring.png" width="260" alt="初一新年画"> <img src="docs/screenshots/year.png" width="260" alt="年历选日">

## 翻看日历

- **日历** 打开当天。左右滑动翻页，轻点切换全屏，双击或双指捏合放大，拖动查看细节。放大后轻点一次还原。长按或使用顶部的文字按钮，可阅读和复制当天条目。
- **年历** 可按月份、日期或当月插图跳转。顶部的今天按钮直接回到当天。
- **查找** 支持公历日期、节日、农历、神诞、宜忌及纸历正文。留空时列出 56 个插图页。试试「普庵祖师诞」「清明」「嫁娶吉日」或 `2027-10-01`。
- **百岁图** 收录丁未年春牛交节图、年盘和从一岁到一百岁的干支、生肖、公历年份对照。

<img src="docs/screenshots/landscape.png" width="800" alt="横屏分栏展示插图和通胜表格">

应用使用 Material 3 Expressive。紧凑窗口使用底部导航，宽屏使用可展开的侧边导航。外围界面跟随系统配色与明暗模式，纸张保持红绿双色印刷。横向空间充足时，日页上半部与下半部并排显示。

停在当天时，前台跨午夜自动换页，手动翻到其他日期则保留当前阅读位置。全屏时保持屏幕唤醒。系统日期早于或晚于 2027 年时，默认显示年初或年末。

## 版本范围

本版只收录 **2027 年**。四柱预测、今日吉数、选列的宜忌和风水短文等含逐日编排，现有规则不足以可靠还原其他年份。原书字迹模糊处依据同版重复字形、相邻日期和历法校核。插图依据画面内容重新创作，数字、文字与表格按版式绘制。

[校勘和构建说明](docs/README.md) · [图稿与字体](docs/assets.md) · [第三方声明](docs/legal/third-party-notices.md)

[反馈问题与建议](https://github.com/heyiWF/CalendarMods/issues) · 友情社区 [LINUXDO](https://linux.do)

## 安装与构建

默认应用 ID 为 `com.calendarmods.almanac2027`，可与原版 CalendarMods 共存。每次推送后，可在 [Build APK](https://github.com/heyiWF/CalendarMods/actions/workflows/android.yml) 对应分支的构建产物中下载调试包及校验值。

使用 Android SDK 37 和 JDK 25，在项目根目录执行以下命令。

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Windows 下使用 `.\gradlew.bat`。应用源代码沿用 [MIT 许可](LICENSE)。纸历条目反映原书的民俗记载。

[中文](README.md) · [English](README.en.md) · [返回项目](../README.md)

# 2027 年版校勘与验证

## 版本边界

应用只收录 2027 年 1 月 1 日至 12 月 31 日和一张百岁图。印本按立春更换年干支，在 2 月 4 日切换为丁未年，2 月 6 日为正月初一。纸历的时区、香港公众假期标记和潮汐时刻按书中所列保留。设备时区决定今天打开哪一页。

[全年数据](../app/src/main/assets/almanac/2027.json) 按公历日期逐行排列。农历、干支、二十八宿和建除十二神等可用历法交叉核对。每日选列的宜忌、吉星、四柱预测、今日吉数、择吉须知、风水短文和部分潮汐记录仍依赖本版内容。只靠历法无法推断其他年份的完整书稿。

| 核对项目 | 本版结果 |
| --- | --- |
| 365 日 | 81 张红页，其中 69 张带香港公众假期标志。其余 284 张为绿页 |
| 页面 | 56 张插图日页，309 张侧栏日页。正月初一至初三各有专版 |
| 节气 | 24 个节气，交节时刻和前一天的预告分别排版 |
| 条目 | 258 条运程，79 个嫁娶吉日，74 个开市吉日，3 个大扫除日 |
| 时辰 | 正月初一整版贺年，其余 364 张各有 12 格，按子至亥排列 |
| 百岁图 | 春牛交节图、流年说明、年盘及 1928 至 2027 年共 100 项对照 |

## 辨读与异文

- 字迹模糊处按同版其他日期的字形、相邻日期和可复算的规律推定。11 月 16 日的二十八宿及十二神采用「尾、建」，11 月 20 日采用「女、定」。10 月 20 日上缘缺失，根据同版人物与「吉日」的位置推定上方为「祈福」。保留印本神诞标记里的「旦」和栏目次序，查找时也接受「诞」。中文文字转为简体。
- [Tyme-Enhanced](https://github.com/heyiWF/tyme4ts-enhanced/commit/e84cb3c270d1ef355afbb0e93479d6b18f06a192) 的 `DayAlmanac.getHourFortunes('fengshui')` 可推算吉、中、凶。与本版逐格比较，4,368 格中 4,359 格一致。7 月 29 日、8 月 21 日、10 月 19 日共 9 格异文，日历保留印本值。完整对照见[逐日测试样本](https://github.com/heyiWF/tyme4ts-enhanced/blob/e84cb3c270d1ef355afbb0e93479d6b18f06a192/test/fixtures/fengshui-hours-2027.txt)。
- 农历十一月廿七的「普庵祖师诞」落在 1 月 4 日和 12 月 24 日。Tyme-Enhanced 将此日期列为地区神诞，另保留已有的七月廿一记录。
- [图稿与字体](assets.md) 记录插图重绘、字形和色版。每幅图的文字描述、像素和摘要见[图稿清单](illustrations.json)。排版以 1050 × 1374 为基准，放大时重新渲染文字和图形。

## 阅读界面

在 Android 15（API 35，x86_64）模拟器上检查了竖屏、横屏、浅色和深色模式。窄屏使用 Material 3 Expressive 底部导航，空间充足的宽屏可展开侧边导航。下图分别展示按「诞」查找印作「旦」的两条记录和红绿双色百岁图。

<img src="screenshots/search.png" width="260" alt="查找普庵祖师诞，显示 1 月 4 日和 12 月 24 日"> <img src="screenshots/century.png" width="260" alt="百岁图与春牛交节图">

## 构建和复查

[构建步骤](../README.md#安装与构建)使用 JDK 25 和 Android SDK 37。单元测试核对日期连续性、栏目、时辰、节气、检索、百岁图和图稿摘要。Lint 和两个调试 APK 的编译在推送时自动执行。设备测试另行运行。

```sh
adb install -r -t app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r -e printOnly true -e proofs all com.calendarmods.almanac2027.test/com.calendarmods.CalendarAcceptanceInstrumentation
adb shell am instrument -w -r -e uiOnly true -e rotate true com.calendarmods.almanac2027.test/com.calendarmods.CalendarAcceptanceInstrumentation
```

第一项用 Android 实际绘制整本日历，检查插图尺寸和页面上下区域的油墨，并在应用缓存 `proofs/` 下保存 PNG。第二项在已解锁的测试设备上操作导航、阅读、搜索和缩放，切换方向并用应用内测试时钟检查午夜翻页。结束时还原旋转模式和全屏偏好。设备系统时间不变。

[第三方声明](legal/third-party-notices.md) · [项目许可](../LICENSE)

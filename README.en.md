[中文](README.md) · [English](README.en.md)

# Feng Sheng Shui Qi 2027

This single-theme edition of CalendarMods presents all 365 pages of the 2027 Chinese tear-off almanac in simplified Chinese, plus its hundred-year chart. It works offline on Android 12 and later.

<img src="docs/screenshots/day.png" width="260" alt="Daily page and bottom navigation"> <img src="docs/screenshots/spring.png" width="260" alt="First day of the lunar year"> <img src="docs/screenshots/year.png" width="260" alt="Date picker">

## Reading the book

- **日历 · Daily page** opens on today. Swipe to change dates, tap for full screen, double-tap or pinch to zoom, then drag to pan. A tap resets the zoom. Long-press the paper or use the reading icon to select and copy text.
- **年历 · Year** offers a month index, date picker and the illustrated pages for that month. The today action returns to the current date.
- **查找 · Search** covers dates, festivals, deity observances, activities and printed text. An empty query shows all 56 illustrated pages. Try 普庵祖师诞, 清明 or `2027-10-01`.
- **百岁图 · Hundred-year chart** shows the spring ox, annual compass and a lookup table for nominal ages 1 through 100, including birth year and zodiac animal.

<img src="docs/screenshots/landscape.png" width="800" alt="Landscape spread with the illustration and almanac table side by side">

The Material 3 Expressive interface adapts to the window, system colors and light or dark mode. The red and green ink stays faithful to the paper edition. Wide windows show a navigation rail. On sufficiently wide pages the date and almanac table appear side by side.

While you are reading today's page, the book advances at midnight. Browsing another date keeps your place. Full screen keeps the display awake. Outside 2027 the reader starts at the nearest end of the book.

## Scope

This edition covers **2027 only**. The daily number selections, curated activities and editorial notes have no confirmed rule that reproduces the full book in other years. Faint passages were checked against recurring type, neighboring dates and calendar calculations. Illustrations are new interpretations of the printed scenes. Type and rules are rendered separately.

[Data and build notes](docs/README.en.md) · [Art and fonts](docs/assets.en.md) · [Third-party notices](docs/legal/third-party-notices.en.md)

[Issues and suggestions](https://github.com/heyiWF/CalendarMods/issues) · [LINUXDO community](https://linux.do)

## Build and install

The default application ID is `com.calendarmods.almanac2027` so you can install it alongside CalendarMods. Branch builds and SHA-256 checksums are available from [Build APK](https://github.com/heyiWF/CalendarMods/actions/workflows/android.yml).

With Android SDK 37 and JDK 25 installed, run these commands from the repository root.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows use `.\gradlew.bat`. Application code retains the [MIT license](LICENSE). Traditional almanac entries are reproduced as cultural records.

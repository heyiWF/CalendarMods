[中文](README.md) · [English](README.en.md) · [Project](../README.en.md)

# Notes and verification for the 2027 edition

## Scope

This edition covers January 1 through December 31, 2027 and a separate hundred-year chart. The printed year pillar changes to 丁未 on February 4 at the beginning of spring. Lunar New Year begins on February 6. Local device time selects the current page. The printed times, tides and Hong Kong public holiday marks stay with their original dates.

The [daily records](../app/src/main/assets/almanac/2027.json) are ordered by Gregorian date. The lunar calendar, sexagenary cycle, lunar mansions and twelve officers provide cross-checks. Editorial selections of activities, stars, readings, number sets, feng shui notes and tide entries depend on the book. A calendar calculation alone cannot reproduce all of these for other editions.

| Check | Result |
| --- | --- |
| 365 dates | 81 red pages, including 69 with Hong Kong public holiday marks, and 284 green pages |
| Layout | 56 illustrated pages and 309 with side notes. Dedicated layouts for the first three lunar days of the new year |
| Solar terms | 24 transitions with separate advance notices |
| Entries | 258 readings, 79 wedding days, 74 opening days, 3 cleaning days |
| Double hours | 12 cells from 子 through 亥 on each of 364 pages. Lunar New Year's Day has a full-page greeting |
| Chart | Spring ox, annual notes, compass and 100 rows of age information for 1928–2027 |

## Transcription

- Faded details were checked against recurring glyphs, nearby dates and calendar sequences. November 16 uses 尾 and 建, November 20 uses 女 and 定 for the mansion and officer. The missing top of the October 20 figure is inferred to read 祈福 from related compositions and the surviving 吉日 label. Simplified Chinese copy retains the printed 旦 for deity observances. Search also accepts 诞.
- [Tyme-Enhanced](https://github.com/heyiWF/tyme4ts-enhanced/commit/e84cb3c270d1ef355afbb0e93479d6b18f06a192) provides `DayAlmanac.getHourFortunes('fengshui')`. Its three grades agree with 4,359 of 4,368 printed cells. Nine cells across July 29, August 21 and October 19 differ. The app uses the printed grades. See the [reference table](https://github.com/heyiWF/tyme4ts-enhanced/blob/e84cb3c270d1ef355afbb0e93479d6b18f06a192/test/fixtures/fengshui-hours-2027.txt).
- Lunar month 11, day 27 falls on January 4 and December 24. Tyme-Enhanced includes this regional observance for Master Pu'an alongside the existing date in lunar month 7.
- [Artwork and fonts](assets.en.md) describes the new illustrations, lettering and inks. The [register](illustrations.json) lists prompts, dimensions and hashes. The layout uses a 1050 × 1374 coordinate grid. Zooming renders the text and artwork again at a higher resolution.

## Reader

The reader was checked in both orientations and in light and dark modes on an Android 15 emulator (API 35, x86_64). It uses a Material 3 Expressive bottom bar on smaller screens and an expandable rail when space permits. The screenshots show the two records printed with 旦 that match a search for 诞 and the red and green hundred-year chart.

<img src="screenshots/search.png" width="260" alt="Two observances for Master Pu'an on January 4 and December 24"> <img src="screenshots/century.png" width="260" alt="Hundred-year chart and spring ox">

## Build and verification

Follow the [build guide](../README.en.md) with JDK 25 and Android SDK 37. Unit tests cover date continuity, field counts, double hours, solar terms, search, the chart and illustration checksums. CI also runs lint and builds both debug APKs. Run device checks separately.

```sh
adb install -r -t app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r -e printOnly true -e proofs all com.calendarmods.almanac2027.test/com.calendarmods.CalendarAcceptanceInstrumentation
adb shell am instrument -w -r -e uiOnly true -e rotate true com.calendarmods.almanac2027.test/com.calendarmods.CalendarAcceptanceInstrumentation
```

The first pass renders the full book on Android, checks image dimensions and ink coverage in both halves of each page and saves PNG proofs under `proofs/` in the app cache. The second pass runs on an unlocked test device. It checks navigation, search, reading, zoom, rotation and midnight paging with an in-app clock. It restores rotation and the saved immersive preference. System time remains unchanged.

[Third-party notices](legal/third-party-notices.en.md) · [Project license](../LICENSE)

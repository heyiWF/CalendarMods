[中文](assets.md) · [English](assets.en.md) · [Documentation](README.en.md)

# Artwork and type

## Print layer

The [WebP assets](../app/src/main/assets/almanac/illustrations) were drawn with the built-in image generation tool from individual scene descriptions. The reference scans informed the subject, composition, transcription and layout. Each new master retains its native dimensions in the quality-94 WebP conversion. At render time, luminance determines ink coverage. The spring ox keeps its two-color palette. Zooming renders a fresh page at a higher resolution.

| File group | Use |
| --- | --- |
| 56 ordinal day numbers | Solar terms, commemorations, festivals and the three lunar New Year pages |
| `early-autumn`, `drying-grain`, `cranes` | Independent solar-term vignettes for three days shared with festivals |
| `beasts-a`, `beasts-b` | The twelve zodiac animals, reused in the margins and the clash diagram |
| `signs-a`, `signs-b` | Six Western astrology motifs on each sheet |
| `prayer`, `pasture` | The incense-bearing figure and the spring ox scene |

The [illustration register](illustrations.json) is keyed by filename stem. Concatenate `prefixes[prefix]` and `prompt` for the full prompt. If the prefix is null, use the prompt alone. The `master` and `webp` fields are SHA-256 hashes of the original generation and the shipped file. Width and height are actual pixels. Unit tests verify inventory and file hashes. A device test decodes the image headers.

Android drawing paths and live type produce the [numerals](../app/src/main/java/com/calendarmods/DateFigures.kt), [lunar and weekday lettering](../app/src/main/java/com/calendarmods/BlockType.kt), [ornaments and sign symbols](../app/src/main/java/com/calendarmods/Ornaments.kt) and [lanterns, fireworks and scene layout](../app/src/main/java/com/calendarmods/Illustrations.kt). The couplets and inscriptions on the New Year props are typeset separately.

## Fonts

The book uses renamed Almanac subsets of OFL fonts from Google Fonts.

| Files | Source | Use |
| --- | --- | --- |
| Sans.ttf, Heavy.ttf | [Noto Sans SC](https://github.com/google/fonts/tree/main/ofl/notosanssc) 520 and 890 | Tables, Latin letters and headings |
| Serif.ttf | [Noto Serif SC](https://github.com/google/fonts/tree/main/ofl/notoserifsc) 810 | Masthead, small print and the hundred-year chart |
| Brush.ttf | [Ma Shan Zheng](https://github.com/google/fonts/tree/main/ofl/mashanzheng) | Festivals and calligraphy |
| Ink.ttf | [Zhi Mang Xing](https://github.com/google/fonts/tree/main/ofl/zhimangxing) | Solar terms and the feng shui heading |

Material 3 provides the application theme, typography and controls. Google Material Symbols Rounded 24 dp Android vectors have their XML tint removed so Compose Icon can supply component colors. The adaptive launcher icon has custom vector artwork and a monochrome layer.

[Third-party notices](legal/third-party-notices.en.md)

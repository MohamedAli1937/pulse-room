# Pulse Room: Brand Stack (Notion style)

**Tagline:** See how your class is following, live.
**Stack line:** Kotlin Multiplatform: Android + Desktop, Ktor, Compose

## Logo
- Mark: black "R" speech bubble with a winking face (vectorized: `logo-mark.svg`).
- Never recolor to blue; the mark is always Ink `#191919` (or white on dark).
- Tile: white rounded square, 1.5px `#E9E9E7` hairline (`logo.svg`, `logo-dark-tile.svg`).
- Keep clear space of at least 1/4 of the mark's width.

## Palette
| Role | Light | Dark |
|---|---|---|
| Paper | `#FFFFFF` | `#191919` |
| Surface / sidebar | `#F7F6F3` | `#202020` |
| Border | `#E9E9E7` | `#373737` |
| Ink (primary) | `#191919` | `#FFFFFF` |
| Text | `#37352F` | `#E6E6E5` |
| Muted | `#787774` | `#9B9B9B` |

Accents (text / pastel fill): Blue `#2383E2`/`#DDEBF1`, Green `#0F7B6C`/`#DDEDEA`,
Orange `#D9730D`/`#FAEBDD`, Red `#E03E3E`/`#FBE4E4`, Purple `#6940A5`/`#EAE4F2`,
Pink `#AD1A72`/`#F5E0E9`, Yellow `#DFAB01`/`#FBF3DB`.

Live meter: Following = Green, Drifting = Orange, Lost = Red.

## Type
Inter. Title 700 with -2.5% tracking, body 400, labels 500.

## Shape & feel
Flat, no shadows, 1px hairlines, radii 4/6/8/12dp, pastel tag chips for metadata.

## Files
| File | Use |
|---|---|
| `icon-1024.png`, `icon-512.png` | Store / desktop icon |
| `icon.ico` | Windows (16 to 256) |
| `android-adaptive-background-1024.png` | Solid white layer |
| `android-adaptive-foreground-1024.png` | Mark inside the 66% safe zone |
| `android-adaptive-monochrome-1024.png` | Android 13+ themed icon |
| `banner-1280x400.png` (+ `.svg`) | Contest / repo banner |
| `logo.svg`, `logo-dark-tile.svg`, `logo-mark*.svg` | Vectors |
| `PulseRoomTheme.kt` | Compose Material 3 theme (light + dark) |

# Pulse Room: Brand Stack (Notion style)

**Tagline:** See how your class is following, live.
**Stack line:** Kotlin Multiplatform: Android + Desktop, Ktor, Compose

`brand/` is the single source of truth for visual identity. Do not add copies of these assets
elsewhere in the repository; the app copies listed below are generated from these masters.

## Logo

- Mark: black "R" speech bubble with a winking face (`logo-mark.svg`).
- Never recolor to blue; the mark is always Ink `#191919` (or white on dark).
- Tile: white rounded square, 1.5px `#E9E9E7` hairline (`logo.svg`, `logo-dark-tile.svg`).
- Keep clear space of at least 1/4 of the mark's width.

## Palette

| Role | Light | Dark |
|---|---|---|
| Paper | `#FFFFFF` | `#191919` |
| Surface / sidebar | `#F7F6F3` | `#202020` |
| Border | `#E9E9E7` | `#2F2F2F` |
| Ink (primary) | `#191919` | `#FFFFFF` |
| Text | `#37352F` | `#EBEBEA` |
| Muted | `#787774` | `#9B9A97` |

Accents (text / pastel fill): Blue `#2383E2`/`#DDEBF1`, Green `#0F7B6C`/`#DDEDEA`,
Orange `#D9730D`/`#FAEBDD`, Red `#E03E3E`/`#FBE4E4`, Purple `#6940A5`/`#EAE4F2`,
Pink `#AD1A72`/`#F5E0E9`, Yellow `#DFAB01`/`#FBF3DB`.

The app's selectable accent palette (Ocean, Teal, Violet, Orange, Rose, Forest) lives in
`shared/src/commonMain/kotlin/org/medali/pulseroom/ui/Theme.kt`.

Live meter: Got it = Green, Unsure = Amber, Lost = Red. A color-blind-safe variant
(Okabe–Ito) is available in Settings.

## Type

Inter, bundled as Compose resources:

| File | Weight | Used for |
|---|---|---|
| `shared/.../composeResources/font/inter_regular.ttf` | 400 | Body, labels |
| `shared/.../composeResources/font/inter_medium.ttf` | 500 | Labels, small titles |
| `shared/.../composeResources/font/inter_semibold.ttf` | 600 | Titles, headlines |
| `shared/.../composeResources/font/inter_bold.ttf` | 700 | Display, large headlines |

Typography is defined once in `PulseTheme` (`ui/Theme.kt`). Titles use -2.5% tracking; body text
uses 0 tracking. Add a new weight only when a style actually needs it.

## Shape & feel

Flat, no shadows, 1px hairlines, radii 4/6/8/12dp, pastel tag chips for metadata.

## Files and generated copies

| Master | Purpose | Copy used by the app |
|---|---|---|
| `icon-1024.png` | Archive / store master | Resized into `androidApp/src/main/res/mipmap-*/ic_launcher.png` and `ic_launcher_round.png` |
| `icon-512.png` | Desktop / store icon | `desktopApp/src/main/resources/icon.png` (byte-identical) |
| `icon.ico` | Windows icon (16–256) | `desktopApp/icons/icon.ico` (byte-identical) |
| `android-adaptive-background-1024.png` | Adaptive icon background layer | `androidApp/src/main/res/mipmap-nodpi/ic_launcher_background.png` (byte-identical) |
| `android-adaptive-foreground-1024.png` | Adaptive icon foreground, mark inside the 66% safe zone | `androidApp/src/main/res/mipmap-nodpi/ic_launcher_foreground.png` (resized) |
| `android-adaptive-monochrome-1024.png` | Android 13+ themed icon | `androidApp/src/main/res/mipmap-nodpi/ic_launcher_monochrome.png` (resized) |
| `logo-mark.svg` | Standalone mark | `shared/src/commonMain/composeResources/drawable/logo_mark.xml` (VectorDrawable) |
| `logo-mark-white.svg` | Standalone mark, white on dark | `shared/src/commonMain/composeResources/drawable/logo_mark_white.xml` (VectorDrawable) |
| `logo.svg` | Full lockup on a light tile | Not used at runtime; reference only |
| `logo-dark-tile.svg` | Full lockup on a dark tile | Not used at runtime; reference only |
| `banner-1280x400.png` / `.svg` | Contest / repository banner | Not used at runtime; reference only |
| `BRAND.md` | This document | — |

`logo.svg` and `logo-dark-tile.svg` are the light and dark variants of the same lockup. The two
`logo-mark` SVGs differ only in fill colour. The Android adaptive icon layers are referenced from
`mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`.

## Theme source

The Compose Material 3 theme lives in
`shared/src/commonMain/kotlin/org/medali/pulseroom/ui/Theme.kt`. The old standalone
`PulseRoomTheme.kt` has been removed; do not recreate it.

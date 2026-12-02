# Rehla design system and screen inventory

## Brand
Plum `#4A1D3F`, blush `#FCE7EE`, pink `#F48FB1` (from the logo). Layout inspiration: modern music
streaming apps; colours, artwork and content are Rehla's own.

## Tokens (`core/designsystem`)
| Role | Dark | Light | Token |
|---|---|---|---|
| Background | `#170A14` | `#FFFFFF` | `colorScheme.background` |
| Card | `#221020` | `#FBF3F6` | `Rehla.colors.card` |
| Elevated (nav, sheets) | `#2A1327` | `#FFFFFF` | `Rehla.colors.elevated` |
| Highlight / active | `#4A1D3F` | `#F5E4EC` | `Rehla.colors.highlight` |
| Primary text | blush | plum | `colorScheme.onSurface` |
| Secondary text | `#CDB3C2` | `#6F4F65` | `Rehla.colors.textSecondary` |
| Muted text | `#9C8293` | `#826576` | `Rehla.colors.textTertiary` |
| Accent (text-safe) | pink | `#B23C6E` | `Rehla.colors.accent` |
| Brand pink (decorative) | pink | pink | `Rehla.colors.brandPink` |
| Playback state | pink | `#B23C6E` | `Rehla.colors.playing` |
| Border / divider | `#3A2235` | `#EEDDE5` | `Rehla.colors.border`, `hairline` |
| Success / error | `#8FD3B0` / `#FF8A80` | `#2E7D57` / `#B3261E` | `Rehla.colors.success`, `colorScheme.error` |

All text pairs meet WCAG AA. Featured cards are always plum with blush text in both themes (they are artwork).

**Spacing** (`Space`): 4, 8, 12, 16, 24, 32, 48; page margin 20; section gap 28.
**Radii** (`Radius`): 8, 12, 16, 24, 32, pill. **Sizes** (`Size`): icons 18/24, touch 48, row artwork 56, tiles 132–148, featured card 220, nav bar 64.

**Type**: Manrope (Latin UI), Noto Sans Arabic (Arabic UI), Amiri Quran (Quranic text and Surah names, `RehlaType.surahName*`),
Noto Nastaliq Urdu (Urdu translation, `RehlaType.urdu`). Verse numbers use the ۝ end-of-ayah sign with Arabic-Indic digits.

## Components
Header, search field, avatar (calligraphic monogram), section header, featured carousel (5 distinct compositions),
Surah artwork/tile, reciter row, collection card, playlist card, compact track rows (3-row columns), play button,
favourite button (animated), play/pause morph, mini-player, floating navigation, track action sheet,
dialogs, progress ring, skeleton placeholders, empty and error states, snackbar messages.

## Screen inventory
| Area | Screens |
|---|---|
| Entry | App icon, splash, onboarding (welcome, language, name, reciters, location, method, ready) |
| Home | Header & greeting, category chips (All, Surahs, Reciters, Collections, Playlists, Juz, Recently played), featured carousel, discovery sections |
| Explore | Search, Surah list, reciter catalogue with filters, collection screens |
| Detail | Surah detail, reciter profile |
| Listening | Mini-player, full player, queue, speed, sleep timer |
| Reading | Quran reader, text & translation sheet, verse actions |
| Library | Library, downloads, favourite reciters/Surahs/recitations, history, playlists |
| Prayer | Prayer times, prayer settings, location |
| Settings | Settings, default reciter, credits, privacy, terms |
| Variants | Dark, light, Arabic (RTL), small screens |

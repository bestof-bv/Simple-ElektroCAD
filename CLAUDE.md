# Simple ElektroCAD — working rules

Kotlin app for the Belgian single-line diagram (*eendraadschema*) and situation plan (*situatieschema*),
checked against the AREI. One code base for Android and Windows, a static website and a Supabase backend
for PRO. The look is set in `DESIGN.md`: read it before you change anything visual.

## Project structure

| Path | What it is |
|---|---|
| `core/` | Pure JVM Kotlin: model, AREI check, calculations, drawing of sheets (PDF/DXF/SVG), offline description parser, i18n, PRO client. No UI. |
| `app/` | Android, Jetpack Compose + Material 3. Flavors `claude` and `nano`. UI in `app/src/main/java/com/simpleelektrocad/app/ui/`. |
| `desktop/` | Compose Desktop for Windows. **Reuses the app UI sources** (`sourceSets.main { kotlin.srcDir("../app/src/main/java") }`) and adds only the platform seam in `desktop/src/main/kotlin`. Launcher exe via launch4j, installers in `desktop/installer/` (Inno Setup + WiX). |
| `site/` | Static website (plain HTML + CSS, no build step), deployed by `.github/workflows/pages.yml`. |
| `supabase/` | Edge functions `pro` (Mollie subscription + AI proxy) and `count` (website visits and downloads), migrations, tests. |
| `docs/` | User manuals `manual-{nl,fr,en,ru}.md` + PDFs, screenshots in `docs/img/<lang>/`. |
| `tools/` | Helper scripts: `i18n_merge.py`, `manual/` (PDF build), `promo/` (promotional video from `PromoVideo.kt`: `voice.py`, then `make.py`; the website copy is `site/video/promo-nl.mp4`). |

Build and test:

```bash
./gradlew -q :core:test :desktop:test :app:compileClaudeDebugKotlin :app:compileNanoDebugKotlin
node --experimental-transform-types --no-warnings --test supabase/tests/*.test.ts
```

GitHub runs them on every push (`tests.yml`, `windows.yml`); `release.yml` tests again before it publishes.

## Claude Code in this repo

- Skills `.claude/skills/release` and `.claude/skills/manual`: the steps for a release and for the manuals, in order.
- Agent `translations`: compares NL, FR, EN and RU texts. Read-only; use it when asked or before a release with changed texts.
- Hook `.claude/hooks/siblings.py`: after a commit it names files that belong together but were left out (four manuals and
  their PDFs, three pages, the design tokens, the icons).
- `python3 tools/version.py [X.Y.Z]` shows or sets the version in the manuals and screenshots.

## Design tokens

One set of tokens, defined three times with the same names and values. Change all three together.

| Where | Format |
|---|---|
| `DESIGN.md` | Source of truth: value + role per token, light and dark |
| `site/css/tokens.css` | CSS custom properties with `light-dark()`: `--paper`, `--ink`, `--primary`, `--s4`, `--r-1`… |
| `app/.../ui/Theme.kt` | `object Tokens { val Paper = Color(0xFFFFFFFF) … }`, mapped into a Material 3 `lightColorScheme` (`EplanColors`) inside `ElektroTheme { }` |

```kotlin
// app: use the token or the Material role, never a raw colour
Text(tr("Ошибки"), color = Tokens.Error)
Surface(color = MaterialTheme.colorScheme.primaryContainer) { … }
```

```css
/* site: pages use names, never raw values */
.card{background:var(--paper);border:1px solid var(--rule);border-radius:var(--r-2);padding:var(--s4)}
```

There is no token pipeline (no Style Dictionary): when a Figma variable changes, edit the three files by hand.
Device groups use the IEC wire colours `Tokens.category(Category)` / `--wire-*`; red is only for errors.

## Mapping Figma to code

- Figma output (React + Tailwind) is a **reference**, not code to paste. The app is Compose, the site is plain HTML/CSS.
- Colours → the nearest token in `DESIGN.md`; never add a new hex value without adding a token for it.
- Spacing → the 4-based scale (`--s1`…`--s9` / 4, 8, 12, 16, 24, 32, 48, 64, 96 dp).
- Radius → `r-0` 0, `r-1` 2 px, `r-2` 4 px. Nothing rounder (the app icon is the only exception).
- Type → IBM Plex Sans on the site, the platform sans in the app, Plex Mono only for technical values (-F1, 16 A).
- App components: reuse what is in `ui/Common.kt` (`ChoiceField`, `AddBlockMenu`, `BlockIcon`, `severityColor`) and Material 3 components themed by `ElektroTheme`.
- Buttons come from `ui/Buttons.kt` (square, same names as Material); don't import the Material ones in `ui/`.
- Wide windows (`LocalWide`, from 840 dp: tablet on its side, Windows) use `SideLayout` in `ui/SidePanels.kt`: tools left,
  parameters right. Write a panel once and use it in both layouts; `Actions { }` wraps its buttons in a side panel and
  scrolls them on a phone. `WideLayoutTest` checks it (`WIDE_SHOTS=dir` saves pictures).
- Every user-visible string in the app goes through `tr("русский текст", args)` with a row in
  `core/src/main/resources/i18n/texts.tsv` (columns ru, nl, fr, en). `I18nTest` fails on missing or unused keys.

## Icons and assets

- **Device symbols** (socket, light, switch, breaker, RCD, appliances) are drawn in code, not image files:
  `TypeIcons.drawing(type)` in core, rendered by `BlockIcon(type)` through `ShapeRenderer`. The same symbols appear
  on the sheets. Never replace them with emoji or icon fonts.
- **Interface icons**: Material Icons (`compose.materialIconsExtended`), outlined style.
- **App icon** (website logo: amber bolt in an amber frame on `frame`): `app/src/main/res/drawable/ic_launcher.xml`,
  `desktop/installer/app.ico` (exe + installers), `desktop/src/main/resources/icon.png` (window),
  `site/img/icon-512.png` (favicon). Redraw all of them together.
- **Website images**: `site/img/*.webp`, real app screens and sheets; no stock photos, no CDN.
- **Manual images**: `docs/img/<lang>/NN_name.png` (screenshots per language; the Russian ones are in `docs/img/` itself), `docs/img/sN_*.jpg` (sheets, shared).

## User manual

Four languages with the same structure: `docs/manual-nl.md` (lead), `-fr`, `-en`, `-ru`. Change all four together.
The app opens `https://bestof-bv.github.io/Simple-ElektroCAD/manual/manual-<lang>.pdf` (`core/.../Manual.kt`);
`pages.yml` copies `docs/manual-*.pdf` there, `ManualTest` checks that every PDF exists.

Screenshots (desktop test, real UI with fake data):

```bash
./gradlew -q :desktop:test --tests '*ManualShots*' -PmanualShots=$PWD/docs/img/nl -PmanualLang=nl
```

The same test writes `marks.tsv` beside the pictures: where the numbered markers (1, 2, 3…) go. The numbers are those
of the first list on the sheet, so renumbering a list means changing `mark(n, …)` in `ManualShots.kt` too.

PDF (a set of A4 landscape sheets, look described in `DESIGN.md` → User manual):

```bash
python3 tools/manual/mk.py docs/manual-nl.md /tmp/nl.html
node tools/manual/pdf.js /tmp/nl.html $PWD/docs/manual-nl.pdf
```

- One `##`/`###` is one sheet; `<!-- page -->` in the markdown starts the next sheet. Look: `tools/manual/manual.css`.
- `pdf.js` picks the largest type that fits each sheet and fails when something runs off it: shorten the text or split the sheet.
- The version on every sheet comes from the version line under the title of the markdown.
- Drawing details (`docs/img/d_*.jpg`, `s7_*.jpg`) and the cover (`tools/manual/cover.svg`) are cut out of exported SVG sheets.

### Writing: plain language (*mensentaal*)

The readers are electricians and home owners, many of them beginners with the app. Write the way you would
explain it to someone next to you at the board.

- **Say what the reader does, then what happens.** "Tik op **Toepassen**. De app maakt de kringen." Not
  "Door middel van de knop Toepassen worden de kringen gegenereerd."
- **Short sentences**, one idea each; at most about 20 words. One step = one action.
- **Active voice, present tense, the reader as subject** (NL "u", FR "vous", EN "you", RU «вы»).
- **Everyday words first.** Say "breaker" before "-F1", "RCD" before "differentieel 30 mA type A".
  Explain a technical term the first time it appears, or link to the glossary.
- **Button names exactly as on the screen**, in **bold**, taken from `texts.tsv` and checked against the screenshot.
- **Why before how** where it helps: one sentence on what a step is for ("so that the inspector sees …").
- **No marketing, no filler**: no "simply", "easily", "powerful", "seamless". No passive "it is recommended".
- **Numbers and units as on the sheets**: 2,5 mm², 30 mA, € 9,99 (comma decimals in NL/FR/RU).
- **Warnings are rare and concrete**: what goes wrong and what to do.
- One screenshot per step where the screen changes; caption in alt text in the manual's language.
- Never mention API keys, internal limits or costs: users see only the price and their AI tokens.

## Rules that are easy to break

- Commit only on the working branch; no pull requests unless asked.
- No model identifiers in commit messages; functional model ids in code/config are fine.
- Secrets live only in Supabase secrets, never in the repo or in chat.
- Don't commit APKs or build output.

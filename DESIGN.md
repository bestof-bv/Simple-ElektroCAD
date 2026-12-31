# Simple ElektroCAD — design system

Direction: **industrial, like an EPLAN drawing sheet.** White paper, black lines, a grey drawing frame
with its grid, blue for numbers and links, red only for errors. Shapes are square and thin, like on
a drawing; colour is rare and always means something. Groups of devices use the IEC wire colours that
every electrician knows (brown, black, grey, blue, green).

Used by the app (Android and Windows: `app/.../ui/Theme.kt`) and the website (`site/css/tokens.css`).
The drawings themselves (PDF/DXF) already use these colours: INK, MUTED, ACCENT, ERROR, GROUP_1…8 (`Shape.Color`).

Not based on reference sites (the UXKIN library was not connected): it comes from the app's own sheets
and the existing brand colours #1565C0 and #F9A825.

## Colour

| Token | Light | Dark | Role |
|---|---|---|---|
| `paper` | #FFFFFF | #14181C | Page and sheet background, cards |
| `table` | #F3F4F5 | #0E1114 | App background behind sheets, alternate bands |
| `rule` | #D3D7DC | #2C333A | Hairlines: borders, dividers, grid of the frame |
| `rule-strong` | #8A939C | #5C6670 | Frame lines, input borders, disabled text on paper |
| `muted` | #555555 | #A3ABB3 | Secondary text, frame numbers, captions (= drawing MUTED) |
| `ink` | #111111 | #E8EAEC | Body text and lines (= drawing INK) |
| `frame` | #1E2328 | #0A0C0E | Top bars, navigation, footer, title-block header |
| `primary` | #1565C0 | #5B9BE8 | Buttons, links, selection, circuit numbers (= drawing ACCENT) |
| `primary-hover` | #0F4F99 | #82B4F0 | Hover / pressed primary |
| `primary-tint` | #E3EEFA | #15263A | Selected row, primary container |
| `signal` | #F9A825 | #F9B740 | Accent, sparingly: focus ring, the one key call-to-action on a dark bar, active tab marker |
| `on-signal` | #1A1200 | #1A1200 | Text on signal |
| `error` | #C62828 | #EF6B6B | AREI errors (= drawing ERROR) |
| `error-tint` | #FDECEC | #3A1717 | Background of an error message |
| `warning` | #EF6C00 | #FFA14D | AREI warnings |
| `success` | #2E7D32 | #66BB6A | Check passed, applied |

Device groups (blocks, schema legend) — IEC 60445 conductor colours, white text on all:

| Token | Value | Group |
|---|---|---|
| `wire-brown` | #6D4C41 | Supply: aansluiting, onderbord (L1) |
| `wire-green` | #4A7A23 | Protection: hoofdschakelaar, differentieel (PE) |
| `wire-blue` | #1565C0 | Circuit: automaat (N) |
| `wire-grey` | #5F6B73 | Control: schakelaars, teleruptor, modules (L3) |
| `wire-black` | #212121 | Consumers: stopcontacten, licht, toestellen (L2) |

Groups of lamps (cable plan) — one colour for the wires and the numbers of a switch and its lamps. The same colour on
every storey; after eight groups a colour comes back far from where it is used, the number (C.2–3) stays the name. No red and no accent blue, which
is the power cable:

| Token | Value | Colour |
|---|---|---|
| `group-1` | #1B8036 | green |
| `group-2` | #8E24AA | purple |
| `group-3` | #C45500 | orange |
| `group-4` | #007F86 | teal |
| `group-5` | #D02C8C | pink |
| `group-6` | #5D3A2E | brown |
| `group-7` | #80700A | olive |
| `group-8` | #1A237E | navy |

Circuit lines on the situatieschema (kringlijnen) are thin dashed arcs: the group colour from a switch to its lamps, accent blue
along the other points. When one circuit is looked at, the devices of the others are `rule-strong` (= drawing FAINT); in print none are.
The architect's plan (grondplan) lies below everything else, pale: 35 % for a picture, 50 % for lines.

Every cable and wire on a plan is **dashed** (3.2 pt, gap 3.4 pt, coloured); walls and symbols are solid black, furniture
dashed black, wet zones dotted black.

Contrast: every group colour on paper ≥ 4.5:1, ink on paper 18.9:1, muted on paper 7.5:1, white on every wire colour ≥ 4.9:1,
primary on paper 5.8:1.

## Typography

- **IBM Plex Sans** (400, 500, 600, 700) — everything. Engineering heritage, clear figures.
- **IBM Plex Mono** (500) — only for technical values that belong to a drawing: tags (-F1, A.1),
  ratings (16 A, 2,5 mm²), frame numbers. Never for headings or labels.
- App: the platform sans (Roboto / Segoe UI) with the same sizes; Plex is for the website.

| Token | Size / line height | Use |
|---|---|---|
| `display` | 48 / 1.05, 700 | Hero title (website) |
| `h1` | 36 / 1.1, 700 | Page / section title |
| `h2` | 28 / 1.15, 600 | Section title |
| `h3` | 20 / 1.25, 600 | Card / panel title |
| `body-lg` | 18 / 1.55 | Lead text |
| `body` | 16 / 1.55 | Body; lines ≤ 70 characters |
| `small` | 14 / 1.45 | Captions, help |
| `label` | 13 / 1.3, 600 | Field labels, frame cells (sentence case) |

## Spacing

4-based: 4 · 8 · 12 · 16 · 24 · 32 · 48 · 64 · 96. Content width 1200px, gutter ≥ 16px,
sections 64–96px apart on the website, 16px padding in app panels.

## Shape and depth

- Radius: `r-0` 0 (sheets, frames, title blocks, tables), `r-1` 2px (buttons, inputs, chips),
  `r-2` 4px (cards, dialogs, phone screenshots). Nothing rounder.
- Borders do the work: 1px `rule` for cells, 2px `frame`/`rule-strong` for frames.
- One shadow: `sheet` = 0 1px 2px #0000001F, 0 8px 24px #00000014 — for a drawing lying on the table.

## Components

- **Buttons**: primary = `primary` fill, white text, r-1, 44px high; hover `primary-hover`;
  secondary = 1px `rule-strong` border, `ink` text; quiet = text only in `primary`.
  Focus: 2px `signal` outline, 2px offset. Disabled: `rule` fill, `rule-strong` text.
  On a `frame` bar the single main action may be `signal` with `on-signal` text.
- **Links**: `primary`, underlined on hover.
- **Inputs**: `paper`, 1px `rule-strong` border, r-1, label above in `label` style; focus border
  `primary`; error border and text `error`.
- **Cards / panels**: `paper`, 1px `rule`, r-2, no shadow. Groups of cards share borders like the
  cells of a title block instead of floating apart.
- **Title-block strip**: a row of cells with a small `muted` caption above a value — used for key
  facts (website) and the selection panel (app).
- **Frame ruler**: column numbers 1…10 / row letters A…F in `muted` mono 12px along a hairline —
  the signature motif, used once per page (website hero).
- **Navigation / top bar**: `frame` background, white text, active item marked by a 3px `signal`
  underline. App bottom bar (phone): `paper`, active item `primary` with `primary-tint` pill. In a wide window the
  five tabs stand in the top bar and the bottom bar is gone.
- **Side panels** (app, from 840dp wide): nothing lies over the drawing. Left the tools (248dp): storey, tools,
  components in groups with their IEC symbol, circuits. Right the properties of the selection (288dp). `paper`, a 1px
  `rule` line towards the drawing, no shadow, a 44px title row with a chevron that folds the panel to a strip.
  Buttons go on in the next line, never sideways out of the panel. Zoom buttons in the bottom right corner of the drawing.
  Below 840dp the tools are above and the properties below the drawing.
- **Tiles**: symbol above a name of at most 3 lines, two in a row, 1px `rule`, r-1; chosen = `primary-tint` with a
  `primary` border. A group header is `table` with a 4px strip in the colour of the device group and a count.
- **Messages**: error = `error-tint` background, 3px left border `error`; warning likewise in
  `warning`; no rounded pastel boxes.
- **Footer**: `frame`, `muted`-on-dark text.

## Imagery and icons

- Icons: the app's own IEC symbols (socket, light, switch, breaker, RCD, appliance pictograms) drawn
  in line, 1.3–1.5px, `ink` on `paper` — never emoji. Interface icons: Material Symbols outlined.
- Screenshots: real app screens, 1px `rule` border, r-2; drawing sheets with the `sheet` shadow.
- No gradients, glass or stock photos. A single flat `frame` band carries the hero.

## User manual

The manual (`docs/manual-*.pdf`) is a set of A4 landscape drawing sheets, like the sheets the app prints. One step is one sheet.

- **Cover**: a real single-line diagram inside the frame ruler; the title stands in a `frame` title block with the
  app icon and a `signal` line on top. The only other dark sheet opens "First project": nine steps as nine circuits on a busbar.
- **Foot of every sheet**: a title block with manual, chapter, topic, version and sheet number.
- **Pictures and text**: text on the left in Plex Sans 9–12pt, pictures on the right, as large as the sheet allows.
- **Numbers**: a white number on a `primary` square (2px radius). The same number stands before the step in the text
  and beside the button on the screenshot; that link is their only use.
- **Second sheet of a step**: the same heading in `rule-strong`.

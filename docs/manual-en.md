# Simple ElektroCAD — beginner's manual

*Version 1.0.3 and later · Android and Windows 10/11 · [Nederlands](manual-nl.md) · [Français](manual-fr.md) · [Русский](manual-ru.md)*

Simple ElektroCAD helps you draw the Belgian **single-line diagram** (*eendraadschema*) and the
**situation plan** (*situatieschema*) of a house or apartment, checks them against the rules of the
AREI (Belgian wiring regulations) and prints a complete set of A3 sheets (PDF, or DXF for AutoCAD).

This manual takes you by the hand: first the installation, then a tour of a ready-made example
(9 steps, about 20 minutes), then how to start a project of your own. At the end: a reference and a
glossary.

> The check in the app is a simplified model of the AREI for homes. It helps the designer, but it does
> not replace the regulations or the inspection (*keuring*).

> **Language.** The app speaks Dutch, French, English and Russian: **⋮ → Язык · Taal · Langue · Language**.
> On first start it picks the language of the device. The drawings themselves (PDF/DXF) are always in
> Dutch, as are the names in the bundled examples (Keuken, Gelijkvloers…). The buttons in this manual are
> named as in the English version.

<img src="img/en/17_language.png" width="250" alt="Choosing the language">

## Contents

- [What you need](#what-you-need)
- [Installation](#installation)
- [The screen](#the-screen)
- **First project, step by step**
  [1 Example](#step-1-open-an-example) · [2 Properties](#step-2-project-properties-and-your-details) ·
  [3 Schema](#step-3-the-schema) · [4 Blocks](#step-4-blocks-add-a-socket) ·
  [5 Plan](#step-5-the-situation-plan) · [6 Board](#step-6-the-board-view) ·
  [7 Check](#step-7-the-arei-check) · [8 Description](#step-8-schema-from-a-description) ·
  [9 PDF](#step-9-print-a-pdf)
- [A project of your own from scratch](#a-project-of-your-own-from-scratch)
- [PRO: AI with a subscription](#pro-ai-with-a-subscription)
- [Reference](#reference)
- [Glossary](#glossary)
- [Frequently asked questions](#frequently-asked-questions)

---

## What you need

- A phone with Android 8.0+ **or** a computer with Windows 10/11 (64-bit).
- For Windows: the free **Java 17+** (see below where to find it).
- Internet only to download the app and for the AI functions (PRO). Everything else works offline.
- Useful: a plan of the house with the room sizes, and a list of what goes where
  (sockets, lights, appliances).

---

## Installation

### Android

1. On the phone, open the **Releases** page of the project on GitHub.
2. Download `SimpleElektroCAD-<version>.apk`. If you have a recent phone with Gemini Nano (Pixel 9/10,
   Galaxy S25/S26 and others), you can also take `SimpleElektroCAD-Nano-<version>.apk`: AI on the phone
   itself (with [PRO](#pro-ai-with-a-subscription)).
3. Open the downloaded file. Android asks whether installing from this source is allowed — allow it.
4. The **Simple ElektroCAD** icon appears among your apps.

### Windows 10/11

1. **Java.** Not sure it is there? Install it:
   [Adoptium Temurin JRE 21](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21)
   → choose **JRE** and the **.msi** file → install it like any program.
2. From the **Releases** page download `SimpleElektroCAD-Setup-<version>.exe` (the simplest) or the `.msi`.
3. Run it. If Windows shows the blue SmartScreen window: **More info → Run anyway**
   (the installer is not signed, that is normal).
4. If it finds no Java, it offers the download page. The Start menu gets **Simple ElektroCAD** and the
   link **Download Java**; the desktop gets a shortcut.

---

## The screen

<table><tr>
<td width="40%"><img src="img/en/01_start.png" width="300" alt="Empty project on the phone"></td>
<td>

On first start an empty project «Mijn woning» opens.

- **At the top:** the project name, the arrow **↶ Undo** and **⋮ Menu**.
- **Under the title** (on the Schema tab): **Boards**, **Overview**, paging **‹ 1/3 ›**.
- **In the middle:** the drawing sheet. Zoom and pan with two fingers.
- **At the bottom, five tabs:**
  - **Schema** — the single-line diagram;
  - **Plan** — the situation plan;
  - **Board** — what the board looks like from the front;
  - **Blocks** — the schema as a list, for editing;
  - **AI** — description, check, calculation. The red dot with a number = number of errors.

The project is saved automatically — there is no «Save» button.

</td></tr></table>

On Windows everything is the same, only wider; zoom with the mouse wheel, pan by dragging:

<img src="img/en/13_windows.png" width="720" alt="Program window on Windows">

---

## First project, step by step

### Step 1. Open an example

<table><tr>
<td width="33%"><img src="img/en/02_menu.png" width="250" alt="Menu"></td>
<td width="33%"><img src="img/en/04_examples.png" width="250" alt="Examples"></td>
<td>

1. Tap **⋮** (menu) at the top right.
2. Choose **Example schemas**.
3. Tap **House with floor plan**.

The example already has a schema, a floor and a board — ideal for trying everything out.
Nothing can go wrong: you undo every action with **↶**.

</td></tr></table>

### Step 2. Project properties and your details

<table><tr>
<td width="33%"><img src="img/en/03_project.png" width="250" alt="Project properties"></td>
<td width="33%"><img src="img/en/03b_project_installer.png" width="250" alt="Installer details"></td>
<td>

**Project properties**. This goes into the title block of every sheet and onto the title sheet:

- **Name** — e.g. «ALGEMEEN BORD»;
- **Installation address**, **Customer** and their address;
- **Board number**;
- **Installer**: company, address, **VAT number (BTW)**, **Phone**, e-mail;
- **Drawn by** — your initials, **Date**.

Further down (scroll) are the supply details: **earthing system** (in Belgium usually TT), **Ra** of the
earth electrode, **Ik max** from the grid operator. If you don't know them, leave them as they are.

Tap **Save**.

</td></tr></table>

### Step 3. The schema

<table><tr>
<td width="33%"><img src="img/en/05_schema.png" width="250" alt="Schema"></td>
<td width="33%"><img src="img/en/06_schema_edit.png" width="250" alt="Editing a breaker"></td>
<td>

Tab **Schema** — single-line diagram in EPLAN style. Spread two fingers to zoom in.

**Tap a breaker** — a panel appears at the bottom:

- **− 20 A +** — rated current of the breaker;
- **− 2.5 mm² +** — cable cross-section;
- curve, poles, cable length;
- a line of figures: Ib, Iz, **ΔU** (voltage drop), Ik;
- **All properties**, **Add**, 🗑 delete.

Everything is recalculated at once. Try setting the cross-section to 1.5 mm² — the breaker turns red
(error) and the number on the **AI** tab goes up. Back with **↶**.

**‹ 1/6 ›** — paging; **Overview** — a compact view instead of the A3 sheet.

</td></tr></table>

### Step 4. Blocks: add a socket

<table><tr>
<td width="33%"><img src="img/en/07_blocks.png" width="250" alt="Blocks"></td>
<td>

Tab **Blocks** shows the schema as a list: supply **TELLER** (meter) → **main RCD** → circuits
**A Keuken, B Living…** → points **A.1, A.2…** (sockets, lights).

- **+** to the right of a line — add a block inside it. E.g. **+** at the circuit «Keuken» → socket.
  The app only offers what is allowed there.
- **⋮** — block menu: up / down, duplicate, rename, move to…, delete, all properties.
- **⠿** on the left — grab the block and drop it elsewhere (another circuit, another RCD).
- Pencil by the board name — rename the board; **+ Board** — add another board.

</td></tr></table>

On Windows the same in a wide window:

<img src="img/en/16_windows_blocks.png" width="720" alt="Blocks on Windows">

### Step 5. The situation plan

<table><tr>
<td width="33%"><img src="img/en/08_plan.png" width="250" alt="Plan on the phone"></td>
<td>

Tab **Plan**. The buttons at the top:

- **Gelijkvloers** — the floor (menu: new floor, rename, delete);
- **+ Room** — a new room (name, width, depth), then doors and windows in its menu;
- **Select** — choose and drag: tap a room first, then drag it
  (by an edge or corner = change the size);
- **Place** — sockets, lights, switches: **each tap = a new point**;
  sockets and switches snap to the wall by themselves;
- **Furniture** — cupboard, table, bath, shower, washbasin (dashed, not in the schema).

Before placing, choose a **circuit** (e.g. «A Keuken») — the point goes into it. If you choose a
**group (RCD)**, the app makes a new breaker with the right cable itself.

</td></tr></table>

<img src="img/en/14_windows_plan.png" width="720" alt="Plan on Windows">

Look at the bathroom: around the bath and the shower there is a dashed line **V1 / V2**. Those are the
wet zones of the AREI: a socket or switch inside them is an error.

### Step 6. The board view

<table><tr>
<td width="33%"><img src="img/en/09_board.png" width="250" alt="Board"></td>
<td>

Tab **Board** — what the board looks like from the front: DIN rails, devices at their real width, labels.

- The enclosure is chosen automatically (Hager Volta, Gamma, Vega, Vega D); pick another with the button
  at the top (**Gamma 2×13**).
- **Tap a device** — move it left/right, a row up/down, insert a spare.
- **Auto** — restore the automatic layout.

New circuits from the schema appear in the board by themselves.

</td></tr></table>

<img src="img/en/15_windows_board.png" width="720" alt="Board on Windows">

### Step 7. The AREI check

<table><tr>
<td width="33%"><img src="img/en/11_ai_errors.png" width="250" alt="AREI check"></td>
<td width="33%"><img src="img/en/12_schema_errors.png" width="250" alt="Errors on the schema"></td>
<td>

For this, open the example **Errors to check** via ⋮ → Example schemas.

On the **AI** tab scroll to **AREI check**: the number of errors and warnings, and below it every
finding in plain words. E.g. «Circuit C: washing machine — 30 mA RCD required».

- the blue link under the finding (**Move the circuit under a 30 mA RCD**) — fix that one thing;
- **Show** — go to that place on the schema (marked in red);
- **Fix everything automatically**.

Tap «Fix everything automatically» and look at the schema. Not right? **↶**.

</td></tr></table>

### Step 8. Schema from a description

<table><tr>
<td width="33%"><img src="img/en/10_ai.png" width="250" alt="Description"></td>
<td>

At the top of the **AI** tab is **Schema description**. You don't have to draw, you can write:

> Kitchen: 6 sockets, hob, oven, dishwasher; Bathroom: 2 lights, 1 socket

and tap **Apply (offline)**. The app makes the circuits, breakers, RCDs and cables according to the
AREI itself. You may write in English, Dutch, French or Russian.

- «Garage: +2 sockets» — add to what is there; «-1 light» — take away.
- **Schema now** — your schema as text; **Edit as text** — change it and apply again.
- **Example** — fill in a sample text.
- **With Claude** — understands free text in any of the app's languages («two double sockets by the
  kitchen window…»). This is a [PRO](#pro-ai-with-a-subscription) function. In the Nano version:
  **With Gemini Nano**, also with PRO.

Further down this tab: **Board schema from a photo**, **Circuit calculation**, **Phase distribution**,
**Boards and materials**.

</td></tr></table>

### Step 9. Print a PDF

**⋮ → Export PDF (EPLAN A3, all sheets)**. On the phone «Share» opens (mail, Drive, print), on Windows
the «Save as» window. The PDF holds the complete set:

| | |
|---|---|
| <img src="img/s1_titelblad.jpg" width="340" alt="Title sheet"> | **Title sheet** (*titelblad*) — before the schema of every board and sub-board: address, customer, installer with VAT number and contact, supply details, list of sheets. |
| <img src="img/s2_eendraadschema.jpg" width="340" alt="Single-line diagram"> | **Single-line diagram** (*eendraadschema*) — with designations (-Q0, -FD1, -F1…), cables and point numbers. |
| <img src="img/s3_situatieschema.jpg" width="340" alt="Situation plan"> | **Situation plan** (*situatieschema*) — floor with points, wet zones, table «Overzicht punten» and legend. |
| <img src="img/s4_bordaanzicht.jpg" width="340" alt="Board view"> | **Board view** (*bordaanzicht*) — front view of the board with occupancy and spares. |
| <img src="img/s6_stuklijst.jpg" width="340" alt="Parts list"> | **Parts list** (*stuklijst*) — devices, points, metres of cable, enclosure. |
| <img src="img/s5_berekeningen.jpg" width="340" alt="Calculations"> | **Calculations** (*berekeningen*) — per circuit: Ib, In, Iz, ΔU, Zs, Ik. |

At the bottom of every sheet is the title block with your details (step 2) and «Blad n / N».

Also in the menu: **DXF** (all sheets for AutoCAD), **SVG** (current sheet), **Bill of materials (CSV)**
(parts list for Excel), **Export project (JSON)**.

---

## A project of your own from scratch

1. **New project**.
2. **⋮ → Project properties** — address, customer, your details (step 2).
3. **AI → Schema description** — list the rooms and appliances, **Apply (offline)**.
   That is the quickest way to a first schema.
4. **Plan → + Room** for every room (name, sizes), then doors and windows.
5. **From the schema** — place the points from the schema; extra points with **Place**.
6. **Schema / Blocks** — check rated currents, cables and lengths.
7. **AI → AREI check** — until «Errors: 0».
8. **Board** — check the layout and the enclosure.
9. **⋮ → Export PDF.**

Need another board (garage, apartment, sub-board on a floor)? **Schema → Boards → Add board…**:
a *sub-board* is fed from a circuit of another board, a *separate supply* has its own meter.

---

## PRO: AI with a subscription

Everything you saw above — schema, plan, board, AREI check, PDF and DXF — is and stays **free**.
**PRO** adds the AI:

- **With Claude** (step 8): a schema from free text;
- **Board schema from a photo**: a schema from a photo of an existing board;
- **Schema analysis** by the AI.

The AI runs through the Simple ElektroCAD server while your subscription is active.

| | |
|---|---|
| Price | **€9.99 excl. VAT per month** (you pay €12.09 incl. 21% VAT) |
| Payment | through Mollie: Bancontact, iDEAL, card; then automatically every month |
| Cancel | at any time in the app; PRO keeps working until the end of the paid month |

### Starting PRO, step by step

<table><tr>
<td width="50%"><img src="img/en/18_pro.png" width="250" alt="PRO: sign in"></td>
<td width="50%"><img src="img/en/19_pro_active.png" width="250" alt="PRO active"></td>
</tr></table>

1. **⋮ → PRO**. The window shows what PRO does and the price.
2. Enter your **e-mail** and tap **Get code**. No password needed.
3. Open the e-mail from Simple ElektroCAD, type the **6-digit code** and tap **Sign in**.
   (No e-mail? Look in the spam folder. **Other e-mail** takes you back.)
4. Tap **Get PRO · € 9,99 excl. VAT per month**. The browser opens Mollie's payment page.
5. Pay. You then see the «Thank you» page; go back to the app.
6. Tap **Refresh status**. It now says in green **PRO active, next renewal …**.

On the **AI** tab the buttons with Claude work straight away. Without PRO, the tab shows the box
**AI — in the PRO version** with the button **About PRO**, and a Claude button opens the PRO window.

### AI usage

In **⋮ → PRO** you see **AI this month: … tokens**: how much text the AI read and wrote for you this
month (a token is roughly a syllable). The counter starts again on the 1st of the month. A schema from
a description usually takes a few thousand tokens.

The subscription covers normal use. With unusually heavy use the AI may refuse until the 1st of the next
month; the rest of the app keeps working as usual.

### Cancel and sign out

- **Cancel subscription** → **Yes, cancel**. Mollie charges nothing more; PRO works until the date shown
  in the window. Later you can **Get PRO** again.
- **Sign out** — signs this device out. Your subscription goes on; sign in with the same e-mail to use it
  on another device (phone or Windows).

### If something doesn't work

| What you see | What to do |
|---|---|
| «Payment not confirmed yet» | Wait a minute and tap **Refresh status**. |
| «The payment failed» | Tap **Get PRO** again and pay again. |
| The AI says this month's usage is used up | Wait until the 1st of the month. |
| «Sign in again» | **⋮ → PRO**, ask for a new code. |
| No internet | The AI doesn't work; everything else does. |

---

## Reference

### Menu ⋮

| Item | What it does |
|---|---|
| Project properties | Name, addresses, customer, installer (address, VAT, phone, e-mail), board number, earthing, Ra, Ik max, Zs of the grid. |
| New project | Empty project (the previous one comes back with ↶). |
| Example schemas | 4 examples: apartment building, house, schema with errors, house with floor plan. Fictitious data. |
| Export PDF / DXF / SVG | Drawing sheets. |
| CSV | Parts list for Excel. |
| JSON | Backup and moving to another device. |
| Check profile | Limits of the check (ΔU, sockets per circuit, spares…), presets AREI and Strict. Can only make the AREI stricter. |
| PRO | Sign in with a code by e-mail, take or cancel the subscription, status and this month's AI tokens. |
| Язык · Taal · Langue · Language | Language of the app: Nederlands, Français, English, Русский. |
| User manual (PDF) | Opens this manual in the language of the app. |
| Check for updates | Compares with the latest version on GitHub and gives the link to the right file (APK or Windows installer). This also happens by itself, once a day at start-up. |

### What the app checks

- RCD ≤ 300 mA at the supply; 30 mA for bathroom, washing machine, dryer and dishwasher, wet zones and
  outdoor points; with Ra 30–100 Ω, 30 mA on all circuits.
- At most 8 sockets per circuit; socket circuits at least 2.5 mm² and at most 20 A.
- The cable cross-section suits the breaker, taking the installation method into account (conduit,
  bundle, temperature).
- Heavy appliances on their own circuit; charging point on an RCD of type A/B.
- Voltage drop ΔU ≤ 3% for lighting and 5% for the rest.
- Short-circuit current large enough to trip the breaker; breaking capacity Icn ≥ Ik max.
- Wet zones V1/V2 and the splash zone of the washbasin; outdoor points.
- Load of the supply, space and spares in the board.

### Good to know

- **Icons** — in the Blocks list, in the **+** menu and when placing on the plan every device shows its
  symbol: socket, light, switches as on the situation plan, appliances with their icon, breaker and RCD
  as on the single-line diagram.
- **Double socket** = one point: select the point on the plan → **+ socket**.
- **Free placement** on the plan — a point not on the wall (e.g. a light in the middle of the room).
- **Outdoors** you can place points too: near the façade they go on the outside wall, further away they
  stand free (garden, terrace); those circuits must be on 30 mA.
- **Point to another circuit** — select the point on the plan and choose another circuit in the menu.
- **Two-way and intermediate switch** are in the list of devices.
- **Board component** (contactor, time relay, surge protection) — enter the width in modules yourself.

---

## Glossary

The app and the drawings use the Belgian (Dutch) terms. Here is what they mean.

| Term | Meaning |
|---|---|
| **Eendraadschema** | Single-line diagram: every circuit drawn with one line. Required for the inspection. |
| **Situatieschema** | Situation plan: the rooms with the position of the points. |
| **AREI / RGIE** | General Regulations on Electrical Installations (Belgium). |
| **Keuring** | Inspection of the installation by an accredited body. |
| **Kring** | Circuit: one circuit from a breaker, e.g. all kitchen sockets. Letter A, B, C… |
| **Automaat** | Circuit breaker of a circuit (-F1, -F2…). |
| **Differentieel** | Residual current device, RCD (-FD1, -FI1…): 300 mA at the supply, 30 mA for wet rooms. |
| **Hoofdschakelaar** | Main switch (-Q0). |
| **TELLER** | Meter, the connection to the grid. |
| **(Onder)verdeelbord** | (Sub-)distribution board, consumer unit. |
| **Bordaanzicht** | Front view of the board. |
| **Stuklijst** | Parts list, bill of materials. |
| **Punt** | One connection point: socket, light, switch. Number A.1, A.2… |
| **ΔU** | Voltage drop in the cable, in %. |
| **Ib / In / Iz** | Load current / rated current of the breaker / current-carrying capacity of the cable. |
| **Ik, Zs** | Short-circuit current and loop impedance — they decide whether the breaker trips in time. |
| **TT, Ra** | Earthing system (in Belgium usually TT) and resistance of the earth electrode. |
| **BTW** | VAT number of the company (BE 0123.456.789). |

---

## Frequently asked questions

**Something went wrong — how do I undo it?** The **↶** button at the top undoes actions one by one.

**Where is the project stored?** Automatically, on the device. For a copy: **⋮ → Export project (JSON)**;
open it on another device with **Import project (JSON)**.

**Why is the socket in the bathroom red?** It is in wet zone V1/V2 or the circuit has no 30 mA RCD. Move
the point on the plan or tap «Fix» on the **AI** tab.

**Are the schema and the plan two separate things?** No, one model: a point on the plan is a device of the
schema. The **From the schema** button on the plan places devices that are not on the plan yet.

**Why are there fewer sheets on the screen than in the PDF?** Title sheets are only in the PDF and DXF.

**Windows: the app does not start.** Java 17+ is needed: the **Download Java** link in the Start menu or
[Adoptium](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21).

**Do I need internet?** No, except for the AI functions (PRO). The Nano variant runs the AI on the phone
itself, but checks the PRO subscription online.

**What does PRO cost and what do I get?** €9.99 excl. VAT per month for the AI functions. See
[PRO](#pro-ai-with-a-subscription). Everything else is free.

**Do I get an invoice?** After every payment Mollie sends a confirmation to your e-mail.

**May I hand in this PDF at the inspection?** It is a good basis, but the installer is responsible for the
schema: check it before you hand it in.

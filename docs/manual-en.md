# Simple ElektroCAD — beginner's manual

*Version 1.2.0 and later · Android and Windows 10/11 · [Nederlands](manual-nl.md) · [Français](manual-fr.md) · [Русский](manual-ru.md)*

With Simple ElektroCAD you draw the electrical installation of a house or apartment. You get:

- the **single-line diagram** (*eendraadschema*): the diagram of the consumer unit, with one line per circuit;
- the **situation plan** (*situatieschema*): the floor plan with the place of every socket, light and switch;
- a **check** against the AREI, the Belgian wiring regulations;
- a complete **set of A3 sheets** to print or send on (PDF, or DXF for AutoCAD).

You start with the installation. Then you try everything out on an example: 9 short steps, about
20 minutes in all. After that you know enough to make a project of your own. At the end you find a
reference and a glossary.

> **Please note.** The app checks the main AREI rules for homes. It does not replace the regulations or the
> inspection (*keuring*). You remain responsible for the diagram.

> **Language.** The app comes in Dutch, French, English and Russian. You choose the language with
> **⋮ → Язык · Taal · Langue · Language**. The drawings themselves are always in Dutch, as the inspection
> asks for them.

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
- [Charging point, solar panels and battery](#charging-point-solar-panels-and-battery)
- [PRO: AI with a subscription](#pro-ai-with-a-subscription)
- [Reference](#reference)
- [Glossary](#glossary)
- [Frequently asked questions](#frequently-asked-questions)

---

## What you need

- A phone with Android 8.0 or newer, **or** a computer with Windows 10 or 11 (64-bit).
- On Windows also **Java** (version 17 or newer). It is free; below you read where to find it.
- You only need internet to download the app and for the AI (PRO). Everything else works offline.
- Good to have at hand: a plan of the house with the room sizes, and a short list of what goes where
  (sockets, lights, appliances such as an oven or washing machine).

---

## Installation

### Android

1. On your phone, open the website [simple-ecad.hvac-service.be](https://simple-ecad.hvac-service.be/en/).
2. Tap **Download APK**.
   Do you have a recent phone with Gemini Nano (e.g. Pixel 9/10 or Galaxy S25/S26)? Then you can
   choose **Download Nano APK** instead. The AI then runs on the phone itself (with
   [PRO](#pro-ai-with-a-subscription)).
3. Open the downloaded file. Android asks whether you want to install apps from this source. Tap **Allow**.
4. Done: the **Simple ElektroCAD** icon is among your apps.

### Windows 10/11

1. **Install Java**, if you don't have it yet. Open
   [Adoptium Temurin JRE 21](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21),
   choose **JRE** and the **.msi** file, and install it like any other program.
2. Open the website [simple-ecad.hvac-service.be](https://simple-ecad.hvac-service.be/en/) and click **Installer (.exe)**.
   (There is also an .msi package, if you prefer that.)
3. Run the file. Do you see a blue Windows window (SmartScreen)? Click **More info**, then **Run anyway**.
   That window appears because the program has no digital signature; it is safe.
4. Done: Simple ElektroCAD is in the Start menu and on the desktop.
   If Java is still missing, the app opens the download page itself.

---

## The screen

<table><tr>
<td width="40%"><img src="img/en/01_start.png" width="300" alt="Empty project on the phone"></td>
<td>

The first time, the app opens an empty project called «Mijn woning».

- **At the top** are the project name, the arrow **↶** (undo) and **⋮** (the menu).
- **In the middle** you see the drawing sheet. Zoom and move with two fingers.
- **At the bottom** are five tabs:
  - **Schema** — the single-line diagram;
  - **Plan** — the floor plan (situation plan);
  - **Board** — what the consumer unit looks like from the front;
  - **Blocks** — the schema as a list, to add or move things;
  - **AI** — check, calculations and a schema from a description.
    A red dot with a number means: that many errors.

You never need to press «Save». The app saves everything by itself.

</td></tr></table>

**On a tablet or computer** the screen is wide. Everything then stands beside the drawing: the tools on the left,
the properties of what you tap on the right. The tabs are at the top. There is one extra: **Side by side** shows the schema and the plan together. Need more room? Tap **‹** or **›** above a
panel: it folds away. Zoom with the mouse wheel, or with **−** and **+** below the drawing.

<img src="img/en/13_windows.png" width="720" alt="Program window on Windows">

---

## First project, step by step

You work on a ready-made example, so you cannot break anything. Nine short steps, about 20 minutes in all.
Follow them on the phone or on the computer: the buttons have the same names everywhere.

### Step 1. Open an example

*Why: on an example you can try everything without breaking anything.*

<table><tr>
<td width="33%"><img src="img/en/02_menu.png" width="250" alt="Menu"></td>
<td width="33%"><img src="img/en/04_examples.png" width="250" alt="Examples"></td>
<td>

1. Tap **⋮** at the top right.
2. Tap **Example schemas**.
3. Tap **House with floor plan**.

The example opens. It already has a schema, a floor plan and a consumer unit.

Not happy with something? Tap **↶**. That undoes any step.

</td></tr></table>

### Step 2. Project properties and your details

*Why: these details go on every sheet. The inspector sees which address the diagram is for and who drew it.*

<table><tr>
<td width="33%"><img src="img/en/03_project.png" width="250" alt="Project properties"></td>
<td width="33%"><img src="img/en/03b_project_installer.png" width="250" alt="Installer details"></td>
<td>

1. Tap **⋮**, then **Project properties**.
2. Fill in what you know:
   - the **name** of the board, e.g. «ALGEMEEN BORD»;
   - the **installation address**, the **customer** and their address;
   - the **board number**;
   - your details as **installer**: company, **capacity** (e.g. installer or owner), address, **VAT number**,
     phone and e-mail;
   - your initials under **Drawn by (Getekend)**, the **date** and the **version** of the drawings (1, 2, …).
   The AREI asks for these details on every sheet.
3. Scroll down. There you find the details of the grid connection.
   Don't know them? Just leave them as they are. The defaults suit most Belgian homes.
4. Tap **Save**.

</td></tr></table>

### Step 3. The schema

*Why: here you see the single-line diagram as it will be printed, and you change a circuit.*

<table><tr>
<td width="33%"><img src="img/en/05_schema.png" width="250" alt="Schema"></td>
<td width="33%"><img src="img/en/06_schema_edit.png" width="250" alt="Editing a breaker"></td>
<td>

1. Tap **Schema** at the bottom. You see the single-line diagram. Zoom in with two fingers.
2. Tap a **breaker**: the switch that protects one circuit. A panel opens at the bottom.
3. Change with **−** and **+**:
   - the **amps** of the breaker, e.g. 20 A;
   - the **cable size**, e.g. 2.5 mm².
4. Below the buttons are the calculated values. **ΔU** is the voltage lost in the cable: the longer and
   thinner the cable, the higher this number.

Try it: set the cable to 1.5 mm². The breaker turns red. That means: this cable is too thin for this
breaker. The number on the **AI** tab goes up. Tap **↶** to put it back.

Under every breaker is the **name of the circuit**, e.g. «Stopcontacten keuken» (kitchen sockets). The app makes it
from the points and the room. Prefer your own name? Fill in **Label** on the breaker.

Does the schema not fit on one sheet? **‹** and **›** show the others. **Overview** shows the schema more compactly.

</td></tr></table>

### Step 4. Blocks: add a socket

*Why: in the list you add or move something quickly, without drawing.*

<table><tr>
<td width="33%"><img src="img/en/07_blocks.png" width="250" alt="Blocks"></td>
<td>

Tap **Blocks** at the bottom. You see the schema as a list, from top to bottom:
the **TELLER** (the meter), the **main RCD**, the **circuits** (A: -F1 – Stopcontacten keuken, B: -F2 – Stopcontacten living…) and in each circuit
the **points** (A.1, A.2…: sockets, lights).

To add a socket:

1. Tap **+** next to the circuit «Keuken». You see groups: **Sockets**, **Lighting**, **Control**…
2. Tap **Sockets** and choose: single, double, triple, quadruple or splash-proof.
   The new socket appears at the end of the circuit.

A double, triple or quadruple socket counts as **one point**. The AREI counts the same way: at most eight single
or multiple sockets per circuit.

The app only offers what the AREI allows in that place.

</td></tr></table>

<table><tr>
<td width="50%"><img src="img/en/21_picker_groups.png" width="250" alt="The groups"></td>
<td width="50%"><img src="img/en/22_picker_sockets.png" width="250" alt="The sockets"></td>
</tr></table>

<!-- page -->

More you can do:

- **⋮** next to a block: move it up or down, copy, rename, move elsewhere or delete.
- **⠿** to the left of a block: hold and drag it to another circuit.
- **+ Board** at the top: add a second consumer unit.

On a tablet or computer the properties of the block stand beside the list:

<img src="img/en/16_windows_blocks.png" width="720" alt="Blocks on Windows">

### Step 5. The situation plan

*Why: the situation plan shows the inspector where each point is in the house.*

Tap **Plan**. On a tablet or computer you see this screen:

- **Gelijkvloers** — the floor. Tap it to add or rename a floor.
- **Select** — pick something and drag it. Drag an edge or corner to make a room bigger or smaller.
- **Cable** — draw the route of the cable and measure its length. See further on in this step.
- **Room** — add a room. Give a name, width and depth. Doors and windows you add afterwards from the
  room's menu.
- **Lock all** — rooms and furniture stay where they are, even when your finger slides over them.
- **Background plan** — put the architect's plan under your drawing. See further on in this step.
- **Trace a room** — draw a room by tapping two corners.
- **Components** — everything you can put on the plan. Tap a symbol, then tap the plan. Every tap places a
  new point. At the end of the list are **Supply and earthing** and **Furniture**.
- **Circuits** — all circuits with the length of their cable. Tap a circuit to see its cable.
- **Properties** — change here what you tap.

<img src="img/en/14_windows_plan.png" width="720" alt="Plan on a tablet or computer">

<!-- page -->

<table><tr>
<td width="33%"><img src="img/en/08_plan.png" width="250" alt="Plan on the phone"></td>
<td>

**On the phone** the same buttons are above the plan. Tap **Place** for sockets, lights and switches, or
**Furniture** for a cupboard, a bath or a washbasin. The properties are at the bottom.

Before placing, choose a **circuit**, e.g. «A · -F1 – Stopcontacten keuken». The new point then goes into that circuit.

Have a look at the bathroom. Around the bath and the shower is a dashed line with **V1** and **V2**. Those
are the wet zones. No socket or switch may go there. If you put one there anyway, the app reports an error.

<img src="img/d_badkamer.jpg" width="420" alt="Bathroom with wet zones V1 and V2">

</td></tr></table>

<!-- page -->

<table><tr>
<td width="33%"><img src="img/en/25_cable.png" width="250" alt="Cables on the phone"></td>
<td>

**Laying cables.** The app finds a way through the house by itself. You can change it afterwards.

1. Tap **Cable**.
2. Choose the **circuit**.
3. Tap **Lay**. The app draws the cable from the board through the corridor and the doors to all points, and measures it.
   It also counts the pieces up and down. **Lay all** does this for every circuit without a cable.

Draw the doors first. Without a door the cable goes through the wall, and the app tells you how many holes to drill.

Does the cable run differently? **Drag the line.** Or draw it yourself: tap each point, in the order the cable runs.
For a branch, tap **New branch**, then the cable, then the point.

<img src="img/d_kabels.jpg" width="420" alt="Cable plan of a house">

</td></tr></table>

<!-- page -->

**Checking the length.** This tells you how much cable you need, and whether it gets too long. For each circuit you see:

- **To the farthest point** — with this length the app works out the voltage drop and the short-circuit current.
- **With spare** — this many metres go on the parts list.
- **Green or red** — how long the cable may be. Red is too long: take a thicker cable or a shorter route.
- **Put … m in the schema** — takes the measured length over into the schema.
- **Cable settings** — how high the cable runs (usually 2.5 m), the spare, and through the doors or straight.

<img src="img/d_kabellengtes.jpg" width="420" alt="Length of each cable on the cable plan">

<!-- page -->

**Two sheets: power and light.** Each sheet shows only what you need there.

1. At the top, tap **Sheet: All**. On a tablet or computer: look on the right, under **On the sheet**.
2. Choose **Sockets and switches** or **Lighting**.
3. Tap **Lay**. The app lays only the cables of that sheet. The others stay.

What do you find where?

- **Sockets and switches** — the cable from the board to the sockets, the appliances and the switches.
- **Lighting** — the wire from the switch to the lights, as a free arc. Each group of lights has its own colour. The piece along the wall is counted.
- **Two-way and intermediate switches** — the wire goes from switch to switch, and then to the light.

Is the arc in the way? **Drag it.** The switches are on both sheets, every metre of cable on only one.

<img src="img/d_kracht.jpg" width="420" alt="Sheet sockets and switches">
<img src="img/d_licht.jpg" width="420" alt="Sheet lighting">

<!-- page -->

**Tracing the architect's plan.** This gives the rooms the right size straight away.

1. Tap **Background plan** and then **Load plan**. Choose a photo or scan (JPG, PNG) or a DXF drawing.
2. Tap **Scale with two points**. Tap two points whose distance you know, e.g. the corners of the front wall.
   Fill in the distance and tap **Apply**. With a DXF the scale is usually right already.
3. Tap **Trace a room** and type the name. Tap a corner of the room, and then the opposite corner.
   Do this for every room. The walls stick to the rooms beside it.

Doors and windows you add afterwards from the room's menu.

<img src="img/en/26_underlay.png" width="720" alt="The architect's plan under the rooms">

<!-- page -->

**Putting the background plan in place.** Tap **Background plan**. Drag the plan into place with your finger or the mouse. You also see these settings:

- **Opacity** — make the plan paler or darker.
- **Rotation** — straighten a crooked scan, in steps of half a degree.
- **Show** — hide the plan for a moment, without removing it.
- **Print with the plan** — tick this if the plan must be in the PDF. Otherwise it is left out.
- **Layers of the drawing** — only for a DXF, on a wide screen. Switch off what you do not need, e.g. the furniture.

Do you have a **DWG**? Save it as DXF in your CAD program. Do you have a **PDF**? Save the page as JPG or PNG.

<img src="img/en/29_underlay_settings.png" width="300" alt="Settings of the background plan">

<!-- page -->

**Circuit lines: which points belong together?** An arc joins the points of one circuit. From a switch it goes to the lamps
it works. The route of the cable is under **Cable**.

- On the phone, tap **Circuit lines**. On a tablet or computer the buttons are on the right, under **On the sheet**.
- **All** shows all circuits. With **Active circuit** you pick one circuit; the other points turn grey.
- In print all circuits always show, unless you choose **None**.

<img src="img/en/28_lines.png" width="720" alt="Circuit lines on the plan">

<!-- page -->

**Schema and plan side by side.** On a tablet or computer you see both at the same time.

- Tap **Side by side** at the top. The schema is on the left, the plan on the right.
- Tap a point in the schema. The plan shows where it is. It also works the other way round.
- Change something on the left and you see it on the right straight away.

<img src="img/en/27_split.png" width="720" alt="Schema and plan side by side">

### Step 6. The board view

*Why: you see whether everything fits in the enclosure, and how you will build the board.*

<table><tr>
<td width="33%"><img src="img/en/09_board.png" width="250" alt="Board"></td>
<td>

Tap **Board** at the bottom. You see the consumer unit from the front: the rails, every device as wide as
in reality, with its label.

- The app picks a suitable Hager enclosure itself. Want another one? Tap the enclosure name,
  e.g. **Gamma 2×13**.
- Tap a device to move it left, right, a row up or down, or to insert a free space (spare).
- **Auto** puts everything back the way the app suggested.

When you add a circuit to the schema, it appears in the board by itself.

</td></tr></table>

<img src="img/en/15_windows_board.png" width="720" alt="Board on Windows">

### Step 7. The AREI check

*Why: the app finds mistakes before the inspector does, and usually fixes them itself.*

<table><tr>
<td width="33%"><img src="img/en/11_ai_errors.png" width="250" alt="AREI check"></td>
<td width="33%"><img src="img/en/12_schema_errors.png" width="250" alt="Errors on the schema"></td>
<td>

1. Open an example with errors: **⋮ → Example schemas → Errors to check**.
2. Tap **AI** at the bottom and scroll to **AREI check**.
3. You see how many errors and warnings there are. Below, each error is in plain words,
   e.g. «Circuit C: washing machine — 30 mA RCD required».
4. Choose what to do:
   - tap the **blue link** under an error to fix just that error;
   - tap **Show** to see the place on the schema (in red);
   - tap **Fix everything automatically** to solve everything at once.

Then look at the schema. Not what you wanted? Tap **↶**.

</td></tr></table>

### Step 8. Schema from a description

*Why: you have a first schema in a minute, without drawing.*

<table><tr>
<td width="33%"><img src="img/en/10_ai.png" width="250" alt="Description"></td>
<td>

1. Tap **AI** at the bottom. At the top is **Schema description**.
2. Type which rooms there are and what goes in them, e.g.:

   > Kitchen: 6 sockets, hob, oven, dishwasher; Bathroom: 2 lights, 1 socket

3. Tap **Apply (offline)**.

The app makes the circuits, breakers, RCDs and cables itself, following the AREI.
You may write in English, Dutch, French or Russian.

Want to add or remove something later? Type e.g. «Garage: +2 sockets» or «-1 light» and tap
**Apply (offline)** again.

Also useful:

- **Schema now** shows your schema as text. With **Edit as text** you change that text.
- **Example** fills in a sample text.
- **With Claude** also understands ordinary sentences, such as «two double sockets by the kitchen window».
  That is a [PRO](#pro-ai-with-a-subscription) function. In the Nano version the button is called
  **With Gemini Nano**.

Further down this tab are **Board schema from a photo**, **Circuit calculation**, **Phase distribution**
and **Boards and materials**.

</td></tr></table>

### Step 9. Print a PDF

*Why: the PDF is what you print, send to the customer or give to the inspector.*

1. Tap **⋮**, then **Export PDF (EPLAN A3, all sheets)**.
2. On the phone you choose where the PDF goes: mail, Drive or printer.
   On Windows you choose a folder to save the PDF.

The PDF holds these sheets:

| | |
|---|---|
| <img src="img/s1_titelblad.jpg" width="340" alt="Title sheet"> | **Title sheet** (*titelblad*) — before each board: address, customer, installer, voltage and kind of current (e.g. 1N~ 230 V), the list of sheets and the **legend** of the symbols. |
| <img src="img/s2_eendraadschema.jpg" width="340" alt="Single-line diagram"> | **Single-line diagram** (*eendraadschema*) — with the names of the devices (-Q0, -FD1, -F1…), the cables and the point numbers. |
| <img src="img/s3_situatieschema.jpg" width="340" alt="Situation plan"> | **Situation plan** (*situatieschema*) — the floor plan with the points, the wet zones, an overview of the points and a legend. |
| <img src="img/s8_kabelplan.jpg" width="340" alt="Cable plan"> | **Cable plan** (*kabelplan*) — one sheet for sockets and switches and one for the lighting, with the route of the cables, with the length and the longest allowed length per circuit. Only if you laid cables. |
| <img src="img/s4_bordaanzicht.jpg" width="340" alt="Board view"> | **Board view** (*bordaanzicht*) — the board from the front, with free spaces. |
| <img src="img/s6_stuklijst.jpg" width="340" alt="Parts list"> | **Parts list** (*stuklijst*) — everything you need to buy: devices, points, metres of cable and the enclosure. |
| <img src="img/s5_berekeningen.jpg" width="340" alt="Calculations"> | **Calculations** (*berekeningen*) — currents and voltage drop per circuit, for whoever wants to check them. |

At the bottom of each sheet is a box with your details from step 2, the version and two empty boxes: you and the
inspector sign there, with the date, when the installation is in order.

The symbols are those of the AREI (table 2.23). A light is a cross **×**, a switch a small open circle with a
stroke, a socket an arc with earth and child protection.

From the menu you can also export to **DXF** (for AutoCAD), **SVG** (the open sheet, as an image),
**Bill of materials (CSV)** (for Excel) and **Export project (JSON)** (a backup copy).

---

## A project of your own from scratch

Now that you know everything, make your own project. Follow this order:

1. Tap **⋮ → New project**.
2. Fill in your details via **⋮ → Project properties** (as in step 2).
3. Go to **AI → Schema description**. Type the rooms and appliances and tap **Apply (offline)**.
   That is the quickest way to a first schema.
4. Go to **Plan**. Add every room with **+ Room**, with its sizes. Put in doors and windows.
   Do you have an architect's plan? Trace the rooms over it with **Background plan** (see step 5).
5. Tap **From the schema**. The app puts the points from the schema on the plan. Move them to the right place.
6. Check the breakers, cables and cable lengths in **Schema** or **Blocks**.
7. Go to **AI → AREI check** and fix the errors, until it says «Errors: 0».
8. Check in **Board** whether everything fits in the enclosure.
9. Make the PDF: **⋮ → Export PDF (EPLAN A3, all sheets)**.

Need another board, e.g. for the garage or a floor? Go to **Schema → Boards → Add board…**.
Choose **Sub-board — fed from a circuit of another board** if it is fed from another board.
Choose **Separate supply (own meter)** if it has its own meter.

---

## Charging point, solar panels and battery

*Why: these devices have their own RCD and their own rules. The app adds the whole group at once.*

<table><tr>
<td width="33%"><img src="img/en/24_kits.png" width="250" alt="Ready-made groups"></td>
<td>

1. Tap **Blocks** at the bottom, then **+** next to **TELLER**.
2. Tap **Ready-made groups with their own RCD**.
3. Choose what you install:
   - **Charging point**: an RCD of 30 mA type B, a breaker and the charger;
   - **Solar panels**: an RCD, a breaker, the inverter and one string of panels;
   - **Solar panels with battery**: the same, with a hybrid inverter and a home battery.
4. Tap the panels in **Schema**. Set their number with **−** and **+**. The app chooses an inverter to match and
   works out the current of the circuit again.
5. Tap **All properties** to fill in the rest: the power of one panel, the voltage, and the capacity of
   the battery.

</td></tr></table>

<!-- page -->

The group goes **beside** the main RCD, not behind it. When something fails, a charger can leak direct current.
That blinds an ordinary RCD (type A). Figure 3.1 of the AREI draws it this way too.

Have a look at the example **House with solar panels, battery and charging point** (⋮ → Example schemas):

<img src="img/s7_zonnepanelen.jpg" width="720" alt="Diagram with charger, inverter, panels and battery">

**Too many panels?** The app warns when the inverter or the breaker is too small, and when the voltage gets too high
for the inverter. A *string* is a row of panels connected one after the other. Then divide the panels over two strings.

For solar panels the AREI also asks for earthed frames, marked cables and two warning signs. The app reminds you
on the **AI** tab. Ask the maker of the inverter which type of RCD it needs.

---

## PRO: AI with a subscription

Everything you saw above is and stays **free**: schema, plan, board, AREI check, PDF and DXF.
**PRO** adds an AI that makes the work quicker:

- **With Claude** (step 8): the AI makes a schema from ordinary sentences;
- **Board schema from a photo**: take a photo of an existing board, the AI makes a schema of it;
- **Analysis**: the AI reads your schema and gives tips.

| | |
|---|---|
| Price | **€ 9.99 excl. VAT per month** (you pay € 12.09 incl. 21 % VAT) |
| Payment | via Mollie: Bancontact, iDEAL or card. Then automatically every month. |
| Cancel | whenever you like, in the app. PRO keeps working until the end of the paid month. |

### AI usage

In **⋮ → PRO** you see **AI this month: … tokens**. That is how much text the AI read and wrote for you
this month. A token is roughly a syllable. A schema from a description usually takes a few thousand
tokens. On the 1st of the month the counter starts again.

The subscription is for normal use. If you use the AI exceptionally much, it may pause until the 1st of
the next month. The rest of the app keeps working as usual.

### If something doesn't work

| What you see | What you do |
|---|---|
| «Payment not confirmed yet» | Wait a minute. Then tap **Refresh status**. |
| «The payment failed» | Tap **Get PRO** again and pay once more. |
| The AI says this month's usage is used up | Wait until the 1st of the month. The rest of the app works. |
| «Sign in again» | Tap **⋮ → PRO** and ask for a new code. |
| No internet | The AI doesn't work. Everything else does. |

<!-- page -->

### Starting PRO, step by step

<table><tr>
<td width="50%"><img src="img/en/18_pro.png" width="250" alt="PRO: sign in"></td>
<td width="50%"><img src="img/en/19_pro_active.png" width="250" alt="PRO active"></td>
</tr></table>

1. Tap **⋮ → PRO**. You see what PRO does and what it costs.
2. Enter your **e-mail address** and tap **Get code**. You need no password.
3. You get an e-mail with a **6-digit code**. Type that code in the app and tap **Sign in**.
   No e-mail? Look in your spam folder. Wrong address? Tap **Other e-mail**.
4. Tap **Get PRO**. Mollie's payment page opens.
5. Pay. You then see «Thank you». Go back to the app.
6. Tap **Refresh status**. In green it now says **PRO active, next renewal …**.

Done. On the **AI** tab the buttons with Claude now work straight away.

### Cancel and sign out

- **Cancel:** tap **Cancel subscription**, then **Yes, cancel**. Mollie takes no more money.
  PRO still works until the date in the window. You can always **Get PRO** again later.
- **Sign out:** tap **Sign out**. This device is signed out, but your subscription goes on.
  Sign in with the same e-mail address to use PRO on another device, e.g. on Windows.

---

## Reference

### Menu ⋮

| Item | What it does |
|---|---|
| Project properties | Details for the sheets: address, customer, installer, board number, and the details of the connection. |
| New project | Starts an empty project. You get the previous one back with ↶. |
| Example schemas | Five examples to practise on. The data is made up. |
| Export PDF / DXF / SVG | The drawing sheets, to print or send on. |
| CSV | The parts list, to open in Excel. |
| JSON | A backup of the project, or to move it to another device. |
| Check profile | How strict the check is. You can make the AREI stricter, never looser. |
| PRO | Sign in, take or cancel the subscription, and see how much AI you used this month. |
| Язык · Taal · Langue · Language | The language of the app. |
| User manual (PDF) | Opens this manual, in the language of the app. |
| Check for updates | Looks for a new version and gives the download link. The app also does this itself, once a day. |

<!-- page -->

### What the app checks

- **RCD** (the switch that protects you against electric shock): at most 300 mA at the supply.
  30 mA for the bathroom, washing machine, dryer, dishwasher and everything outdoors.
- **Sockets:** at most 8 per circuit, on a cable of at least 2.5 mm² and a breaker of at most 20 A.
- **Cable size:** the cable must carry the current of the breaker. The app takes into account how the cable
  is laid (in a conduit, bundled with other cables, in the heat).
- **Heavy appliances** such as the oven and hob: each on its own circuit. A charging point gets an RCD of
  type B, beside the main RCD.
- **Voltage drop:** at most 3 % for lighting and 5 % for the rest. Long, thin cables lose too much.
- **Cable length:** if the schema says less cable than the plan, the app warns you and takes the right length over.
- **Short circuit:** the breaker must switch off fast enough in a short circuit, and be strong enough for
  the current of the grid.
- **Wet zones** in the bathroom (V1/V2) and the splash zone around the washbasin.
- **The board:** does everything fit, and is there still free space.

<img src="img/d_berekeningen.jpg" width="720" alt="Calculations">

<!-- page -->

### Good to know

- **Icons:** every device shows its symbol as on the drawing. That way you recognise it quickly.
- **Double socket:** that is one point. Choose it in the group **Sockets**, or select the point on the plan and
  tap **+ socket**.
- **How the cable is laid:** choose on the breaker **in conduit in the wall**, **in the wall, no conduit**, **in conduit on the wall**, **surface-mounted on
  the wall** or **in the ground**. The AREI marks appear beside the cable. If you choose nothing, the app draws «in buis in wand».
- **Home automation:** choose the group **Home automation**, or tick on a switch or socket how you operate it: push
  button, wireless, schedule or sensor.
- **Splash-proof socket** (outdoors, garage): open the socket and choose «splash-proof» under **Type**. The
  drawing then shows an **h**.
- **Fire class of the cable:** the app writes «XVB Cca 3G2,5», as the AREI does. Choose another class on the
  breaker, under **Fire class of the cable (CPR)**.
- **More symbols:** dimmer, push button, motion sensor, thermostat, staircase timer, time switch, wall light,
  linear luminaire, floodlight, emergency light, doorbell and storage heater. You find them in the **+** menu.
- **Free placement:** a point need not be on the wall, e.g. a light in the middle of the room.
- **Outdoors:** you can also place points in the garden or on the terrace. Those circuits must be on 30 mA.
- **Another circuit:** select the point on the plan and choose another circuit in the menu.
- **Choose another type:** tap a switch, light or appliance and choose under **Device type**. It stays in its place.
- **Two-way and intermediate switches** (one light switched from two or three places) are in the list of devices.
  Put the second two-way switch on the same circuit. The app links it to the first one and to the lights.
- **Other devices in the board** (e.g. a contactor or surge protection): enter the width yourself.

---

## Glossary

The app and the drawings use the Belgian (Dutch) terms. This is what they mean.

| Word | What it means |
|---|---|
| **Eendraadschema** | Single-line diagram: the diagram of the consumer unit, each circuit one line. The inspection asks for it. |
| **Situatieschema** | Situation plan: the floor plan with the place of every socket, light and switch. |
| **AREI** | The Belgian regulations for electrical installations. In French: RGIE. |
| **Keuring** | Inspection of the installation by an accredited body. |
| **Kring** | Circuit: everything behind one breaker, e.g. the kitchen sockets. Each circuit has a letter: A, B, C… |
| **Automaat** | Breaker: the switch that protects one circuit. On the drawing: -F1, -F2… |
| **Differentieel** | RCD: the switch that protects you against shock: 300 mA for the whole house, 30 mA for wet rooms. On the drawing: -FD1… |
| **Hoofdschakelaar** | Main switch: turns off the whole board. On the drawing: -Q0. |
| **TELLER** | The meter: where the power from the grid comes in. |
| **Verdeelbord** | Consumer unit: the enclosure with the breakers. An *onderverdeelbord* (sub-board) is fed from another board. |
| **Bordaanzicht** | The board drawn from the front. |
| **Stuklijst** | Parts list: all the material. |
| **Punt** | Point: one socket, light or switch. Each point has a number: A.1, A.2… |
| **ΔU** | Voltage drop in the cable, in %. |
| **Ib, In, Iz** | The current the appliance needs, the current of the breaker, and the current the cable can carry. |
| **Ik, Zs** | The current in a short circuit, and the resistance of the circuit. Together they decide whether the breaker switches off in time. |
| **TT, Ra** | How the house is earthed (in Belgium usually TT), and the resistance of the earth electrode. |

---

## Frequently asked questions

**Something went wrong. How do I put it back?**
Tap **↶** at the top. Each tap undoes one step.

**Where is my project?**
On your device. The app saves it by itself. Want a copy? Tap **⋮ → Export project (JSON)**.
On another device you open it with **Import project (JSON)**.

**Why is the socket in the bathroom red?**
It is in a wet zone (V1/V2), or the circuit has no 30 mA RCD. Move the point on the plan, or tap the blue
link on the **AI** tab to fix it.

**Are the schema and the plan two separate drawings?**
No. A point on the plan is the same point as in the schema. Change one, and the other changes too.

**Why do I see fewer sheets than in the PDF?**
Each tab shows its own sheets: the diagram under **Schema**, the situation plan under **Plan**, the board under **Board**.
The PDF and the DXF hold everything, together with the title sheets, the bill of materials and the calculations.

**On Windows the app doesn't start.**
Java is probably missing. Click **Java downloaden** in the Start menu, or open
[Adoptium](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21).

**Do I need internet?**
Only for the AI (PRO). Everything else works offline.

**What does PRO cost?**
€ 9.99 excl. VAT per month. See [PRO](#pro-ai-with-a-subscription). Everything else is free.

**Do I get an invoice?**
Yes. Mollie sends a confirmation to your e-mail address after every payment.

**May I give this PDF to the inspector?**
Yes, it is a good basis. But you remain responsible: check the diagram before you hand it in.

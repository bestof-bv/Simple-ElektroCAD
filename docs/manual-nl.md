# Simple ElektroCAD — handleiding voor beginners

*Versie 0.9.10 en hoger · Android en Windows 10/11 · [Русская версия](manual-ru.md)*

Simple ElektroCAD helpt u het Belgische **eendraadschema** en het **situatieschema** van een woning of
appartement te tekenen, controleert ze zelf op de regels van het AREI en drukt een volledige set A3-bladen
af (PDF, of DXF voor AutoCAD).

Deze handleiding neemt u bij de hand: eerst de installatie, dan kennismaking met een kant-en-klaar
voorbeeld (9 stappen, ongeveer 20 minuten), daarna hoe u een eigen project begint. Achteraan: naslag en
een woordenlijst.

> De controle in het programma is een vereenvoudigd model van het AREI voor woningen. Ze helpt de
> ontwerper, maar vervangt het reglement en de keuring niet.

> **Over de schermteksten.** De knoppen en menu's van de app zijn (nog) in het Russisch. In deze
> handleiding staat bij elke knop eerst de tekst zoals op het scherm, met de Nederlandse betekenis erachter,
> bv. **Меню** (Menu). De tekeningen zelf (PDF/DXF) zijn in het Nederlands.

## Inhoud

- [Wat u nodig hebt](#wat-u-nodig-hebt)
- [Installatie](#installatie)
- [Het scherm](#het-scherm)
- **Eerste project, stap voor stap**
  [1 Voorbeeld](#stap-1-een-voorbeeld-openen) · [2 Eigenschappen](#stap-2-projecteigenschappen-en-uw-gegevens) ·
  [3 Schema](#stap-3-het-schema) · [4 Blokken](#stap-4-blokken-een-stopcontact-toevoegen) ·
  [5 Plan](#stap-5-het-situatieschema) · [6 Bord](#stap-6-het-bordaanzicht) ·
  [7 Controle](#stap-7-de-arei-controle) · [8 Beschrijving](#stap-8-schema-uit-een-beschrijving) ·
  [9 PDF](#stap-9-pdf-afdrukken)
- [Een eigen project van nul](#een-eigen-project-van-nul)
- [Naslag](#naslag)
- [Woordenlijst](#woordenlijst)
- [Veelgestelde vragen](#veelgestelde-vragen)

---

## Wat u nodig hebt

- Een telefoon met Android 8.0+ **of** een computer met Windows 10/11 (64-bit).
- Voor Windows: het gratis **Java 17+** (hieronder staat waar u het vindt).
- Internet enkel om het programma te downloaden en voor de functies met de AI Claude. Al de rest werkt offline.
- Handig: een plan van de woning met de maten van de ruimtes, en een lijst van wat waar komt
  (stopcontacten, licht, toestellen).

---

## Installatie

### Android

1. Open op de telefoon de pagina **Releases** van het project op GitHub.
2. Download `SimpleElektroCAD-<versie>.apk`. Hebt u een nieuwe telefoon met Gemini Nano (Pixel 9/10,
   Galaxy S25/S26 e.a.), dan kan ook `SimpleElektroCAD-Nano-<versie>.apk`: AI op de telefoon zelf,
   zonder sleutel en zonder internet.
3. Open het gedownloade bestand. Android vraagt of installeren uit deze bron mag — sta het toe.
4. Het pictogram **Simple ElektroCAD** verschijnt bij de apps.

### Windows 10/11

1. **Java.** Niet zeker of het er is? Installeer het:
   [Adoptium Temurin JRE 21](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21)
   → kies **JRE** en het **.msi**-bestand → installeer zoals een gewoon programma.
2. Download van de pagina **Releases** `SimpleElektroCAD-Setup-<versie>.exe` (het eenvoudigst) of de `.msi`.
3. Start het. Toont Windows het blauwe SmartScreen-venster: **Meer info → Toch uitvoeren**
   (het installatieprogramma is niet ondertekend, dat is normaal).
4. Vindt het geen Java, dan biedt het de downloadpagina aan. In het Startmenu staan
   **Simple ElektroCAD** en de link **Java downloaden**; op het bureaublad een snelkoppeling.

---

## Het scherm

<table><tr>
<td width="40%"><img src="img/01_start.png" width="300" alt="Leeg project op de telefoon"></td>
<td>

Bij de eerste start opent een leeg project «Mijn woning».

- **Bovenaan:** de naam van het project, de pijl **↶ Ongedaan maken** en **⋮ Menu**.
- **Onder de titel** (op het tabblad Schema): **Щиты** (Borden), **EPLAN / Обзор** (Overzicht),
  bladeren **‹ 1/3 ›**.
- **In het midden:** het tekenblad. Met twee vingers zoomen en verschuiven.
- **Onderaan vijf tabbladen:**
  - **Схема** (Schema) — het eendraadschema;
  - **План** (Plan) — het situatieschema;
  - **Щит** (Bord) — hoe het bord er vooraan uitziet;
  - **Блоки** (Blokken) — het schema als lijst, om te bewerken;
  - **ИИ** (AI) — beschrijving, controle, berekening. Het rode bolletje met een getal = aantal fouten.

Het project wordt vanzelf bewaard — er is geen knop «Opslaan».

</td></tr></table>

Op Windows is alles hetzelfde, enkel breder; zoomen met het muiswiel, verschuiven door te slepen:

<img src="img/13_windows.png" width="720" alt="Programmavenster op Windows">

---

## Eerste project, stap voor stap

### Stap 1. Een voorbeeld openen

<table><tr>
<td width="33%"><img src="img/02_menu.png" width="250" alt="Menu"></td>
<td width="33%"><img src="img/04_examples.png" width="250" alt="Voorbeelden"></td>
<td>

1. Tik op **⋮** (Menu) rechtsboven.
2. Kies **Примеры схем** (Voorbeelden).
3. Tik op **Дом с планом помещений** (Woning met situatieschema).

Het voorbeeld heeft al een schema, een verdieping en een bord — ideaal om alles uit te proberen.
Er kan niets mislopen: elke actie maakt u ongedaan met **↶**.

</td></tr></table>

### Stap 2. Projecteigenschappen en uw gegevens

<table><tr>
<td width="33%"><img src="img/03_project.png" width="250" alt="Projecteigenschappen"></td>
<td width="33%"><img src="img/03b_project_installer.png" width="250" alt="Gegevens installateur"></td>
<td>

**⋮ → Свойства проекта** (Projecteigenschappen). Dit komt in de titelhoek van elk blad en op het titelblad:

- **Название** (Naam) — bv. «ALGEMEEN BORD»;
- **Адрес установки** (Installatieadres), **Заказчик** (Klant) en diens adres;
- **Номер щита** (Bordnummer);
- **Установщик** (Installateur): firma, adres, **BTW-nummer**, **Телефон** (telefoon), e-mail;
- **Чертил** (Getekend) — uw initialen, **Дата** (datum).

Lager (scrollen) staan de netgegevens: **aardingsstelsel** (in België meestal TT), **Ra** van de
aardelektrode, **Ik max** van de netbeheerder. Weet u ze niet, laat ze dan staan.

Tik op **Сохранить** (Opslaan).

</td></tr></table>

### Stap 3. Het schema

<table><tr>
<td width="33%"><img src="img/05_schema.png" width="250" alt="Schema"></td>
<td width="33%"><img src="img/06_schema_edit.png" width="250" alt="Automaat bewerken"></td>
<td>

Tabblad **Схема** (Schema) — eendraadschema in EPLAN-stijl. Spreid twee vingers om in te zoomen.

**Tik op een automaat** — onderaan verschijnt een paneel:

- **− 20 A +** — nominale stroom van de automaat;
- **− 2,5 mm² +** — kabelsectie;
- curve, polen, kabellengte;
- een rekenregel: Ib, Iz, **ΔU** (spanningsval), Ik;
- **Все свойства** (Alle eigenschappen), **Добавить** (Toevoegen), 🗑 verwijderen.

Alles wordt meteen herberekend. Zet de sectie eens op 1,5 mm² — de automaat wordt rood (fout) en het
getal op het tabblad **ИИ** stijgt. Terug met **↶**.

**‹ 1/6 ›** — bladeren; **Обзор** (Overzicht) — compacte weergave in plaats van het A3-blad.

</td></tr></table>

### Stap 4. Blokken: een stopcontact toevoegen

<table><tr>
<td width="33%"><img src="img/07_blocks.png" width="250" alt="Blokken"></td>
<td>

Tabblad **Блоки** (Blokken) toont het schema als lijst: aansluiting **TELLER** →
**Hoofddifferentieel** → kringen **A Keuken, B Living…** → punten **A.1, A.2…** (stopcontacten, licht).

- **+** rechts van een regel — een blok erin toevoegen. Bv. **+** bij de kring «Keuken» → stopcontact.
  Het programma biedt enkel aan wat daar mag.
- **⋮** — blokmenu: hoger / lager, dupliceren, hernoemen, verplaatsen naar…, verwijderen, alle eigenschappen.
- **⠿** links — het blok vastnemen en ergens anders neerzetten (andere kring, ander differentieel).
- Potlood bij de naam van het bord — bord hernoemen; **+ Щит** — nog een bord toevoegen.

</td></tr></table>

Op Windows hetzelfde in een breed venster:

<img src="img/16_windows_blocks.png" width="720" alt="Blokken op Windows">

### Stap 5. Het situatieschema

<table><tr>
<td width="33%"><img src="img/08_plan.png" width="250" alt="Plan op de telefoon"></td>
<td>

Tabblad **План** (Plan). De knoppen bovenaan:

- **Gelijkvloers** — de verdieping (menu: nieuwe verdieping, hernoemen, verwijderen);
- **+ Комната** (Ruimte) — nieuwe ruimte (naam, breedte, diepte), daarna in haar menu deuren en ramen;
- **Выбор** (Selecteren) — kiezen en verslepen: een ruimte eerst aantikken, dan slepen
  (aan een rand of hoek = maat wijzigen);
- **Поставить** (Plaatsen) — stopcontacten, licht, schakelaars: **elke tik = een nieuw punt**;
  stopcontacten en schakelaars kleven vanzelf aan de muur;
- **Мебель** (Meubels) — kast, tafel, bad, douche, lavabo (stippellijn, niet in het schema).

Kies vóór het plaatsen een **kring** (bv. «A Keuken») — het punt komt daarin. Kiest u een
**groep (differentieel)**, dan maakt het programma zelf een nieuwe automaat met de juiste kabel.

</td></tr></table>

<img src="img/14_windows_plan.png" width="720" alt="Plan op Windows">

Kijk naar de badkamer: rond bad en douche staat een stippellijn **V1 / V2**. Dat zijn de natte zones
volgens het AREI: een stopcontact of schakelaar daarin is een fout.

### Stap 6. Het bordaanzicht

<table><tr>
<td width="33%"><img src="img/09_board.png" width="250" alt="Bord"></td>
<td>

Tabblad **Щит** (Bord) — hoe het bord er vooraan uitziet: DIN-rails, toestellen op ware breedte, opschriften.

- De kast wordt zelf gekozen (Hager Volta, Gamma, Vega, Vega D); een andere met de knop bovenaan
  (**Gamma 2×13**).
- **Tik op een toestel** — naar links/rechts, een rij hoger/lager, reserve invoegen.
- **Авто** (Auto) — de automatische indeling terugzetten.

Nieuwe kringen uit het schema komen vanzelf in het bord.

</td></tr></table>

<img src="img/15_windows_board.png" width="720" alt="Bord op Windows">

### Stap 7. De AREI-controle

<table><tr>
<td width="33%"><img src="img/11_ai_errors.png" width="250" alt="AREI-controle"></td>
<td width="33%"><img src="img/12_schema_errors.png" width="250" alt="Fouten op het schema"></td>
<td>

Open hiervoor het voorbeeld **Ошибки для проверки** (Schema met fouten) via ⋮ → Voorbeelden.

Scroll op het tabblad **ИИ** naar **Проверка по AREI** (AREI-controle): het aantal fouten en
waarschuwingen, daaronder elke opmerking in gewone woorden. Bv. «Kring C: wasmachine — differentieel
30 mA vereist».

- de blauwe link onder de opmerking (**Перенести линию под УЗО 30 mA** — kring onder 30 mA zetten) —
  één ding herstellen;
- **Показать** (Tonen) — naar die plaats op het schema (rood gemarkeerd);
- **Исправить всё автоматически** (Alles automatisch herstellen).

Tik op «Alles automatisch herstellen» en bekijk het schema. Niet goed? **↶**.

</td></tr></table>

### Stap 8. Schema uit een beschrijving

<table><tr>
<td width="33%"><img src="img/10_ai.png" width="250" alt="Beschrijving"></td>
<td>

Bovenaan het tabblad **ИИ** staat **Описание схемы** (Beschrijving). U hoeft niet te tekenen, u kunt schrijven:

> Keuken: 6 stopcontacten, kookplaat, oven, vaatwasser; Badkamer: 2 lichtpunten, 1 stopcontact

en tikken op **Применить (офлайн)** (Toepassen, offline). Het programma maakt zelf kringen, automaten,
differentiëlen en kabels volgens het AREI.

- «Garage: +2 stopcontacten» — toevoegen aan wat er is; «-1 lichtpunt» — weghalen.
- **Схема сейчас** (Schema nu) — uw schema als tekst; **Править как текст** (Als tekst bewerken) —
  aanpassen en opnieuw toepassen.
- **Пример** (Voorbeeld) — voorbeeldtekst invullen.
- **С Claude** (Met Claude) — begrijpt vrije tekst («in de keuken bij het raam twee dubbele
  stopcontacten…»); sleutel nodig (⋮ → Настройки ИИ, AI-instellingen). In de Nano-versie:
  **С Gemini Nano**, zonder sleutel.

Lager op dit tabblad: **Схема щита по фото** (Bordschema uit een foto: fotografeer een open bord — de AI
herkent de automaten), **Расчёт линий** (Kringberekening), **Распределение по фазам** (Fasenverdeling),
**Щиты и материалы** (Borden en materiaal).

</td></tr></table>

### Stap 9. PDF afdrukken

**⋮ → Экспорт PDF (EPLAN A3, все листы)** (Export PDF, alle bladen). Op de telefoon opent «Delen»
(mail, Drive, afdrukken), op Windows het venster «Opslaan als». In de PDF zit de volledige set:

| | |
|---|---|
| <img src="img/s1_titelblad.jpg" width="340" alt="Titelblad"> | **Titelblad** — vóór het schema van elk bord en onderverdeelbord: adres, klant, installateur met BTW en contact, gegevens van de aansluiting, lijst van de bladen. |
| <img src="img/s2_eendraadschema.jpg" width="340" alt="Eendraadschema"> | **Eendraadschema** — met benamingen (-Q0, -FD1, -F1…), kabels en puntnummers. |
| <img src="img/s3_situatieschema.jpg" width="340" alt="Situatieschema"> | **Situatieschema** — verdieping met punten, natte zones, tabel «Overzicht punten» en legende. |
| <img src="img/s4_bordaanzicht.jpg" width="340" alt="Bordaanzicht"> | **Bordaanzicht** — vooraanzicht van het bord met bezetting en reserve. |
| <img src="img/s6_stuklijst.jpg" width="340" alt="Stuklijst"> | **Stuklijst** — toestellen, punten, meters kabel, kast. |
| <img src="img/s5_berekeningen.jpg" width="340" alt="Berekeningen"> | **Berekeningen** — per kring: Ib, In, Iz, ΔU, Zs, Ik. |

Onderaan elk blad staat de titelhoek met uw gegevens (stap 2) en «Blad n / N».

Ook in het menu: **DXF** (alle bladen voor AutoCAD), **SVG** (huidig blad), **Перечень материалов (CSV)**
(stuklijst voor Excel), **Экспорт проекта (JSON)** (back-up).

---

## Een eigen project van nul

1. **⋮ → Новый проект** (Nieuw project).
2. **⋮ → Свойства проекта** — adres, klant, uw gegevens (stap 2).
3. **ИИ → Описание схемы** — som ruimtes en toestellen op, **Применить (офлайн)** (stap 8).
   Zo hebt u het snelst een eerste schema.
4. **План → + Комната** voor elke ruimte (naam, maten), daarna deuren en ramen.
5. **План → Со схемы** (Uit het schema) — de punten uit het schema plaatsen; extra punten met **Поставить**.
6. **Схема / Блоки** — nominale stromen, kabels en lengtes nakijken.
7. **ИИ → Проверка по AREI** — tot «Ошибок: 0» (0 fouten).
8. **Щит** — indeling en kast nakijken.
9. **⋮ → Экспорт PDF.**

Nog een bord nodig (garage, appartement, onderverdeelbord op een verdieping)? **Схема → Щиты →
Добавить щит…** (Bord toevoegen): een *onderverdeelbord* wordt gevoed vanuit een kring van een ander bord,
een *eigen aansluiting* heeft een eigen meter.

---

## Naslag

### Menu ⋮

| Item | Wat het doet |
|---|---|
| Свойства проекта (Projecteigenschappen) | Naam, adressen, klant, installateur (adres, BTW, telefoon, e-mail), bordnummer, aarding, Ra, Ik max, Zs net. |
| Новый проект (Nieuw project) | Leeg project (het vorige terug met ↶). |
| Примеры схем (Voorbeelden) | 4 voorbeelden: appartementsgebouw, woning, schema met fouten, woning met plan. Fictieve gegevens. |
| Экспорт PDF / DXF / SVG | Tekenbladen. |
| Перечень материалов (CSV) | Stuklijst voor Excel. |
| Экспорт / Импорт проекта (JSON) | Back-up en overzetten naar een ander toestel. |
| Профиль проверки (Controleprofiel) | Grenzen van de controle (ΔU, stopcontacten per kring, reserve…), presets AREI en Streng. Kan het AREI enkel strenger maken. |
| Настройки ИИ (AI-instellingen) | Anthropic API-sleutel voor Claude (blijft op dit toestel). |

### Wat het programma controleert

- Differentieel ≤ 300 mA aan de aansluiting; 30 mA voor badkamer, was-, droog- en vaatwasmachine, natte
  zones en buitenpunten; bij Ra 30–100 Ω 30 mA op alle kringen.
- Hoogstens 8 stopcontacten per kring; stopcontactkringen minstens 2,5 mm² en hoogstens 20 A.
- Kabelsectie past bij de automaat, rekening houdend met de legwijze (buis, bundel, temperatuur).
- Zware toestellen op een eigen kring; laadpaal op differentieel type A/B.
- Spanningsval ΔU ≤ 3 % voor verlichting en 5 % voor de rest.
- Kortsluitstroom groot genoeg om de automaat te laten afschakelen; onderbrekingsvermogen Icn ≥ Ik max.
- Natte zones V1/V2 en spatzone van de lavabo; buitenpunten.
- Belasting van de aansluiting, plaats en reserve in het bord.

### Handig om te weten

- **Dubbel stopcontact** = één punt: selecteer het punt op het plan → **+ розетка** (+ stopcontact).
- **Свободное расположение** (Vrije plaatsing) op het plan — een punt niet aan de muur (bv. een lichtpunt
  in het midden).
- **Buiten** kunt u ook punten plaatsen: bij de gevel komen ze aan de buitenmuur, verder weg staan ze vrij
  (tuin, terras); die kringen moeten op 30 mA.
- **Punt naar een andere kring** — selecteer het punt op het plan en kies in het menu een andere kring.
- **Wissel- en kruisschakelaar** staan in de lijst van toestellen.
- **Bordcomponent** (contactor, tijdrelais, overspanningsbeveiliging) — breedte in modules zelf invullen.

---

## Woordenlijst

| Term | Betekenis |
|---|---|
| **Eendraadschema** | Schema waarin elke kring met één lijn getekend is. Verplicht voor de keuring. |
| **Situatieschema** | Plan van de ruimtes met de plaats van de punten. |
| **AREI / RGIE** | Algemeen Reglement op de Elektrische Installaties. |
| **Keuring** | Controle van de installatie door een erkend organisme. |
| **Kring** | Eén stroomkring vanaf een automaat, bv. alle stopcontacten van de keuken. Letter A, B, C… |
| **Automaat** | Automatische schakelaar van een kring (-F1, -F2…). |
| **Differentieel** | Verliesstroomschakelaar (-FD1, -FI1…): 300 mA aan de aansluiting, 30 mA voor natte ruimtes. |
| **Hoofdschakelaar** | Algemene schakelaar (-Q0). |
| **TELLER** | Meter, de aansluiting op het net. |
| **(Onder)verdeelbord** | (Onder)verdeelbord, zekeringkast. |
| **Bordaanzicht** | Vooraanzicht van het bord. |
| **Stuklijst** | Materiaallijst. |
| **Punt** | Eén aansluitpunt: stopcontact, lichtpunt, schakelaar. Nummer A.1, A.2… |
| **ΔU** | Spanningsval in de kabel, in %. |
| **Ib / In / Iz** | Belastingsstroom / nominale stroom van de automaat / toelaatbare stroom van de kabel. |
| **Ik, Zs** | Kortsluitstroom en lusimpedantie — bepalen of de automaat op tijd afschakelt. |
| **TT, Ra** | Aardingsstelsel (in België meestal TT) en spreidingsweerstand van de aardelektrode. |
| **BTW** | Btw-nummer van de firma (BE 0123.456.789). |

---

## Veelgestelde vragen

**Er liep iets mis — hoe zet ik het terug?** De knop **↶** bovenaan maakt acties één voor één ongedaan.

**Waar wordt het project bewaard?** Automatisch, op het toestel. Voor een kopie: **⋮ → Экспорт проекта
(JSON)**; op een ander toestel openen met **Импорт проекта (JSON)**.

**Waarom is het stopcontact in de badkamer rood?** Het staat in natte zone V1/V2 of de kring heeft geen
30 mA. Verschuif het punt op het plan of tik op «Исправить» (Herstellen) op het tabblad **ИИ**.

**Zijn schema en plan twee aparte dingen?** Nee, één model: een punt op het plan is een toestel van het
schema. De knop **Со схемы** (Uit het schema) op het plan zet toestellen die nog niet op het plan staan.

**Waarom zijn er op het scherm minder bladen dan in de PDF?** Titelbladen staan enkel in PDF en DXF.

**Windows: het programma start niet.** Java 17+ is nodig: link **Java downloaden** in het Startmenu of
[Adoptium](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21).

**Is internet nodig?** Nee, behalve voor de functies met Claude. De Nano-variant met AI werkt volledig
op de telefoon.

**Mag ik deze PDF voorleggen op de keuring?** Het is een goede basis, maar de installateur is
verantwoordelijk voor het schema: controleer het vóór u het indient.

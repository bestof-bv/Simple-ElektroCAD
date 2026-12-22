# Simple ElektroCAD — handleiding voor beginners

*Versie 1.0.3 en hoger · Android en Windows 10/11 · [Français](manual-fr.md) · [English](manual-en.md) · [Русский](manual-ru.md)*

Simple ElektroCAD helpt u het Belgische **eendraadschema** en het **situatieschema** van een woning of
appartement te tekenen, controleert ze zelf op de regels van het AREI en drukt een volledige set A3-bladen
af (PDF, of DXF voor AutoCAD).

Deze handleiding neemt u bij de hand: eerst de installatie, dan kennismaking met een kant-en-klaar
voorbeeld (9 stappen, ongeveer 20 minuten), daarna hoe u een eigen project begint. Achteraan: naslag en
een woordenlijst.

> De controle in het programma is een vereenvoudigd model van het AREI voor woningen. Ze helpt de
> ontwerper, maar vervangt het reglement en de keuring niet.

> **Taal.** De app spreekt Nederlands, Frans, Engels en Russisch: **⋮ → Язык · Taal · Langue · Language**.
> Bij de eerste start kiest ze de taal van het toestel. De tekeningen zelf (PDF/DXF) zijn altijd in het
> Nederlands. De knoppen in deze handleiding staan zoals in de Nederlandse versie.

<img src="img/nl/17_language.png" width="250" alt="Taal kiezen">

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
- [PRO: AI met een abonnement](#pro-ai-met-een-abonnement)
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
   Galaxy S25/S26 e.a.), dan kan ook `SimpleElektroCAD-Nano-<versie>.apk`: AI op de telefoon zelf
   (met [PRO](#pro-ai-met-een-abonnement)).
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
<td width="40%"><img src="img/nl/01_start.png" width="300" alt="Leeg project op de telefoon"></td>
<td>

Bij de eerste start opent een leeg project «Mijn woning».

- **Bovenaan:** de naam van het project, de pijl **↶ Ongedaan maken** en **⋮ Menu**.
- **Onder de titel** (op het tabblad Schema): **Borden**, **Overzicht**,
  bladeren **‹ 1/3 ›**.
- **In het midden:** het tekenblad. Met twee vingers zoomen en verschuiven.
- **Onderaan vijf tabbladen:**
  - **Schema** — het eendraadschema;
  - **Plan** — het situatieschema;
  - **Bord** — hoe het bord er vooraan uitziet;
  - **Blokken** — het schema als lijst, om te bewerken;
  - **AI** — beschrijving, controle, berekening. Het rode bolletje met een getal = aantal fouten.

Het project wordt vanzelf bewaard — er is geen knop «Opslaan».

</td></tr></table>

Op Windows is alles hetzelfde, enkel breder; zoomen met het muiswiel, verschuiven door te slepen:

<img src="img/nl/13_windows.png" width="720" alt="Programmavenster op Windows">

---

## Eerste project, stap voor stap

### Stap 1. Een voorbeeld openen

<table><tr>
<td width="33%"><img src="img/nl/02_menu.png" width="250" alt="Menu"></td>
<td width="33%"><img src="img/nl/04_examples.png" width="250" alt="Voorbeelden"></td>
<td>

1. Tik op **⋮** (menu) rechtsboven.
2. Kies **Voorbeeldschema's**.
3. Tik op **Woning met grondplan**.

Het voorbeeld heeft al een schema, een verdieping en een bord — ideaal om alles uit te proberen.
Er kan niets mislopen: elke actie maakt u ongedaan met **↶**.

</td></tr></table>

### Stap 2. Projecteigenschappen en uw gegevens

<table><tr>
<td width="33%"><img src="img/nl/03_project.png" width="250" alt="Projecteigenschappen"></td>
<td width="33%"><img src="img/nl/03b_project_installer.png" width="250" alt="Gegevens installateur"></td>
<td>

**Projecteigenschappen**. Dit komt in de titelhoek van elk blad en op het titelblad:

- **Naam** — bv. «ALGEMEEN BORD»;
- **Adres van de installatie**, **Klant** en diens adres;
- **Bordnummer**;
- **Installateur**: firma, adres, **BTW-nummer**, **Telefoon**, e-mail;
- **Getekend** — uw initialen, **Datum**.

Lager (scrollen) staan de netgegevens: **aardingsstelsel** (in België meestal TT), **Ra** van de
aardelektrode, **Ik max** van de netbeheerder. Weet u ze niet, laat ze dan staan.

Tik op **Opslaan**.

</td></tr></table>

### Stap 3. Het schema

<table><tr>
<td width="33%"><img src="img/nl/05_schema.png" width="250" alt="Schema"></td>
<td width="33%"><img src="img/nl/06_schema_edit.png" width="250" alt="Automaat bewerken"></td>
<td>

Tabblad **Schema** — eendraadschema in EPLAN-stijl. Spreid twee vingers om in te zoomen.

**Tik op een automaat** — onderaan verschijnt een paneel:

- **− 20 A +** — nominale stroom van de automaat;
- **− 2,5 mm² +** — kabelsectie;
- curve, polen, kabellengte;
- een rekenregel: Ib, Iz, **ΔU** (spanningsval), Ik;
- **Alle eigenschappen**, **Toevoegen**, 🗑 verwijderen.

Alles wordt meteen herberekend. Zet de sectie eens op 1,5 mm² — de automaat wordt rood (fout) en het
getal op het tabblad **AI** stijgt. Terug met **↶**.

**‹ 1/6 ›** — bladeren; **Overzicht** — compacte weergave in plaats van het A3-blad.

</td></tr></table>

### Stap 4. Blokken: een stopcontact toevoegen

<table><tr>
<td width="33%"><img src="img/nl/07_blocks.png" width="250" alt="Blokken"></td>
<td>

Tabblad **Blokken** toont het schema als lijst: aansluiting **TELLER** →
**Hoofddifferentieel** → kringen **A Keuken, B Living…** → punten **A.1, A.2…** (stopcontacten, licht).

- **+** rechts van een regel — een blok erin toevoegen. Bv. **+** bij de kring «Keuken» → stopcontact.
  Het programma biedt enkel aan wat daar mag.
- **⋮** — blokmenu: hoger / lager, dupliceren, hernoemen, verplaatsen naar…, verwijderen, alle eigenschappen.
- **⠿** links — het blok vastnemen en ergens anders neerzetten (andere kring, ander differentieel).
- Potlood bij de naam van het bord — bord hernoemen; **+ Bord** — nog een bord toevoegen.

</td></tr></table>

Op Windows hetzelfde in een breed venster:

<img src="img/nl/16_windows_blocks.png" width="720" alt="Blokken op Windows">

### Stap 5. Het situatieschema

<table><tr>
<td width="33%"><img src="img/nl/08_plan.png" width="250" alt="Plan op de telefoon"></td>
<td>

Tabblad **Plan**. De knoppen bovenaan:

- **Gelijkvloers** — de verdieping (menu: nieuwe verdieping, hernoemen, verwijderen);
- **+ Kamer** — nieuwe kamer (naam, breedte, diepte), daarna in haar menu deuren en ramen;
- **Selectie** — kiezen en verslepen: een ruimte eerst aantikken, dan slepen
  (aan een rand of hoek = maat wijzigen);
- **Plaatsen** — stopcontacten, licht, schakelaars: **elke tik = een nieuw punt**;
  stopcontacten en schakelaars kleven vanzelf aan de muur;
- **Meubels** — kast, tafel, bad, douche, lavabo (stippellijn, niet in het schema).

Kies vóór het plaatsen een **kring** (bv. «A Keuken») — het punt komt daarin. Kiest u een
**groep (differentieel)**, dan maakt het programma zelf een nieuwe automaat met de juiste kabel.

</td></tr></table>

<img src="img/nl/14_windows_plan.png" width="720" alt="Plan op Windows">

Kijk naar de badkamer: rond bad en douche staat een stippellijn **V1 / V2**. Dat zijn de natte zones
volgens het AREI: een stopcontact of schakelaar daarin is een fout.

### Stap 6. Het bordaanzicht

<table><tr>
<td width="33%"><img src="img/nl/09_board.png" width="250" alt="Bord"></td>
<td>

Tabblad **Bord** — hoe het bord er vooraan uitziet: DIN-rails, toestellen op ware breedte, opschriften.

- De kast wordt zelf gekozen (Hager Volta, Gamma, Vega, Vega D); een andere met de knop bovenaan
  (**Gamma 2×13**).
- **Tik op een toestel** — naar links/rechts, een rij hoger/lager, reserve invoegen.
- **Auto** — de automatische indeling terugzetten.

Nieuwe kringen uit het schema komen vanzelf in het bord.

</td></tr></table>

<img src="img/nl/15_windows_board.png" width="720" alt="Bord op Windows">

### Stap 7. De AREI-controle

<table><tr>
<td width="33%"><img src="img/nl/11_ai_errors.png" width="250" alt="AREI-controle"></td>
<td width="33%"><img src="img/nl/12_schema_errors.png" width="250" alt="Fouten op het schema"></td>
<td>

Open hiervoor het voorbeeld **Fouten om te controleren** via ⋮ → Voorbeeldschema's.

Scroll op het tabblad **AI** naar **Keuring volgens AREI**: het aantal fouten en
waarschuwingen, daaronder elke opmerking in gewone woorden. Bv. «Kring C: wasmachine — differentieel
30 mA vereist».

- de blauwe link onder de opmerking (**Kring onder differentieel 30 mA plaatsen**) —
  één ding herstellen;
- **Tonen** — naar die plaats op het schema (rood gemarkeerd);
- **Alles automatisch herstellen**.

Tik op «Alles automatisch herstellen» en bekijk het schema. Niet goed? **↶**.

</td></tr></table>

### Stap 8. Schema uit een beschrijving

<table><tr>
<td width="33%"><img src="img/nl/10_ai.png" width="250" alt="Beschrijving"></td>
<td>

Bovenaan het tabblad **AI** staat **Beschrijving van het schema**. U hoeft niet te tekenen, u kunt schrijven:

> Keuken: 6 stopcontacten, kookplaat, oven, vaatwasser; Badkamer: 2 lichtpunten, 1 stopcontact

en tikken op **Toepassen (offline)**. Het programma maakt zelf kringen, automaten,
differentiëlen en kabels volgens het AREI.

- «Garage: +2 stopcontacten» — toevoegen aan wat er is; «-1 lichtpunt» — weghalen.
- **Schema nu** — uw schema als tekst; **Als tekst bewerken** —
  aanpassen en opnieuw toepassen.
- **Voorbeeld** — voorbeeldtekst invullen.
- **Met Claude** — begrijpt vrije tekst («in de keuken bij het raam twee dubbele
  stopcontacten…»). Dit is een functie van [PRO](#pro-ai-met-een-abonnement). In de Nano-versie: **Met Gemini Nano**, ook met PRO.

Lager op dit tabblad: **Bordschema van foto**, **Kringberekening**, **Verdeling over de fasen**,
**Borden en materiaal**.

</td></tr></table>

### Stap 9. PDF afdrukken

**⋮ → PDF exporteren (EPLAN A3, alle bladen)**. Op de telefoon opent «Delen»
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

Ook in het menu: **DXF** (alle bladen voor AutoCAD), **SVG** (huidig blad), **Materiaallijst (CSV)**
(stuklijst voor Excel), **Project exporteren (JSON)**.

---

## Een eigen project van nul

1. **Nieuw project**.
2. **⋮ → Projecteigenschappen** — adres, klant, uw gegevens (stap 2).
3. **AI → Beschrijving van het schema** — som ruimtes en toestellen op, **Toepassen (offline)**.
   Zo hebt u het snelst een eerste schema.
4. **Plan → Kamer** voor elke ruimte (naam, maten), daarna deuren en ramen.
5. **Uit het schema** — de punten uit het schema plaatsen; extra punten met **Plaatsen**.
6. **Schema / Blokken** — nominale stromen, kabels en lengtes nakijken.
7. **AI → Keuring volgens AREI** — tot «0 fouten».
8. **Bord** — indeling en kast nakijken.
9. **⋮ → PDF exporteren.**

Nog een bord nodig (garage, appartement, onderverdeelbord op een verdieping)? **Schema → Borden →
Bord toevoegen…**: een *onderverdeelbord* wordt gevoed vanuit een kring van een ander bord,
een *eigen aansluiting* heeft een eigen meter.

---

## PRO: AI met een abonnement

Alles wat u hierboven zag — schema, plan, bord, AREI-controle, PDF en DXF — is en blijft **gratis**.
Met **PRO** komt de AI erbij:

- **Met Claude** (stap 8): een schema uit vrije tekst;
- **Bordschema van foto**: een schema uit een foto van een bestaand bord;
- **Analyse** van het schema door de AI.

De AI werkt via de server van Simple ElektroCAD zolang uw abonnement loopt.

| | |
|---|---|
| Prijs | **€ 9,99 excl. btw per maand** (u betaalt € 12,09 incl. 21 % btw) |
| Betalen | via Mollie: Bancontact, iDEAL, kaart; daarna elke maand automatisch |
| Opzeggen | op elk moment in de app; PRO blijft werken tot het einde van de betaalde maand |

### PRO starten, stap voor stap

<table><tr>
<td width="50%"><img src="img/nl/18_pro.png" width="250" alt="PRO: aanmelden"></td>
<td width="50%"><img src="img/nl/19_pro_active.png" width="250" alt="PRO actief"></td>
</tr></table>

1. **⋮ → PRO**. Het venster toont wat PRO doet en de prijs.
2. Vul uw **e-mail** in en tik op **Code ontvangen**. Een wachtwoord is niet nodig.
3. Open de mail van Simple ElektroCAD, typ de **code van 6 cijfers** in en tik op **Aanmelden**.
   (Geen mail? Kijk bij ongewenste mail. **Ander e-mailadres** brengt u terug.)
4. Tik op **PRO nemen · € 9,99 excl. btw per maand**. De browser opent de betaalpagina van Mollie.
5. Betaal. Daarna ziet u de pagina «Bedankt»; ga terug naar de app.
6. Tik op **Status vernieuwen**. Er staat nu in het groen **PRO actief, volgende verlenging …**.

Op het tabblad **AI** werken de knoppen met Claude meteen. Zonder PRO opent een tik op zo'n knop
het PRO-venster.

### AI-gebruik

In **⋮ → PRO** ziet u **AI deze maand: … tokens**: hoeveel tekst de AI deze maand voor u gelezen en
geschreven heeft (een token is ongeveer een lettergreep). De teller begint opnieuw op de 1e van de
maand. Een schema uit een beschrijving gebruikt meestal enkele duizenden tokens.

Het abonnement dekt normaal gebruik. Bij ongewoon veel gebruik kan de AI tot de 1e van de volgende
maand weigeren; al de rest van het programma werkt gewoon verder.

### Opzeggen en afmelden

- **Abonnement opzeggen** → **Ja, opzeggen**. Mollie schrijft niets meer af; PRO werkt tot de
  datum die in het venster staat. Later kunt u opnieuw **PRO nemen**.
- **Afmelden** — meldt dit toestel af. Uw abonnement loopt door; meld u aan met hetzelfde e-mailadres
  om het op een ander toestel (telefoon of Windows) te gebruiken.

### Als iets niet lukt

| Wat u ziet | Wat te doen |
|---|---|
| «Betaling nog niet bevestigd» | Wacht een minuut en tik op **Status vernieuwen**. |
| «Betaling mislukt» | Tik opnieuw op **PRO nemen** en betaal opnieuw. |
| De AI zegt dat het gebruik voor deze maand op is | Wacht tot de 1e van de maand. |
| «Meld u opnieuw aan» | **⋮ → PRO**, vraag een nieuwe code aan. |
| Geen internet | De AI werkt niet; al de rest wel. |

---

## Naslag

### Menu ⋮

| Item | Wat het doet |
|---|---|
| Projecteigenschappen | Naam, adressen, klant, installateur (adres, BTW, telefoon, e-mail), bordnummer, aarding, Ra, Ik max, Zs net. |
| Nieuw project | Leeg project (het vorige terug met ↶). |
| Voorbeeldschema's | 4 voorbeelden: appartementsgebouw, woning, schema met fouten, woning met plan. Fictieve gegevens. |
| PDF / DXF / SVG exporteren | Tekenbladen. |
| CSV | Stuklijst voor Excel. |
| JSON | Back-up en overzetten naar een ander toestel. |
| Keuringsprofiel | Grenzen van de controle (ΔU, stopcontacten per kring, reserve…), presets AREI en Streng. Kan het AREI enkel strenger maken. |
| PRO | Aanmelden met een code per e-mail, abonnement nemen of opzeggen, status en AI-tokens van deze maand. |
| Язык · Taal · Langue · Language | Taal van de app: Nederlands, Français, English, Русский. |
| Handleiding (PDF) | Opent deze handleiding in de taal van de app. |
| Controleren op updates | Vergelijkt met de nieuwste versie op GitHub en geeft de link naar het juiste bestand (APK of Windows-installatie). Dat gebeurt ook vanzelf, één keer per dag bij het starten. |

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

- **Pictogrammen** — in de lijst Blokken, in het menu **+** en bij het plaatsen op het plan staat bij elk
  toestel zijn symbool: stopcontact, lichtpunt, schakelaars zoals op het situatieschema, toestellen met hun
  pictogram, automaat en differentieel zoals op het eendraadschema.
- **Dubbel stopcontact** = één punt: selecteer het punt op het plan → **+ stopcontact**.
- **Vrije plaatsing** op het plan — een punt niet aan de muur (bv. een lichtpunt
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

**Waar wordt het project bewaard?** Automatisch, op het toestel. Voor een kopie: **⋮ → Project exporteren
(JSON)**; op een ander toestel openen met **Project importeren (JSON)**.

**Waarom is het stopcontact in de badkamer rood?** Het staat in natte zone V1/V2 of de kring heeft geen
30 mA. Verschuif het punt op het plan of tik op «Herstellen» op het tabblad **AI**.

**Zijn schema en plan twee aparte dingen?** Nee, één model: een punt op het plan is een toestel van het
schema. De knop **Uit het schema** op het plan zet toestellen die nog niet op het plan staan.

**Waarom zijn er op het scherm minder bladen dan in de PDF?** Titelbladen staan enkel in PDF en DXF.

**Windows: het programma start niet.** Java 17+ is nodig: link **Java downloaden** in het Startmenu of
[Adoptium](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21).

**Is internet nodig?** Nee, behalve voor de functies met Claude (PRO). De Nano-variant werkt met de AI
op de telefoon zelf, maar controleert het PRO-abonnement online.

**Wat kost PRO en wat krijg ik?** € 9,99 excl. btw per maand voor de AI-functies. Zie
[PRO](#pro-ai-met-een-abonnement). Al de rest is gratis.

**Krijg ik een factuur?** Mollie stuurt na elke betaling een bevestiging naar uw e-mail.

**Mag ik deze PDF voorleggen op de keuring?** Het is een goede basis, maar de installateur is
verantwoordelijk voor het schema: controleer het vóór u het indient.

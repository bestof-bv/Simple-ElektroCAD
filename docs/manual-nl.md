# Simple ElektroCAD — handleiding voor beginners

*Versie 1.2.1 en hoger · Android en Windows 10/11 · [Français](manual-fr.md) · [English](manual-en.md) · [Русский](manual-ru.md)*

Met Simple ElektroCAD tekent u de elektrische installatie van een woning of appartement. U krijgt:

- het **eendraadschema**: het schema van het verdeelbord, met één lijn per kring;
- het **situatieschema**: het grondplan met de plaats van elk stopcontact, lichtpunt en elke schakelaar;
- een **controle** op de regels van het AREI, het Belgische reglement;
- een volledige **set A3-bladen** om af te drukken of door te sturen (PDF, of DXF voor AutoCAD).

U begint met de installatie. Daarna probeert u alles uit op een voorbeeld: 9 korte stappen, samen ongeveer
20 minuten. Dan weet u genoeg om een eigen project te maken. Achteraan staan een naslag en een woordenlijst.

> **Let op.** De app controleert de belangrijkste regels van het AREI voor woningen. Ze vervangt het
> reglement en de keuring niet. U blijft zelf verantwoordelijk voor het schema.

> **Taal.** De app is er in het Nederlands, Frans, Engels en Russisch. U kiest de taal via
> **⋮ → Язык · Taal · Langue · Language**. De tekeningen zelf zijn altijd in het Nederlands, zoals de
> keuring ze vraagt.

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
- [Laadpaal, zonnepanelen en batterij](#laadpaal-zonnepanelen-en-batterij)
- [PRO: AI met een abonnement](#pro-ai-met-een-abonnement)
- [Naslag](#naslag)
- [Woordenlijst](#woordenlijst)
- [Veelgestelde vragen](#veelgestelde-vragen)

---

## Wat u nodig hebt

- Een telefoon met Android 8.0 of nieuwer, **of** een computer met Windows 10 of 11 (64-bit).
- Op Windows ook **Java** (versie 17 of nieuwer). Dat is gratis; hieronder leest u waar u het vindt.
- Internet hebt u alleen nodig om de app te downloaden en voor de AI (PRO). Al de rest werkt zonder internet.
- Handig om bij de hand te hebben: een plan van de woning met de maten van de kamers, en een lijstje van
  wat waar komt (stopcontacten, licht, toestellen zoals oven of wasmachine).

---

## Installatie

### Android

1. Open op uw telefoon de website [simple-ecad.hvac-service.be](https://simple-ecad.hvac-service.be/).
2. Tik op **APK downloaden**.
   Hebt u een recente telefoon met Gemini Nano (bv. Pixel 9/10 of Galaxy S25/S26)? Dan kunt u ook
   **Nano-APK downloaden** kiezen. De AI werkt dan op de telefoon zelf (met
   [PRO](#pro-ai-met-een-abonnement)).
3. Open het gedownloade bestand. Android vraagt of u apps uit deze bron wilt installeren. Tik op **Toestaan**.
4. Klaar: het pictogram **Simple ElektroCAD** staat bij uw apps.

### Windows 10/11

1. **Installeer Java**, als u het nog niet hebt. Open
   [Adoptium Temurin JRE 21](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21),
   kies **JRE** en het **.msi**-bestand, en installeer het zoals elk ander programma.
2. Open de website [simple-ecad.hvac-service.be](https://simple-ecad.hvac-service.be/) en klik op **Installatie (.exe)**.
   (Er is ook een .msi-pakket, voor wie dat liever heeft.)
3. Start het bestand. Ziet u een blauw venster van Windows (SmartScreen)? Klik op **Meer info** en dan op
   **Toch uitvoeren**. Dat venster komt omdat het programma geen digitale handtekening heeft; het is veilig.
4. Klaar: Simple ElektroCAD staat in het Startmenu en op het bureaublad.
   Ontbreekt Java toch, dan opent de app zelf de downloadpagina.

---

## Het scherm

<table><tr>
<td width="40%"><img src="img/nl/01_start.png" width="300" alt="Leeg project op de telefoon"></td>
<td>

De eerste keer opent de app een leeg project met de naam «Mijn woning».

- **Bovenaan** staan de naam van het project, de pijl **↶** (ongedaan maken) en **⋮** (het menu).
- **In het midden** ziet u het tekenblad. Zoom en schuif met twee vingers.
- **Onderaan** staan vijf tabbladen:
  - **Schema** — het eendraadschema;
  - **Plan** — het grondplan (situatieschema);
  - **Bord** — hoe het verdeelbord er vooraan uitziet;
  - **Blokken** — het schema als lijst, om dingen toe te voegen of te verplaatsen;
  - **AI** — controle, berekeningen en een schema uit een beschrijving.
    Een rood bolletje met een getal betekent: zoveel fouten.

U hoeft nooit op «Opslaan» te drukken. De app bewaart alles zelf.

</td></tr></table>

**Op een tablet of computer** is het scherm breed. Links staan de hulpmiddelen, rechts
de eigenschappen van wat u aantikt. De tabbladen staan bovenaan, met één extra: **Naast elkaar** (schema en plan tegelijk). Meer plaats nodig?
Tik op **‹** of **›** boven een paneel: het klapt dicht. Zoom met het muiswiel of met **−** en **+** onder de tekening.

<img src="img/nl/13_windows.png" width="720" alt="Programmavenster op Windows">

---

## Eerste project, stap voor stap

U werkt op een kant-en-klaar voorbeeld, dus u kunt niets kapotmaken. Negen korte stappen, samen ongeveer
20 minuten. Volg ze op de telefoon of op de computer: de knoppen heten overal hetzelfde.

### Stap 1. Een voorbeeld openen

*Waarom: op een voorbeeld kunt u alles proberen zonder iets kapot te maken.*

<table><tr>
<td width="33%"><img src="img/nl/02_menu.png" width="250" alt="Menu"></td>
<td width="33%"><img src="img/nl/04_examples.png" width="250" alt="Voorbeelden"></td>
<td>

1. Tik rechtsboven op **⋮**.
2. Tik op **Voorbeeldschema's**.
3. Tik op **Woning met grondplan**.

Het voorbeeld opent. Er staan al een schema, een grondplan en een verdeelbord in.

Bent u ergens niet tevreden over? Tik op **↶**. Zo maakt u elke stap ongedaan.

</td></tr></table>

### Stap 2. Projecteigenschappen en uw gegevens

*Waarom: deze gegevens komen op elk blad. De keurder ziet zo voor welk adres het schema is en wie het tekende.*

<table><tr>
<td width="33%"><img src="img/nl/03_project.png" width="250" alt="Projecteigenschappen"></td>
<td width="33%"><img src="img/nl/03b_project_installer.png" width="250" alt="Gegevens installateur"></td>
<td>

1. Tik op **⋮** en dan op **Projecteigenschappen**.
2. Vul in wat u weet:
   - de **naam** van het bord, bv. «ALGEMEEN BORD»;
   - het **adres van de installatie**, de **klant** en diens adres;
   - het **bordnummer**;
   - uw gegevens als **installateur**: firma, **hoedanigheid** (bv. installateur of eigenaar), adres,
     **btw-nummer**, telefoon en e-mail;
   - bij **Getekend** uw initialen, de **datum** en de **versie** van de tekeningen (1, 2, …).
   Het AREI vraagt dat die gegevens op elk blad staan.
3. Scroll naar beneden. Daar staan de gegevens van de aansluiting op het net.
   Weet u ze niet? Laat ze dan gewoon staan. De standaardwaarden passen voor de meeste Belgische woningen.
4. Tik op **Opslaan**.

</td></tr></table>

### Stap 3. Het schema

*Waarom: hier ziet u het eendraadschema zoals het op papier komt, en past u een kring aan.*

<table><tr>
<td width="33%"><img src="img/nl/05_schema.png" width="250" alt="Schema"></td>
<td width="33%"><img src="img/nl/06_schema_edit.png" width="250" alt="Automaat bewerken"></td>
<td>

1. Tik onderaan op **Schema**. U ziet het eendraadschema. Zoom in met twee vingers.
2. Tik op een **automaat**: de schakelaar die één kring beveiligt. Onderaan opent een paneel.
3. Pas aan met **−** en **+**:
   - de **ampère** van de automaat, bv. 20 A;
   - de **dikte van de kabel**, bv. 2,5 mm².
4. Onder de knoppen staan de berekende waarden. **ΔU** is het spanningsverlies in de kabel: hoe langer
   en dunner de kabel, hoe hoger dit getal.

Probeer het: zet de kabel op 1,5 mm². De automaat wordt rood. Dat betekent: deze kabel is te dun voor
deze automaat. Het getal op het tabblad **AI** gaat omhoog. Tik op **↶** om het terug te zetten.

Onder elke automaat staat de **naam van de kring**, bv. «Stopcontacten keuken». De app maakt die naam zelf uit de
punten en de kamer. Liever een eigen naam? Vul **Label** in bij de automaat.

Past het schema niet op één blad? Met **‹** en **›** bladert u verder. **Overzicht** toont het schema compacter.

</td></tr></table>

### Stap 4. Blokken: een stopcontact toevoegen

*Waarom: in de lijst voegt u snel iets toe of verplaatst u het, zonder te tekenen.*

<table><tr>
<td width="33%"><img src="img/nl/07_blocks.png" width="250" alt="Blokken"></td>
<td>

Tik onderaan op **Blokken**. U ziet het schema als lijst, van boven naar onder:
de **TELLER** (de aansluiting), het **hoofddifferentieel**, de **kringen** (A: -F1 – Stopcontacten keuken, B: -F2 – Stopcontacten living…) en per kring
de **punten** (A.1, A.2…: stopcontacten, lichtpunten).

Zo voegt u een stopcontact toe:

1. Tik op **+** naast de kring «Keuken». U ziet groepen: **Stopcontacten**, **Verlichting**, **Bediening**…
2. Tik op **Stopcontacten** en kies: gewoon, dubbel, drievoudig, viervoudig of spatwaterdicht.
   Het nieuwe stopcontact staat onderaan de kring.

Een dubbel, drievoudig of viervoudig stopcontact telt als **één punt**. Zo telt het AREI ook: hoogstens acht
enkele of meervoudige stopcontacten per kring.

De app toont alleen wat op die plaats mag volgens het AREI.

</td></tr></table>

<table><tr>
<td width="50%"><img src="img/nl/21_picker_groups.png" width="250" alt="De groepen"></td>
<td width="50%"><img src="img/nl/22_picker_sockets.png" width="250" alt="De stopcontacten"></td>
</tr></table>

<!-- page -->

Nog meer mogelijkheden:

- **⋮** naast een blok: hoger of lager zetten, kopiëren, hernoemen, verplaatsen of verwijderen.
- **⠿** links van een blok: houd vast en sleep het naar een andere kring.
- **+ Bord** bovenaan: een tweede verdeelbord toevoegen.

Op een tablet of computer staan de eigenschappen van het blok naast de lijst:

<img src="img/nl/16_windows_blocks.png" width="720" alt="Blokken op Windows">

### Stap 5. Het situatieschema

*Waarom: het situatieschema toont de keurder waar elk punt in de woning zit.*

Tik op **Plan**. Op een tablet of computer ziet u dit scherm:

- **Gelijkvloers** — de verdieping. Tik erop om een verdieping toe te voegen of te hernoemen.
- **Selectie** — iets kiezen en verslepen. Sleep aan een rand of hoek om een kamer groter of kleiner te maken.
- **Kabel** — de weg van de kabel tekenen en zijn lengte meten. Zie verder in deze stap.
- **Kamer** — een kamer toevoegen. Geef een naam, breedte en diepte. Deuren en ramen voegt u daarna toe
  via het menu van de kamer.
- **Alles vastzetten** — kamers en meubels blijven staan, ook als u er met de vinger over schuift.
- **Grondplan** — het plan van de architect onder uw tekening leggen. Zie verder in deze stap.
- **Kamer overtrekken** — een kamer tekenen door twee hoeken aan te tikken.
- **Componenten** — alles wat u op het plan kunt zetten. Tik op een symbool en daarna op het plan. Elke tik
  zet een nieuw punt. Onderaan de lijst staan **Aansluiting en aarding** en **Meubels**.
- **Kringen** — alle kringen met hun kabellengte. Tik op een kring om zijn kabel te zien.
- **Eigenschappen** — wat u aantikt, past u hier aan.

<img src="img/nl/14_windows_plan.png" width="720" alt="Plan op een tablet of computer">

<!-- page -->

<table><tr>
<td width="33%"><img src="img/nl/08_plan.png" width="250" alt="Plan op de telefoon"></td>
<td>

**Op de telefoon** staan dezelfde knoppen boven het plan. Tik op **Plaatsen** voor stopcontacten, licht en
schakelaars, of op **Meubels** voor een kast, een bad of een lavabo. De eigenschappen staan onderaan.

Kies vóór het plaatsen een **kring**, bv. «A · -F1 – Stopcontacten keuken». Het nieuwe punt komt dan in die kring.

Kijk eens naar de badkamer. Rond het bad en de douche staat een stippellijn met **V1** en **V2**. Dat zijn
de natte zones. Daar mag geen stopcontact of schakelaar komen. Zet u er toch een, dan meldt de app een fout.

<img src="img/d_badkamer.jpg" width="420" alt="Badkamer met natte zones V1 en V2">

</td></tr></table>

<!-- page -->

<table><tr>
<td width="33%"><img src="img/nl/25_cable.png" width="250" alt="Kabels op de telefoon"></td>
<td>

**Kabels leggen.** De app zoekt zelf een weg door het huis. U kunt die daarna aanpassen.

1. Tik op **Kabel**.
2. Kies de **kring**.
3. Tik op **Aanleggen**. De app tekent de kabel van het bord door de gang en de deuren naar alle punten, en meet hem.
   De stukken omhoog en omlaag telt ze mee. **Alles aanleggen** doet dit voor alle kringen zonder kabel.

Teken eerst de deuren. Zonder deur gaat de kabel door de muur, en de app zegt hoeveel gaten u moet boren.

Loopt de kabel anders? **Sleep aan de lijn.** Of teken hem zelf: tik op elk punt, in de volgorde waarin de kabel loopt.
Voor een aftakking tikt u op **Nieuwe aftakking**, dan op de kabel en dan op het punt.

<img src="img/d_kabels.jpg" width="420" alt="Kabelplan van een woning">

</td></tr></table>

<!-- page -->

**Lengte nakijken.** Zo weet u hoeveel kabel u nodig hebt, en of hij niet te lang wordt. Bij elke kring ziet u:

- **Tot het verste punt** — met deze lengte rekent de app het spanningsverlies en de kortsluitstroom uit.
- **Met reserve** — zoveel meter komt op de stuklijst.
- **Groen of rood** — zo lang mag de kabel zijn. Rood is te lang: neem een dikkere kabel of een kortere weg.
- **… m in het schema zetten** — neemt de gemeten lengte over in het schema.
- **Kabelinstellingen** — hoe hoog de kabel loopt (gewoonlijk 2,5 m), de reserve, en door de deuren of rechtdoor.

<img src="img/d_kabellengtes.jpg" width="420" alt="Lengte van elke kabel op het kabelplan">

<!-- page -->

**Twee bladen: stroom en licht.** Zo ziet u op elk blad alleen wat u nodig hebt.

1. Tik bovenaan op **Blad: Alles**. Op een tablet of computer: kijk rechts bij **Op het blad**.
2. Kies **Stopcontacten en schakelaars** of **Verlichting**.
3. Tik op **Aanleggen**. De app legt alleen de kabels van dat blad. De andere blijven liggen.

Wat vindt u waar?

- **Stopcontacten en schakelaars** — de kabel van het bord naar de stopcontacten, de toestellen en de schakelaars.
- **Verlichting** — de draad van de schakelaar naar de lampen, als vrije boog. Elke groep lampen heeft een eigen kleur. Het stuk langs de muur telt mee.
- **Wissel- en kruisschakelaars** — de draad loopt van schakelaar naar schakelaar, en dan naar de lamp.

Ligt de boog in de weg? **Sleep eraan.** De schakelaars staan op beide bladen, elke meter kabel maar op één.

<img src="img/d_kracht.jpg" width="420" alt="Blad stopcontacten en schakelaars">
<img src="img/d_licht.jpg" width="420" alt="Blad verlichting">

<!-- page -->

**Het plan van de architect overtrekken.** Zo krijgen de kamers meteen de juiste maat.

1. Tik op **Grondplan** en dan op **Plan laden**. Kies een foto of scan (JPG, PNG) of een DXF-tekening.
2. Tik op **Schaal met twee punten**. Tik twee punten aan waarvan u de afstand kent, bv. de hoeken van de gevel.
   Vul de afstand in en tik op **Toepassen**. Bij een DXF klopt de schaal meestal al.
3. Tik op **Kamer overtrekken** en typ de naam. Tik een hoek van de kamer aan, en dan de hoek schuin ertegenover.
   Doe dit voor elke kamer. De muren kleven aan de kamers ernaast.

Deuren en ramen voegt u daarna toe via het menu van de kamer.

<img src="img/nl/26_underlay.png" width="720" alt="Grondplan van de architect onder de kamers">

<!-- page -->

**Het grondplan goed leggen.** Tik op **Grondplan**. Versleep het plan met de vinger of de muis op zijn plaats. U ziet ook deze instellingen:

- **Dekking** — maak het plan bleker of donkerder.
- **Draaiing** — draai een scheve scan recht, in stappen van een halve graad.
- **Tonen** — verberg het plan even, zonder het te verwijderen.
- **Mee afdrukken** — vink dit aan als het plan op de PDF moet. Anders staat het er niet op.
- **Lagen van de tekening** — alleen bij een DXF, op een breed scherm. Zet uit wat u niet nodig hebt, bv. de meubels.

Hebt u een **DWG**? Bewaar hem in uw CAD-programma als DXF. Hebt u een **PDF**? Bewaar de pagina als JPG of PNG.

<img src="img/nl/29_underlay_settings.png" width="300" alt="Instellingen van het grondplan">

<!-- page -->

**Kringlijnen: welke punten horen samen?** Een boog verbindt de punten van één kring. Van een schakelaar loopt hij naar de lampen
die hij bedient. De weg van de kabel ziet u onder **Kabel**.

- Tik op de telefoon op **Kringlijnen**. Op een tablet of computer staan de knoppen rechts, bij **Op het blad**.
- **Alle** toont alle kringen. Bij **Actieve kring** kiest u één kring; de andere punten worden grijs.
- Op de afdruk staan altijd alle kringen, behalve als u **Geen** kiest.

<img src="img/nl/28_lines.png" width="720" alt="Kringlijnen op het plan">

<!-- page -->

**Schema en plan naast elkaar.** Op een tablet of computer ziet u beide tegelijk.

- Tik bovenaan op **Naast elkaar**. Links staat het schema, rechts het plan.
- Tik in het schema op een punt. Het plan toont waar het zit. Andersom werkt het ook.
- Verandert u links iets, dan ziet u het rechts meteen.

<img src="img/nl/27_split.png" width="720" alt="Schema en plan naast elkaar">

### Stap 6. Het bordaanzicht

*Waarom: zo ziet u of alles in de kast past, en hoe u het bord gaat bouwen.*

<table><tr>
<td width="33%"><img src="img/nl/09_board.png" width="250" alt="Bord"></td>
<td>

Tik onderaan op **Bord**. U ziet het verdeelbord van voren: de rails, elk toestel zo breed als in het
echt, met het opschrift erop.

- De app kiest zelf een passende kast van Hager. Wilt u een andere? Tik op de naam van de kast,
  bv. **Gamma 2×13**.
- Tik op een toestel om het naar links, rechts, een rij hoger of lager te zetten, of om een vrije plaats
  (reserve) in te voegen.
- **Auto** zet alles terug zoals de app het voorstelde.

Voegt u in het schema een kring toe, dan verschijnt die vanzelf in het bord.

</td></tr></table>

<img src="img/nl/15_windows_board.png" width="720" alt="Bord op Windows">

### Stap 7. De AREI-controle

*Waarom: de app zoekt fouten vóór de keurder ze vindt, en herstelt ze meestal zelf.*

<table><tr>
<td width="33%"><img src="img/nl/11_ai_errors.png" width="250" alt="AREI-controle"></td>
<td width="33%"><img src="img/nl/12_schema_errors.png" width="250" alt="Fouten op het schema"></td>
<td>

1. Open een voorbeeld met fouten: **⋮ → Voorbeeldschema's → Fouten om te controleren**.
2. Tik onderaan op **AI** en scroll naar **Keuring volgens AREI**.
3. U ziet hoeveel fouten en waarschuwingen er zijn. Daaronder staat elke fout in gewone woorden,
   bv. «Kring C: wasmachine — differentieel 30 mA vereist».
4. Kies wat u wilt doen:
   - tik op de **blauwe link** onder een fout om alleen die fout te herstellen;
   - tik op **Tonen** om de plaats op het schema te zien (in het rood);
   - tik op **Alles automatisch herstellen** om alles in één keer op te lossen.

Kijk daarna naar het schema. Niet wat u wilde? Tik op **↶**.

</td></tr></table>

### Stap 8. Schema uit een beschrijving

*Waarom: zo hebt u in een minuut een eerste schema, zonder te tekenen.*

<table><tr>
<td width="33%"><img src="img/nl/10_ai.png" width="250" alt="Beschrijving"></td>
<td>

1. Tik onderaan op **AI**. Bovenaan staat **Beschrijving van het schema**.
2. Typ welke kamers er zijn en wat erin komt, bv.:

   > Keuken: 6 stopcontacten, kookplaat, oven, vaatwasser; Badkamer: 2 lichtpunten, 1 stopcontact

3. Tik op **Toepassen (offline)**.

De app maakt zelf de kringen, automaten, differentiëlen en kabels, volgens het AREI.
U mag in het Nederlands, Frans, Engels of Russisch schrijven.

Later iets bijzetten of weghalen? Typ bv. «Garage: +2 stopcontacten» of «-1 lichtpunt» en tik opnieuw
op **Toepassen (offline)**.

Nog handig:

- **Schema nu** toont uw schema als tekst. Met **Als tekst bewerken** past u die tekst aan.
- **Voorbeeld** vult een voorbeeldtekst in.
- **Met Claude** begrijpt ook gewone zinnen, zoals «twee dubbele stopcontacten bij het keukenraam».
  Dat is een functie van [PRO](#pro-ai-met-een-abonnement). In de Nano-versie heet de knop
  **Met Gemini Nano**.

Lager op dit tabblad staan nog **Bordschema van foto**, **Kringberekening**, **Verdeling over de fasen**
en **Borden en materiaal**.

</td></tr></table>

### Stap 9. PDF afdrukken

*Waarom: de PDF is wat u afdrukt, naar de klant stuurt of aan de keurder geeft.*

1. Tik op **⋮** en dan op **PDF exporteren (EPLAN A3, alle bladen)**.
2. Op de telefoon kiest u waar de PDF heen gaat: mail, Drive of printer.
   Op Windows kiest u een map om de PDF te bewaren.

In de PDF zitten deze bladen:

| | |
|---|---|
| <img src="img/s1_titelblad.jpg" width="340" alt="Titelblad"> | **Titelblad** — vóór elk bord: adres, klant, installateur, spanning en aard van de stroom (bv. 1N~ 230 V), de lijst van de bladen en de **legende** van de symbolen. |
| <img src="img/s2_eendraadschema.jpg" width="340" alt="Eendraadschema"> | **Eendraadschema** — met de namen van de toestellen (-Q0, -FD1, -F1…), de kabels en de nummers van de punten. |
| <img src="img/s3_situatieschema.jpg" width="340" alt="Situatieschema"> | **Situatieschema** — het grondplan met de punten, de natte zones, een overzicht van de punten en een legende. |
| <img src="img/s8_kabelplan.jpg" width="340" alt="Kabelplan"> | **Kabelplan** — één blad voor stopcontacten en schakelaars en één voor de verlichting, met de weg van de kabels, met per kring de lengte en de langste toegelaten lengte. Alleen als u kabels legde. |
| <img src="img/s4_bordaanzicht.jpg" width="340" alt="Bordaanzicht"> | **Bordaanzicht** — het bord van voren, met vrije plaatsen. |
| <img src="img/s6_stuklijst.jpg" width="340" alt="Stuklijst"> | **Stuklijst** — alles wat u moet kopen: toestellen, punten, meters kabel en de kast. |
| <img src="img/s5_berekeningen.jpg" width="340" alt="Berekeningen"> | **Berekeningen** — per kring de stromen en het spanningsverlies, voor wie het wil nakijken. |

Onderaan elk blad staat een kader met uw gegevens uit stap 2, de versie en twee lege vakken: daar tekenen u en
de keurder, met de datum, als de installatie in orde is.

De symbolen zijn die van het AREI (tabel 2.23). Een lichtpunt is een kruis **×**, een schakelaar een open
cirkeltje met een streepje, een stopcontact een boogje met aarding en kinderbescherming.

Via het menu kunt u ook nog exporteren naar **DXF** (voor AutoCAD), **SVG** (het blad dat openstaat, als afbeelding),
**Materiaallijst (CSV)** (voor Excel) en **Project exporteren (JSON)** (een reservekopie).

---

## Een eigen project van nul

Nu u alles kent, maakt u uw eigen project. Volg deze volgorde:

1. Tik op **⋮ → Nieuw project**.
2. Vul uw gegevens in via **⋮ → Projecteigenschappen** (zoals in stap 2).
3. Ga naar **AI → Beschrijving van het schema**. Typ de kamers en toestellen en tik op
   **Toepassen (offline)**. Dat is de snelste weg naar een eerste schema.
4. Ga naar **Plan**. Voeg met **+ Kamer** elke kamer toe, met haar maten. Zet er deuren en ramen in.
   Hebt u een plan van de architect? Trek de kamers dan over met **Grondplan** (zie stap 5).
5. Tik op **Uit het schema**. De app zet de punten uit het schema op het plan. Schuif ze naar de juiste plaats.
6. Kijk in **Schema** of **Blokken** de automaten, kabels en kabellengtes na.
7. Ga naar **AI → Keuring volgens AREI** en herstel de fouten, tot er «Fouten: 0» staat.
8. Kijk in **Bord** of alles in de kast past.
9. Maak de PDF: **⋮ → PDF exporteren (EPLAN A3, alle bladen)**.

Hebt u nog een bord nodig, bv. voor de garage of een verdieping? Ga naar **Schema → Borden → Bord toevoegen…**.
Kies **Onderbord — vanuit een kring van een ander bord** als het bord gevoed wordt vanuit een ander bord.
Kies **Aparte aansluiting (eigen meter)** als het een eigen meter heeft.

---

## Laadpaal, zonnepanelen en batterij

*Waarom: deze toestellen hebben een eigen differentieel en eigen regels. De app zet de hele groep in één keer.*

<table><tr>
<td width="33%"><img src="img/nl/24_kits.png" width="250" alt="Kant-en-klare groepen"></td>
<td>

1. Tik onderaan op **Blokken** en dan op **+** naast **TELLER**.
2. Tik op **Kant-en-klare groepen met eigen differentieel**.
3. Kies wat u plaatst:
   - **Laadpaal**: een differentieel van 30 mA type B, een automaat en de laadpaal;
   - **Zonnepanelen**: een differentieel, een automaat, de omvormer en één string panelen;
   - **Zonnepanelen met batterij**: hetzelfde, met een hybride omvormer en een thuisbatterij.
4. Tik in **Schema** op de panelen. Zet met **−** en **+** het aantal juist. De app kiest er een omvormer bij en
   rekent de stroom van de kring opnieuw uit.
5. Tik op **Alle eigenschappen** om de rest in te vullen: het vermogen van een paneel, de spanning, en de
   capaciteit van de batterij.

</td></tr></table>

<!-- page -->

De groep komt **naast** het hoofddifferentieel, niet erachter. Een laadpaal kan bij een fout gelijkstroom
lekken. Die maakt een gewoon differentieel (type A) blind. Figuur 3.1 van het AREI tekent het ook zo.

Kijk naar het voorbeeld **Woning met zonnepanelen, batterij en laadpaal** (⋮ → Voorbeeldschema's):

<img src="img/s7_zonnepanelen.jpg" width="720" alt="Schema met laadpaal, omvormer, panelen en batterij">

**Te veel panelen?** De app waarschuwt als de omvormer of de automaat te klein is, en als de spanning te hoog wordt
voor de omvormer. Een *string* is een rij panelen na elkaar. Verdeel de panelen dan over twee strings.

Voor zonnepanelen vraagt het AREI ook: geaarde frames, gemerkte kabels en twee waarschuwingsborden. De app
herinnert u eraan op het tabblad **AI**. Vraag de fabrikant van de omvormer welk type differentieel nodig is.

---

## PRO: AI met een abonnement

Alles wat u hierboven zag, is en blijft **gratis**: schema, plan, bord, AREI-controle, PDF en DXF.
Met **PRO** komt er een AI bij, die het werk sneller maakt:

- **Met Claude** (stap 8): de AI maakt een schema uit gewone zinnen;
- **Bordschema van foto**: neem een foto van een bestaand bord, de AI maakt er een schema van;
- **Analyse**: de AI leest uw schema na en geeft tips.

| | |
|---|---|
| Prijs | **€ 9,99 excl. btw per maand** (u betaalt € 12,09 incl. 21 % btw) |
| Betalen | via Mollie: Bancontact, iDEAL of kaart. Daarna elke maand automatisch. |
| Opzeggen | wanneer u wilt, in de app. PRO werkt verder tot het einde van de betaalde maand. |

### AI-gebruik

In **⋮ → PRO** ziet u **AI deze maand: … tokens**. Dat is hoeveel tekst de AI deze maand voor u las en
schreef. Een token is ongeveer een lettergreep. Een schema uit een beschrijving kost meestal een paar
duizend tokens. Op de 1e van de maand begint de teller opnieuw.

Het abonnement is voor normaal gebruik. Gebruikt u de AI uitzonderlijk veel, dan kan ze tot de 1e van
de volgende maand pauzeren. De rest van de app werkt dan gewoon verder.

### Als iets niet lukt

| Wat u ziet | Wat u doet |
|---|---|
| «Betaling nog niet bevestigd» | Wacht een minuut. Tik dan op **Status vernieuwen**. |
| «De betaling is mislukt» | Tik opnieuw op **PRO nemen** en betaal nog eens. |
| De AI zegt dat het gebruik voor deze maand op is | Wacht tot de 1e van de maand. De rest van de app werkt. |
| «Meld u opnieuw aan» | Tik op **⋮ → PRO** en vraag een nieuwe code. |
| Geen internet | De AI werkt niet. Al de rest wel. |

<!-- page -->

### PRO starten, stap voor stap

<table><tr>
<td width="50%"><img src="img/nl/18_pro.png" width="250" alt="PRO: aanmelden"></td>
<td width="50%"><img src="img/nl/19_pro_active.png" width="250" alt="PRO actief"></td>
</tr></table>

1. Tik op **⋮ → PRO**. U ziet wat PRO doet en wat het kost.
2. Vul uw **e-mailadres** in en tik op **Code ontvangen**. U hebt geen wachtwoord nodig.
3. U krijgt een mail met een **code van 6 cijfers**. Typ die code in de app en tik op **Aanmelden**.
   Geen mail gekregen? Kijk bij uw ongewenste mail. Fout adres? Tik op **Ander e-mailadres**.
4. Tik op **PRO nemen**. De betaalpagina van Mollie opent.
5. Betaal. U ziet daarna «Bedankt». Ga terug naar de app.
6. Tik op **Status vernieuwen**. In het groen staat nu **PRO actief, volgende verlenging …**.

Klaar. Op het tabblad **AI** werken de knoppen met Claude nu meteen.

### Opzeggen en afmelden

- **Opzeggen:** tik op **Abonnement opzeggen** en dan op **Ja, opzeggen**. Mollie haalt niets meer af.
  PRO werkt nog tot de datum in het venster. Later kunt u altijd opnieuw **PRO nemen**.
- **Afmelden:** tik op **Afmelden**. Dit toestel is dan afgemeld, maar uw abonnement loopt door.
  Meld u aan met hetzelfde e-mailadres om PRO op een ander toestel te gebruiken, bv. op Windows.

---

## Naslag

### Menu ⋮

| Item | Wat het doet |
|---|---|
| Projecteigenschappen | Gegevens voor op de bladen: adres, klant, installateur, bordnummer, en de gegevens van de aansluiting. |
| Nieuw project | Begint een leeg project. Het vorige krijgt u terug met ↶. |
| Voorbeeldschema's | Vijf voorbeelden om te oefenen. De gegevens zijn verzonnen. |
| PDF / DXF / SVG exporteren | De tekenbladen, om af te drukken of door te sturen. |
| CSV | De stuklijst, om in Excel te openen. |
| JSON | Een reservekopie van het project, of om het naar een ander toestel over te zetten. |
| Keuringsprofiel | Hoe streng de controle is. U kunt het AREI strenger maken, nooit soepeler. |
| PRO | Aanmelden, abonnement nemen of opzeggen, en zien hoeveel AI u deze maand gebruikte. |
| Язык · Taal · Langue · Language | De taal van de app. |
| Handleiding (PDF) | Opent deze handleiding, in de taal van de app. |
| Controleren op updates | Kijkt of er een nieuwe versie is en geeft de downloadlink. De app doet dat ook zelf, één keer per dag. |

<!-- page -->

### Wat de app controleert

- **Differentieel** (de schakelaar die u beschermt tegen een elektrische schok): hoogstens 300 mA aan de
  aansluiting. 30 mA voor de badkamer, de wasmachine, de droogkast, de vaatwasser en alles buiten.
- **Stopcontacten:** hoogstens 8 per kring, op een kabel van minstens 2,5 mm² en een automaat van hoogstens 20 A.
- **Kabeldikte:** de kabel moet de stroom van de automaat aankunnen. De app houdt rekening met hoe de kabel
  ligt (in een buis, met andere kabels samen, in de warmte).
- **Zware toestellen** zoals oven en kookplaat: elk op een eigen kring. Een laadpaal krijgt een differentieel
  van type B, naast het hoofddifferentieel.
- **Spanningsverlies:** hoogstens 3 % voor verlichting en 5 % voor de rest. Lange, dunne kabels verliezen te veel.
- **Kabellengte:** staat in het schema minder kabel dan op het plan, dan waarschuwt de app en neemt ze de juiste lengte over.
- **Kortsluiting:** de automaat moet bij een kortsluiting snel genoeg uitschakelen, en sterk genoeg zijn
  voor de stroom van het net.
- **Natte zones** in de badkamer (V1/V2) en de spatzone rond de lavabo.
- **Het bord:** past alles erin, en is er nog vrije plaats.

<img src="img/d_berekeningen.jpg" width="720" alt="Berekeningen">

<!-- page -->

### Handig om te weten

- **Pictogrammen:** bij elk toestel staat het symbool zoals op de tekening. Zo herkent u het snel.
- **Dubbel stopcontact:** dat is één punt. Kies het in de groep **Stopcontacten**, of selecteer het punt op het
  plan en tik op **+ stopcontact**.
- **Hoe de kabel ligt:** kies bij de automaat **in buis in de wand**, **in de wand, zonder buis**, **in buis op de wand**, **opbouw op de muur** of
  **in de grond**. Naast de kabel verschijnen de tekens van het AREI. Kiest u niets, dan tekent de app «in buis in wand».
- **Domotica:** kies de groep **Domotica**, of vink bij een schakelaar of stopcontact aan hoe u het bedient:
  met een drukknop, draadloos, met een programma of met een detector.
- **Spatwaterdicht stopcontact** (buiten, garage): open het stopcontact en kies bij **Uitvoering** «spatwaterdicht».
  Op de tekening staat er dan een **h** bij.
- **Brandklasse van de kabel:** de app schrijft «XVB Cca 3G2,5», zoals het AREI. Een andere klasse kiest u bij de
  automaat, onder **Brandklasse van de kabel (CPR)**.
- **Meer symbolen:** dimmer, drukknop, bewegingsmelder, thermostaat, minuterie, schakelklok, wandlichtpunt,
  ledarmatuur, projector, noodverlichting, bel en accumulatieverwarming. U vindt ze in het menu **+**.
- **Vrij plaatsen:** een punt hoeft niet tegen de muur, bv. een lichtpunt midden in de kamer.
- **Buiten:** u kunt ook punten in de tuin of op het terras zetten. Die kringen moeten op 30 mA.
- **Andere kring kiezen:** selecteer het punt op het plan en kies in het menu een andere kring.
- **Ander type kiezen:** tik op een schakelaar, lamp of toestel en kies het bij **Soort toestel**. Het blijft op zijn plaats.
- **Wissel- en kruisschakelaar** (een lamp op twee of drie plaatsen bedienen) staan in de lijst van toestellen. Zet
  de tweede wisselschakelaar op dezelfde kring. De app koppelt hem aan de eerste en aan de lampen.
- **Andere toestellen in het bord** (bv. een contactor of overspanningsbeveiliging): vul zelf de breedte in.

---

## Woordenlijst

| Woord | Wat het betekent |
|---|---|
| **Eendraadschema** | Het schema van het verdeelbord. Elke kring is één lijn. De keuring vraagt het. |
| **Situatieschema** | Het grondplan met de plaats van elk stopcontact, lichtpunt en elke schakelaar. |
| **AREI** | Het Belgische reglement voor elektrische installaties. In het Frans: RGIE. |
| **Keuring** | De controle van de installatie door een erkend organisme. |
| **Kring** | Alles wat achter één automaat hangt, bv. de stopcontacten van de keuken. Elke kring heeft een letter: A, B, C… |
| **Automaat** | De schakelaar die één kring beveiligt. Op de tekening: -F1, -F2… |
| **Differentieel** | De schakelaar die u beschermt tegen een schok: 300 mA voor de hele woning, 30 mA voor natte ruimtes. Op de tekening: -FD1… |
| **Hoofdschakelaar** | De schakelaar die het hele bord uitzet. Op de tekening: -Q0. |
| **TELLER** | De meter: waar de stroom van het net binnenkomt. |
| **Verdeelbord** | De kast met de automaten. Een *onderverdeelbord* wordt gevoed vanuit een ander bord. |
| **Bordaanzicht** | Het bord getekend van voren. |
| **Stuklijst** | De lijst van al het materiaal. |
| **Punt** | Eén stopcontact, lichtpunt of schakelaar. Elk punt heeft een nummer: A.1, A.2… |
| **ΔU** | Spanningsverlies in de kabel, in %. |
| **Ib, In, Iz** | De stroom die het toestel vraagt, de stroom van de automaat, en de stroom die de kabel aankan. |
| **Ik, Zs** | De stroom bij een kortsluiting, en de weerstand van de kring. Samen bepalen ze of de automaat op tijd uitschakelt. |
| **TT, Ra** | Hoe de woning geaard is (in België meestal TT), en de weerstand van de aardelektrode. |

---

## Veelgestelde vragen

**Er liep iets mis. Hoe zet ik het terug?**
Tik bovenaan op **↶**. Elke tik maakt één stap ongedaan.

**Waar staat mijn project?**
Op uw toestel. De app bewaart het zelf. Wilt u een kopie? Tik op **⋮ → Project exporteren (JSON)**.
Op een ander toestel opent u het met **Project importeren (JSON)**.

**Waarom is het stopcontact in de badkamer rood?**
Het staat in een natte zone (V1/V2), of de kring heeft geen differentieel van 30 mA. Verschuif het punt
op het plan, of tik op **AI** op de blauwe link om het te herstellen.

**Zijn het schema en het plan twee aparte tekeningen?**
Nee. Een punt op het plan is hetzelfde punt als in het schema. Verandert u het ene, dan verandert het andere mee.

**Waarom zie ik minder bladen dan in de PDF?**
Elk tabblad toont zijn eigen bladen: het schema onder **Schema**, het situatieschema onder **Plan**, het bord onder **Bord**.
De PDF en de DXF bevatten alles samen, met de titelbladen, de stuklijst en de berekeningen erbij.

**Op Windows start de app niet.**
Waarschijnlijk ontbreekt Java. Klik in het Startmenu op **Java downloaden**, of open
[Adoptium](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21).

**Heb ik internet nodig?**
Alleen voor de AI (PRO). Al de rest werkt zonder internet.

**Wat kost PRO?**
€ 9,99 excl. btw per maand. Zie [PRO](#pro-ai-met-een-abonnement). Al de rest is gratis.

**Krijg ik een factuur?**
Ja. Mollie stuurt na elke betaling een bevestiging naar uw e-mailadres.

**Mag ik deze PDF aan de keurder geven?**
Ja, het is een goede basis. Maar u blijft verantwoordelijk: kijk het schema na voor u het afgeeft.

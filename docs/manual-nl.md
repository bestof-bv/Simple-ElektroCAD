# Simple ElektroCAD — gebruikershandleiding

*Versie 0.9.9 en hoger · Android en Windows 10/11 · [Русская версия](manual-ru.md)*

Simple ElektroCAD maakt het Belgische **eendraadschema** en het **situatieschema** van een woninginstallatie
volgens het AREI/RGIE, controleert ze, berekent de kringen en levert een set A3-bladen in PDF en DXF.

> De controle is een vereenvoudigd model van het AREI voor woningen. Het programma helpt de ontwerper,
> maar vervangt het reglement en de keuring niet.

> **Over de schermteksten.** De menu's en knoppen van de app zijn (nog) in het Russisch. In deze handleiding
> staat bij elke knop eerst de tekst zoals u ze op het scherm ziet, met de Nederlandse betekenis erachter,
> bv. **Меню** (Menu). De tekeningen zelf (PDF/DXF) zijn in het Nederlands.

## Inhoud

1. [Installatie](#1-installatie)
2. [Eerste start en scherm](#2-eerste-start-en-scherm)
3. [Projecteigenschappen en titelhoek](#3-projecteigenschappen-en-titelhoek)
4. [Tabblad Schema](#4-tabblad-schema)
5. [Tabblad Blokken](#5-tabblad-blokken)
6. [Meerdere borden](#6-meerdere-borden)
7. [Tabblad Plan](#7-tabblad-plan)
8. [Tabblad Bord](#8-tabblad-bord)
9. [Tabblad AI: beschrijving, foto, controle, berekening](#9-tabblad-ai)
10. [AREI-controle en controleprofiel](#10-arei-controle-en-controleprofiel)
11. [Export en de set bladen](#11-export-en-de-set-bladen)
12. [Tips en veelgestelde vragen](#12-tips-en-veelgestelde-vragen)

---

## 1. Installatie

### Android (8.0 en hoger)

De bestanden staan bij **Releases** van de repository op GitHub:

| Bestand | Waarvoor |
|---|---|
| `SimpleElektroCAD-<versie>.apk` | Hoofdapp. AI via Claude (Anthropic API-sleutel nodig). |
| `SimpleElektroCAD-Nano-<versie>.apk` | Variant met Gemini Nano op de telefoon zelf: geen sleutel, geen internet; enkel op telefoons met Gemini Nano (Pixel 9/10, Galaxy S25/S26 e.a.). |

Download de APK op de telefoon en open hem. Vraagt Android erom, sta installatie uit deze bron toe.
Beide varianten kunnen naast elkaar staan. Zonder AI werkt al de rest (schema, plan, bord, controle,
berekening, export) hetzelfde.

### Windows 10/11 (64-bit)

1. **Java 17 of nieuwer** (gratis). Nog niet geïnstalleerd? Open
   [Adoptium Temurin JRE 21](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21),
   kies **JRE** en het **.msi**-bestand, en installeer.
2. Het installatieprogramma — één van beide:
   - `SimpleElektroCAD-Setup-<versie>.exe` — gewone installatiewizard; controleert zelf of Java er is en
     biedt anders de downloadpagina aan;
   - `SimpleElektroCAD-<versie>.msi` — voor installatie via MSI (ook in bedrijven).
3. Het installatieprogramma is niet ondertekend. Toont Windows SmartScreen: **Meer info → Toch uitvoeren**.

Na de installatie staan in het Startmenu **Simple ElektroCAD** en de link **Java downloaden**, en op het
bureaublad een snelkoppeling. Vindt het programma geen Java, dan meldt het dat bij het starten en opent het
de downloadpagina.

Project en instellingen staan onder `%APPDATA%\SimpleElektroCAD`. Zoomen met het muiswiel, verschuiven door
te slepen. Camera en Gemini Nano zijn er niet op de computer; een foto van het bord opent u als bestand (JPG/PNG).

---

## 2. Eerste start en scherm

Onderaan vijf tabbladen: **Схема** (Schema) · **План** (Plan) · **Щит** (Bord) · **Блоки** (Blokken) ·
**ИИ** (AI). Bovenaan het **Меню** (Menu):

| Menu-item | Wat het doet |
|---|---|
| Новый проект (Nieuw project) | Leeg project (het huidige komt terug met «Отменить» / Ongedaan maken). |
| Примеры схем (Voorbeelden) | Appartementsgebouw (algemeen bord + 5 onderverdeelborden), woning uit een beschrijving, schema met fouten. Fictieve gegevens. |
| Свойства проекта (Projecteigenschappen) | Naam, adressen, installateur, titelhoek, net en aarding — zie [hoofdstuk 3](#3-projecteigenschappen-en-titelhoek). |
| Профиль проверки (Controleprofiel) | Grenzen van de controle, presets AREI / Streng, profiel importeren en exporteren. |
| Экспорт PDF / DXF / SVG | Tekenbladen — zie [hoofdstuk 11](#11-export-en-de-set-bladen). |
| Перечень материалов (CSV) (Stuklijst) | Stuklijst voor Excel. |
| Экспорт / Импорт проекта (JSON) | Project opslaan als bestand of openen op een ander toestel. |
| Настройки ИИ (AI-instellingen) | Anthropic API-sleutel (enkel in de Claude-versie). |
| Отменить (Ongedaan maken) | Laatste wijziging terugdraaien. |

Het project wordt automatisch bewaard.

**Snel beginnen:** Menu → Voorbeelden → kies een voorbeeld → bekijk de tabbladen → Menu →
Projecteigenschappen → vul uw gegevens in → Menu → Export PDF.

---

## 3. Projecteigenschappen en titelhoek

**Menu → Свойства проекта (Projecteigenschappen).** Deze gegevens komen in de titelhoek van elk blad en op
de titelbladen.

| Veld | Waar zichtbaar |
|---|---|
| Название (Naam) | Naam van het hoofdbord en het project («ALGEMEEN BORD», «Mijn woning»). |
| Адрес установки (Installatieadres) | Titelhoek «Installatie-adres», titelblad. |
| Заказчик (Klant), Адрес заказчика (adres klant) | Titelhoek «Bedrijf / Klant», titelblad. |
| Номер щита (Bordnummer) | Titelhoek «Bordnummer», titelblad. |
| **Установщик (Installateur):** firma / naam, adres, **BTW-nummer**, telefoon, e-mail | Titelhoek «Ontwerper / Installateur» (firma groot, daaronder adres, «BTW …», «telefoon · e-mail») en het vak «Installateur» op het titelblad. |
| Чертил (Getekend) | Titelhoek «Datum / Blad», titelblad. |
| Дата (Datum) | «Gemaakt» in de titelhoek (leeg = vandaag). |
| Zнет, Ом (netimpedantie) | Impedantie van het net tot de aansluiting, voor Zs en Ik. |
| Система заземления (Aardingsstelsel) | TT (gebruikelijk in België), TN-S, TN-C-S, IT. |
| Ra, Ом (spreidingsweerstand) | Bij TT: ≤ 30 Ω in orde, tot 100 Ω enkel met 30 mA op alle kringen. |
| Ik max, кА | Geeft de netbeheerder (Fluvius, Sibelga, ORES, RESA). Leeg = 3 kA aangenomen. Nodig voor het onderbrekingsvermogen (Icn) van de automaten. |

---

## 4. Tabblad Schema

Eendraadschema in EPLAN-stijl op A3-bladen: de aansluiting (TELLER) onderaan, de algemene schakelaar en de
differentieelschakelaars gaan naar de rail, elke volgende differentieelgroep hoger, de kringen gaan omhoog,
de verbruikers bovenaan. Benamingen -Q0, -FD1, -FI1, -F1…, kringletters A, B, C…, punten A.1, A.2…, kabel
langs de kring («XVB 3G2,5 · 25 m»), streepjes per aantal aders. Een onderverdeelbord verschijnt als pijl
«=APP_ZOLDER /4» en krijgt een eigen blad.

- **Zoomen en verschuiven:** met twee vingers / muiswiel; **Вписать** (Passend) — heel het blad op het scherm.
- **Назад / Вперёд** (Vorige / Volgende) — bladen. **Щиты** (Borden) — naar een bord springen;
  **Добавить щит…** (Bord toevoegen) — zie [hoofdstuk 6](#6-meerdere-borden).
- **EPLAN / Обзор** (Overzicht) — volledig blad of compacte weergave.
- **Tik op een toestel** voor het bewerkingspaneel: ± nominale stroom, ± sectie, polen 2P/3P/4P, curve B/C/D,
  30/100/300 mA, aantal, kabellengte, **Удалить** (Verwijderen). Schema, controle en berekening worden meteen
  herberekend; onderaan staat de ΔU van de kring.
- Toestellen met een fout zijn rood; **Исправить** (Herstellen) past de automatische correctie toe.

Titelbladen staan niet op het scherm (enkel in PDF/DXF); de bladnummers op het scherm liggen daardoor iets
lager dan in de PDF.

---

## 5. Tabblad Blokken

Het schema als boom: aansluiting → algemene schakelaar → differentieel → automaten (kringen) →
stopcontacten, lichtpunten, schakelaars, toestellen. Enkel toegelaten blokken kunnen worden toegevoegd
(bv. een stopcontact enkel in een automaat).

- **Добавить** (Toevoegen) — nieuw blok in het geselecteerde: aansluiting, algemene schakelaar,
  differentieel (30/100/300 mA, type AC/A/B), automaat 1P / 1P+N / 2P / 3P / 4P, schakelaar (enkelpolig,
  wissel-, kruisschakelaar), teleruptor, stopcontact, lichtpunt, toestellen (kookplaat, oven, microgolf,
  was-, droog-, vaatwasmachine, koelkast, diepvries, boiler, verwarming, warmtepomp, laadpaal,
  ventilatie, koffiemachine, sauna, pomp, zonnepanelen), transformator, relais, **bordcomponent**
  (contactor, tijdrelais, overspanningsbeveiliging… — breedte in modules zelf in te vullen).
- **Выше / Ниже** (Hoger / Lager), **Дублировать** (Dupliceren), **Переименовать** (Hernoemen),
  **Удалить** (Verwijderen) — in het blokmenu **Ещё** (Meer).
- **Slepen:** neem een blok bij het handvat **⠿** en zet het boven/onder een ander, in een automaat of
  differentieel, of in een ander bord. Kan het daar niet, dan verschijnt een melding.
- **Перенести в…** (Verplaatsen naar…) — lijst van alle geschikte plaatsen als slepen lastig is.
- **×N** — aantal gelijke toestellen in één punt (bv. 6 stopcontacten).

In het blokmenu stelt u in: nominale stroom, polen, curve, Icn, type en gevoeligheid van het differentieel,
kabeltype en sectie, aantal aders, lengte, legwijze (wijze, aantal kringen in een bundel, temperatuur —
correcties op Iz volgens IEC 60364-5-52), vermogen van het toestel, ruimte («Badkamer» vraagt 30 mA),
EPLAN-benaming (leeg = automatisch).

---

## 6. Meerdere borden

**Schema → Добавить щит…** (Bord toevoegen):

- **Подщит** (Onderverdeelbord) **— vanuit een kring van een ander bord.** In het gekozen bord komt een
  voedingskring (automaat + kabel), daarna het onderverdeelbord met een differentieel 300 mA. Het krijgt een
  eigen schemablad en een eigen bordaanzicht.
- **Отдельный ввод** (Eigen aansluiting, eigen meter). Nieuwe aansluiting (TELLER) met een algemeen
  differentieel 300 mA, eigen nummering en eigen bladen — bv. een apart appartement of een garage met eigen meter.

Een foto van een bord op het tabblad AI kan ook als extra bord aan het project worden toegevoegd.

---

## 7. Tabblad Plan

Situatieschema per verdieping. Elk toestel op het plan is een punt van het schema.

**Verdiepingen:** in het verdiepingsmenu — **Новый этаж** (Nieuwe verdieping), **Переименовать этаж…**
(Hernoemen), **Удалить этаж** (Verwijderen).

**Modi (knoppen bovenaan):**

| Modus | Wat hij doet |
|---|---|
| **Выбор** (Selecteren) | Tik om te selecteren; het geselecteerde kunt u verslepen. |
| **Комната** (Ruimte) | Nieuwe ruimte: naam (Keuken, Badkamer…), breedte en diepte. De naam komt in het veld «ruimte» van haar toestellen. In het ruimtemenu: deuren en ramen (muur, afstand, breedte; de deur draait naar binnen, scharnieren aan het begin of het einde). |
| **Поставить** (Plaatsen) | Elke tik = een **nieuw punt** van het gekozen toestel. Stopcontacten en schakelaars kleven aan de dichtstbijzijnde muur, lichtpunten niet. Zet **Свободное расположение** (Vrije plaatsing, niet aan de muur) aan om overal te plaatsen. |
| **Мебель** (Meubels) | Vrije objecten in stippellijn (kast, tafel, bad, douche, lavabo…); horen niet bij het schema. |

**Verslepen:** toestellen, deuren, ramen en meubels sleept u met de vinger of de muis. Een ruimte: eerst
tikken, dan slepen — in het midden verplaatst, aan een rand of hoek verandert de maat. Deur en raam: in het
midden (langs de muur schuiven) of aan de uiteinden (breedte). **Повернуть** (Draaien) voor meubels en symbolen.

**Waar komt het punt terecht?** Kies een **kring (automaat)** of een **groep (differentieel)**:
- op een kring — het punt komt in die kring;
- op een groep — een **macro** maakt zelf een nieuwe automaat (stopcontacten 20 A / 2,5 mm², licht 16 A /
  1,5 mm², zwaar toestel — een eigen kring), en de volgende punten komen daarin.

**Со схемы (N)** (Uit het schema) — toestellen uit het schema die nog niet op het plan staan, plaatsen.
**Dubbel / driedubbel stopcontact** — één punt (AREI «meervoudig»): knoppen **+ розетка / − розетка**
(+ / − stopcontact) bij het geselecteerde punt.
**Naar een andere kring** — selecteer het punt en kies in het menu een andere kring.
**Щит этой линии** (Bord van deze kring, verdeelbord) — het bord zelf aan de muur plaatsen.

**Natte ruimte (AREI 7.01).** Bad, douche en lavabo (meubels met natte zone) tonen op het plan de volumes
V1 / V2 (0,60 m) en de spatzone van de lavabo. De controle verbiedt stopcontacten, schakelaars en borden in
volume 1–2, en vraagt 30 mA voor volume 3 en voor een ruimte met bad of douche.

**Buiten.** Een toestel bij de gevel (tot 1 m) komt aan de buitenkant van de muur, verder weg staat het vrij
(tuin, terras, oprit). Zulke punten krijgen de ruimte «Buiten», en hun kringen moeten op 30 mA.

De schaal van het blad wordt zelf gekozen (1:25 … 1:500). Het planblad met de tabel «Overzicht punten»,
legende en opmerkingen zit in de PDF en DXF.

---

## 8. Tabblad Bord

Bordaanzicht: DIN-rails, toestellen op ware breedte (1 module = 17,5 mm), opschriften (-F3, C16, 2P,
40A 30mA), strook met kringnamen, reservemodules, legende en bezetting.

- De indeling wordt **automatisch** gemaakt uit het schema: elk differentieel met zijn kringen op één rail.
  Nieuwe kringen uit het schema komen er vanzelf bij.
- **Шкаф** (Kast): Hager Volta (12 mod./rij), Gamma (13), Vega (18), Vega D (24) — de kleinste die past,
  wordt zelf gekozen; kies er een in het menu of **Свой размер…** (Eigen maat: 4–36 modules per rij,
  1–12 rijen). Rijen die niet passen, zijn rood («past niet»).
- **Шина** (Kamrail) — boven naast elkaar staande automaten van één differentieelgroep (lengte in de stuklijst).
- **Tik op een toestel:** **Влево / Вправо** (Links / Rechts), **На ряд выше / ниже** (Rij hoger / lager),
  **Резерв перед** (Reserve ervoor), breedte van een component (**− / + мод.**). Tik op een lege plaats —
  **Добавить резерв** (Reserve toevoegen); op een reserve — **Убрать резерв** (Reserve weg).
- **Авто** (Auto) zet de automatische indeling terug.

Breedte: automaat 1P = 1 module, compacte 1P+N = 1, 2P = 2, 3P = 3, 4P = 4; differentieel 2P = 2, 4P = 4.
Een component zonder breedte krijgt een rood «?» — vul ze in met de knoppen of in het blokmenu.

---

## 9. Tabblad AI

### Beschrijving van de woning → schema

Beschrijf ruimtes en toestellen in het Nederlands, Engels of Russisch:

> Keuken: 6 stopcontacten, kookplaat, oven, vaatwasser; Badkamer: 2 lichtpunten, 1 stopcontact; Garage: laadpaal

- **Применить (офлайн)** (Toepassen, offline) — ontleden zonder internet. Een getal = het aantal in die
  ruimte; «+2 …» voegt toe, «-1 …» haalt weg. Ruimtes die niet in de tekst staan, blijven ongewijzigd;
  een leeg schema wordt volledig opgebouwd.
- **С Claude** / **С Gemini Nano** (Met Claude / Gemini Nano) — de AI ontleedt vrije tekst, dezelfde
  generator maakt het schema, daarna volgt de AREI-controle.
- **История описания** (Geschiedenis) bewaart alle invoer met ✓ herkend / ✗ niet herkend / ! niet in het
  schema. Wijzigingen op het schema komen er zelf bij («Garage: +2 stopcontacten»).
- **Схема сейчас** (Schema nu) toont het schema als tekst; **Править как текст** (Als tekst bewerken) —
  aanpassen en opnieuw toepassen.

### Bordschema uit een foto

Fotografeer een open bord (opschriften van automaten en differentiëlen) of een papieren schema. De AI
herkent toestellen, waarden, kabels en onderverdeelborden, bouwt de blokkenboom en start controle en
berekening. Een hint («bord garage, aansluiting 3x400V») helpt. Vinkje **Добавить как ещё один щит**
(Toevoegen als extra bord) — anders wordt het hoofdbord vervangen. Persoonsgegevens uit de titelhoek worden
niet overgenomen.

### Controle, berekening, materiaal

- **Проверка по AREI** (AREI-controle) — fouten en waarschuwingen met uitleg; **Исправить** (Herstellen).
- **Анализ схемы** (Schema-analyse, Claude / Gemini Nano) — uitleg en advies; u kunt een vraag stellen.
- **Расчёт линий** (Kringberekening) — Ib, In, Iz / Iz', ΔU, Zs, Ik,min / Ik,max, Icn per kring.
- **Распределение по фазам** (Fasenverdeling) — voorstel L1 / L2 / L3 bij een driefasige aansluiting.
- **Щиты и материалы** (Borden en materiaal) — DIN-modules, reserve, stuklijst; export als CSV.

### AI-sleutel

- **Claude:** Menu → Настройки ИИ (AI-instellingen) → Anthropic API-sleutel. De sleutel blijft op dit toestel.
  Zonder sleutel zijn de AI-functies niet beschikbaar; al de rest werkt.
- **Gemini Nano** (Nano-variant): geen sleutel; het model wordt één keer gedownload met **Скачать модель**
  (Model downloaden). Vragen lopen enkel zolang de app op het scherm staat.

---

## 10. AREI-controle en controleprofiel

De controle loopt voortdurend en zonder internet. De belangrijkste regels:

- differentieel ≤ 300 mA aan de aansluiting; 30 mA voor badkamer, was-, droog- en vaatwasmachine, natte
  zones en buitenpunten; bij Ra 30–100 Ω 30 mA op alle kringen; Ra·IΔn ≤ 50 V;
- ≤ 8 stopcontacten per kring, stopcontactkringen ≥ 2,5 mm² en ≤ 20 A; sectie ↔ nominale stroom van de automaat;
- eigen kringen voor zware toestellen; laadpaal op differentieel type A/B; selectiviteit; lege kringen;
- ΔU ≤ 3 % verlichting / 5 % andere (cumulatief over onderverdeelborden); Ik,min ≥ 5/10/20·In voor curve
  B/C/D; Icn ≥ Ik,max; In ≤ Iz' met de legwijze;
- belasting van de aansluiting; modules en reserve in het bord; natte zones (V1/V2/spatzone).

Elke opmerking heeft uitleg, veel ook een automatische correctie.

**Controleprofiel** (Menu): grenzen voor ΔU, stopcontacten per kring, minimale sectie en maximale automaat
van stopcontactkringen, reserve op het vermogen van de aansluiting, reservemodules in het bord. Presets
**AREI** en **Streng**, import en export als JSON. Een profiel kan het AREI enkel strenger maken, nooit soepeler.

---

## 11. Export en de set bladen

| Formaat | Inhoud |
|---|---|
| **PDF** (EPLAN A3) | Alle bladen — zie hieronder. |
| **DXF** (AutoCAD R12, mm) | Dezelfde bladen naast elkaar in één bestand. |
| **SVG** | Het huidige blad. |
| **CSV** | Stuklijst (puntkomma, UTF-8), opent in Excel. |
| **JSON** | Het hele project — als back-up en om over te zetten; openen via «Импорт проекта (JSON)». |

**Volgorde van de bladen in PDF / DXF:**

1. **Titelblad** vóór het schema van **elk bord** — het hoofdbord, elk onderverdeelbord en elk bord met eigen
   aansluiting. Daarop: «EENDRAADSCHEMA» en de naam van het bord; installatieadres en klant; de installateur
   met adres, BTW, telefoon en e-mail; voor het hoofdbord de aansluiting (TELLER, polen, stroom),
   aardingsstelsel, Ra, Ik max, Zs net en bordnummer; voor een onderverdeelbord waar het gevoed wordt
   (benaming van de kring, polen, In, kabel, schemablad); de lijst van zijn bladen («Inhoud»).
2. **Eendraadschema** — de schemabladen van dat bord (met vervolgbladen en kruisverwijzingen).
3. Na alle borden: het **Bordaanzicht** van elk bord, het **Situatieschema** van elke verdieping,
   de **Stuklijst** en de **Berekeningen**.

Elk blad heeft een kader met raster 1–10 / A–F en een titelhoek: installateur (met adres, BTW en contact),
klant, installatieadres, bordnummer en soort blad, datums, «Getekend», «Blad n / N».

---

## 12. Tips en veelgestelde vragen

**Plan en schema verschillen?** Plan en schema zijn één model: een punt op het plan is een toestel van het
schema. «Со схемы» (Uit het schema) zet ontbrekende toestellen op het plan.

**Waarom is het stopcontact in de badkamer rood?** Het staat in volume V1/V2 of de kring heeft geen 30 mA.
Verschuif het punt of tik op «Исправить» (Herstellen).

**Hoe maak ik een dubbel stopcontact?** Selecteer het punt op het plan → «+ розетка». Eén punt met twee stopcontacten.

**Opnieuw beginnen zonder werk te verliezen?** Menu → Экспорт проекта (JSON), daarna Новый проект.

**Windows: het programma start niet.** Installeer Java 17+ (link «Java downloaden» in het Startmenu of
[Adoptium](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21)).

**Is internet nodig?** Nee — behalve voor de functies met Claude. De Nano-variant werkt volledig op de telefoon.

# Controle: symbolen en schema's volgens het AREI (2026)

Bron: *AREI Bijlage 1, Boek 1 — Installaties op laagspanning en op zeer lage spanning (2026)*,
hoofdstuk 2.13 (tabel 2.23, blz. 55–62), afdeling 3.1.2 (blz. 63–66) met figuur 3.1 (voorbeeld
eendraadschema) en figuur 3.2 (voorbeeld situatieplan).
Vergeleken met Simple ElektroCAD 1.0.4: de bladen van het voorbeeld «Woning met grondplan» en alle 31 bloktypes van de app.

## 1. Hoeveel symbolen telt het AREI?

Tabel 2.23 telt **107 regels** in 9 groepen. Een paar regels zijn voorbeelden van hoe u een symbool gebruikt
(bv. «XVB Cca 5G4 in een buis in een wand», «gG 16A», «C20»). Daarnaast geeft groep J (domotica) vijf tekens
voor het soort sturing. Het AREI noemt de tabel zelf «niet-limitatief»: andere symbolen mogen, met een legende.

| Groep | Regels | In de app | Anders getekend | Ontbreekt |
|---|---:|---:|---:|---:|
| A. Algemeenheden (soort stroom) | 4 | 1 | 1 | 2 |
| B. Elektrische toestellen (bord, dozen) | 6 | 0 | 1 | 4 (+1 voorbeeld) |
| C. Elektrische leidingen | 15 | 3 | 3 | 9 |
| D. Beschermingstoestellen | 7 | 3 | 0 | 3 (+1 voorbeeld) |
| E. Schakelaars | 22 | 0 | 4 | 18 |
| F. Contactdozen | 11 | 1 | 2 | 8 |
| G. Verbruikstoestellen | 36 | 5 | 11 | 20 |
| H. Bronnen | 5 | 2 | 0 | 3 |
| J. Domotica (sturingseenheid) | 1 | 0 | 0 | 1 |
| **Totaal** | **107** | **15** | **22** | **68 (+2)** |

«In de app»: hetzelfde symbool als in tabel 2.23. «Anders getekend»: de app heeft het toestel, maar met een
ander symbool (meestal het IEC-pictogram). «Ontbreekt»: de app kent het toestel niet. «+1»: een voorbeeldregel,
geen apart symbool.

> **Wat zegt het AREI over andere symbolen?** Afdeling 3.1.2.1: staat een symbool in tabel 2.23, dan
> gebruikt u dat. Staat het er niet in, dan mag elk ander duidelijk symbool, op voorwaarde dat het in de
> legende van het schema of plan staat. De app heeft een legende op het situatieschema, maar niet op het
> eendraadschema.

## 2. Symbolen die anders getekend zijn

Dit zijn de belangrijkste, omdat ze op elk blad terugkomen.

| Toestel | AREI tabel 2.23 | Simple ElektroCAD | Belang |
|---|---|---|---|
| **Lichtpunt** | een kruis **×** aan het eind van de leiding | ⊗ (cirkel met kruis) | **Hoog.** Bij het AREI is ⊗ een *projector* of een *schakelaar met verklikkerlamp*. Een keurder kan het verkeerd lezen. |
| **Schakelaar** (enkelpolig, wissel, kruis) | **open** cirkeltje met schuine lijn | **gevulde** stip met schuine lijn (IEC) | Middel. Het AREI gebruikt de open cirkel; in figuur 3.1 en 3.2 ook. |
| **Contactdoos** | boogje (∩) aan een steel; aarde = streepje op de steel; kinderbescherming = twee korte streepjes | halve cirkel (∪) met een lijn erover en een aardebalk | Middel. Lijkt erop, maar is omgekeerd. De **kinderbescherming** ontbreekt (zie 4). |
| **Verdeelbord** | lege rechthoek | gearceerde rechthoek | Laag. |
| **Impulsschakelaar** (teleruptor) | rechthoek met een pulsteken ⌐⌙ | rechthoek met een diagonaal | Laag. |
| Oven | vierkant met één stip onderaan | vierkant met deur en twee knoppen | Laag (pictogram). |
| Droogkast | vierkant met ∞ boven een stip | vierkant met cirkel en golfjes | Laag. |
| Afwasmachine | vierkant met kruis en cirkel | vierkant met drie bolletjes | Laag. |
| Microgolven | vierkant met golflijnen ≈ | vierkant met deur en knoppen | Laag. |
| Boiler | cirkel met verticale arcering | vierkant met vlam | Laag. |
| Laadpaal | zuil met «V E» | vierkant met bliksem | Laag. |
| Ventilator | ∞ in een vierkant | vierkant met schoepen | Laag. |
| Motor / pomp | **M** in een cirkel | driehoek in een cirkel | Laag. |
| Kookplaat / fornuis | vierkant met 2 of 4 stippen | vierkant met 4 kringen | Zeer laag. |
| Automaat | schakelaar met «C20» | schakelaar met «2P C, In = 20A» | Geen: meer info is toegelaten. |

Wasmachine (⊙), koelkast (sneeuwvlok), diepvriezer, verwarmingstoestel (verticale lijnen), kWh-teller,
transformator (twee cirkels), fotovoltaïsch paneel, meervoudige contactdoos en het aantal geleiders
(schuine streepjes) komen wel overeen.

## 3. Symbolen die ontbreken

Voor een woning zijn deze het nuttigst:

- **Schakelaars:** drukknop, dimmer, bewegingssensor, thermostaat, tijdschakelaar (minuterie), schakelklok,
  dubbele schakelaar (omschakelaar), tweepolige schakelaar, schakelaar met verklikker- of signalisatielamp.
- **Contactdozen:** met kinderbescherming, waterdicht («h»), datacontactdoos, met schakelaar.
- **Verlichting:** wandlichtpunt, fluorescentie/ledbalk, projector, veiligheidsverlichting (autonoom).
- **Overige:** bel/zoemer, elektrisch deurslot, verwarming met accumulatie, boiler met accumulatie,
  omvormer (PV), smeltzekering, aardelektrode, verbindingsdoos.
- **Leidingen:** in een buis, in of op een wand, ondergronds, luchtleiding.

## 4. Controle van het voorbeeldschema

Getoetst aan afdeling 3.1.2 en de figuren 3.1 en 3.2.

| Eis van het AREI | Simple ElektroCAD | Oordeel |
|---|---|---|
| Elke stroombaan krijgt een hoofdletter | A, B, C… | ✔ |
| Punten genummerd vanaf de beveiliging | 1, 2, 3… per kring | ✔ |
| Situatieplan: punt = letter + nummer (bv. B.3) | ✔ | ✔ |
| Situatieplan: schakelaar = letter + nummer van het punt dat hij bedient | C.4–5, C.2–3 | ✔ |
| Adres van de installatie op elk blad | titelhoek | ✔ |
| Naam en btw-nummer van de verantwoordelijke | titelhoek (als ingevuld) | ✔ |
| **Hoedanigheid** van de verantwoordelijke (bv. installateur, eigenaar) | ontbreekt | ✘ toevoegen |
| **Nummer, versie en datum van de versie** op elk blad | bordnummer en datums, maar geen versie | ✘ versie toevoegen |
| **Spanning en aard van de stroom** op het eendraadschema | «3N~400V» bij driefasig; bij eenfasig alleen «230V» | ✘ eenfasig: «1N~ 230 V» |
| **Handtekening en datum** van de verantwoordelijke | geen vak | ✘ vak toevoegen |
| **Handtekening en datum** van het erkend organisme (bij conformiteit) | geen vak | ✘ vak toevoegen |
| Kabelaanduiding zoals in tabel 2.23 (bv. «XVB Cca 3G2,5») | «XVB 3G2,5», zonder brandklasse Cca | ✘ klasse toevoegen |
| Symbolen uit tabel 2.23, of een legende | legende op het situatieschema; niet op het eendraadschema | ± legende op het eendraadschema toevoegen |
| Contactdozen ≤ 16 A: beschermingsgraad IPXX-D (afd. 5.3.5.2) — in de praktijk kinderbescherming | het symbool toont geen kinderbescherming | ± symbool «met aarding en kinderbescherming» gebruiken |
| Oude installatie (vóór 1/10/1981) aanduiden als «oude installatie» | niet voorzien | ± optie toevoegen |

## 5. Normen

Het AREI verwijst meestal algemeen naar «de normen bekrachtigd door de Koning of geregistreerd door het
NBN». Met nummer worden in Boek 1 alleen genoemd:

- **NBN C 61-112-1:2017** — contactdozen ≤ 32 A en ≤ 400 V voor huishoudelijk gebruik (afd. 5.3.5.2);
- **NBN C 61-144-1:1982**;
- **NBN 819**;
- **ISO/IEC 17020** — voor de erkende organismen.

Voor de symbolen is tabel 2.23 zelf de referentie. Het AREI noemt IEC 60617 niet. Daarom kiest de app
best overal het AREI-symbool, en gebruikt ze het IEC-symbool alleen waar tabel 2.23 niets voorziet.

## 6. Voorstel, in volgorde van belang

1. Lichtpunt als **×** tekenen (schema, plan, legende, pictogram in de app).
2. Op elk blad: **versie**, **hoedanigheid**, en twee **vakken voor handtekening en datum**
   (verantwoordelijke en erkend organisme).
3. Op het eendraadschema: **«1N~ 230 V»** of **«3N~ 400 V»** bij de aansluiting, en een **legende**.
4. Kabels met brandklasse: **«XVB Cca 3G2,5»** (instelbaar per kring).
5. Schakelaars met **open cirkel**; contactdoos als **∩ met aarde en kinderbescherming**.
6. De ontbrekende woningsymbolen uit punt 3 toevoegen als nieuwe bloktypes.
7. Pictogrammen van de toestellen gelijk trekken met tabel 2.23 (oven, droogkast, afwasmachine, boiler, motor…).

## 7. Uitgevoerd (versie na 1.0.4)

Alle zeven punten van het voorstel zijn in de app verwerkt:

1. **Lichtpunt** is nu een kruis **×** op het eendraadschema, het situatieschema, in de legende en in de app.
2. Elk blad heeft **versie** (in «Nummer / versie / datum»), **hoedanigheid** en BTW van de verantwoordelijke,
   en twee vakken **«handtekening en datum»**: verantwoordelijke uitvoering en erkend organisme.
   Versie en hoedanigheid vult u in bij de projecteigenschappen.
3. Op het eendraadschema staat **«1N~230V»** (of «3~230V», «3N~400V») bij de aansluiting; het titelblad noemt
   «Spanning en aard van de stroom: 1N~ 230 V 50 Hz» en heeft een **legende** van alle gebruikte symbolen.
4. Kabels staan er met brandklasse: **«XVB Cca 3G2,5»**. Per automaat in te stellen (Cca, B2ca, Dca, Eca of niets).
5. **Schakelaars** met open cirkel; **contactdoos** als boogje met aarde en kinderbescherming; spatwaterdichte
   contactdoos met **h**; **verdeelbord** als lege rechthoek; **impulsschakelaar** met het pulsteken.
6. Nieuwe bloktypes met hun symbool uit tabel 2.23: dimmer, drukknop, bewegingssensor, thermostaat,
   tijdschakelaar (minuterie), schakelklok, wandlichtpunt, fluorescentie-/ledarmatuur, projector, autonome
   veiligheidsverlichting, bel en accumulatieverwarming. Ze zitten ook in de tekstbeschrijving en de AI.
7. Pictogrammen volgens tabel 2.23: kookplaat (stippen), oven (stip onderaan), microgolven (golven), wasmachine
   (cirkel met stip), droogkast (∞ boven een stip), afwasmachine (kruis met cirkel), boiler (gearceerde cirkel),
   ventilator (∞), laadpaal (zuil «EV»), motor/pomp (M in een cirkel).

Niet in tabel 2.23 en dus met een eigen, in de legende verklaard pictogram: warmtepomp, koffiemachine, sauna,
zonnepanelen.

## 8. Aangevuld (versie na 1.0.5)

- **Meervoudige contactdoos** = één punt, tot vier stopcontacten; op het schema herhaald langs de leiding zoals in
  figuur 3.1. Afdeling 5.3.5.2 telt «enkelvoudige of meervoudige contactdozen»: hoogstens acht per eindstroombaan.
- **Aansluiting** op het schema: net, hoofdautomaat van de netbeheerder, kWh-teller, kabel naar het bord.
- **Aarding**: aardingsonderbreker en aardelektrode met Ra, op het schema en (te plaatsen) op het situatieschema.
- **Plaatsing van de leidingen** (tabel 2.23, C): in buis in wand, in wand, in buis op wand, op wand, ondergronds.
- **Laadinrichting** (hoofdstuk 7.22): eigen differentieel van 30 mA type B naast het hoofddifferentieel, zoals DIFF 3 in
  figuur 3.1. Een type B achter een type A meldt de app als waarschuwing.
- **Bronnen** (tabel 2.23, H en hoofdstuk 7.112): omvormer DC → AC en AC ↔ DC met Pmax en spanningen, zonnepanelen met
  aantal en Wp, DC-lastscheider, DC-smeltzekering, overspanningsbeveiliging. Thuisbatterij: niet in tabel 2.23, dus
  een eigen symbool met uitleg in de legende.
- **Domotica** (tabel 2.23, J): sturingseenheid met het basissymbool en de wijze van sturing.

De keuze van het type differentieel voor de omvormer (A of B) hangt af van de fabrikant; het AREI legt in 7.112 geen
type vast. De app stelt 300 mA type A voor.

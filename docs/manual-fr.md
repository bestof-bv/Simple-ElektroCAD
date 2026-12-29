# Simple ElektroCAD — manuel pour débutants

*Version 1.2.0 et ultérieure · Android et Windows 10/11 · [Nederlands](manual-nl.md) · [English](manual-en.md) · [Русский](manual-ru.md)*

Avec Simple ElektroCAD, vous dessinez l'installation électrique d'une maison ou d'un appartement.
Vous obtenez :

- le **schéma unifilaire** (*eendraadschema*) : le schéma du tableau, avec une ligne par circuit ;
- le **plan de position** (*situatieschema*) : le plan des pièces avec l'emplacement de chaque prise,
  point lumineux et interrupteur ;
- un **contrôle** selon le RGIE, le règlement belge ;
- un **jeu complet de feuilles A3** à imprimer ou à envoyer (PDF, ou DXF pour AutoCAD).

Vous commencez par l'installation. Ensuite, vous essayez tout sur un exemple : 9 petites étapes, environ
20 minutes en tout. Après, vous en savez assez pour faire votre propre projet. À la fin, vous trouvez une
référence et un lexique.

> **Attention.** L'application contrôle les principales règles du RGIE pour l'habitation. Elle ne remplace
> ni le règlement ni le contrôle de conformité (*keuring*). Vous restez responsable du schéma.

> **Langue.** L'application existe en néerlandais, français, anglais et russe. Vous choisissez la langue
> via **⋮ → Язык · Taal · Langue · Language**. Les dessins eux-mêmes sont toujours en néerlandais, comme
> le demande le contrôle.

## Sommaire

- [Ce qu'il vous faut](#ce-quil-vous-faut)
- [Installation](#installation)
- [L'écran](#lécran)
- **Premier projet, pas à pas**
  [1 Exemple](#étape-1-ouvrir-un-exemple) · [2 Propriétés](#étape-2-propriétés-du-projet-et-vos-coordonnées) ·
  [3 Schéma](#étape-3-le-schéma) · [4 Blocs](#étape-4-blocs--ajouter-une-prise) ·
  [5 Plan](#étape-5-le-plan-de-position) · [6 Tableau](#étape-6-la-vue-du-tableau) ·
  [7 Contrôle](#étape-7-le-contrôle-rgie) · [8 Description](#étape-8-schéma-à-partir-dune-description) ·
  [9 PDF](#étape-9-imprimer-un-pdf)
- [Votre propre projet de zéro](#votre-propre-projet-de-zéro)
- [Borne de recharge, panneaux solaires et batterie](#borne-de-recharge-panneaux-solaires-et-batterie)
- [PRO : l'IA avec un abonnement](#pro--lia-avec-un-abonnement)
- [Référence](#référence)
- [Lexique](#lexique)
- [Questions fréquentes](#questions-fréquentes)

---

## Ce qu'il vous faut

- Un téléphone avec Android 8.0 ou plus récent, **ou** un ordinateur avec Windows 10 ou 11 (64 bits).
- Sous Windows, aussi **Java** (version 17 ou plus récente). C'est gratuit ; vous lisez plus bas où le trouver.
- Internet ne sert qu'à télécharger l'application et pour l'IA (PRO). Tout le reste fonctionne hors ligne.
- Pratique à avoir sous la main : un plan de la maison avec les dimensions des pièces, et une petite liste
  de ce qui va où (prises, éclairage, appareils comme le four ou le lave-linge).

---

## Installation

### Android

1. Sur votre téléphone, ouvrez le site [simple-ecad.hvac-service.be](https://simple-ecad.hvac-service.be/fr/).
2. Touchez **Télécharger l'APK**.
   Vous avez un téléphone récent avec Gemini Nano (p. ex. Pixel 9/10 ou Galaxy S25/S26) ? Vous pouvez
   alors choisir **Télécharger l'APK Nano**. L'IA fonctionne alors sur le téléphone lui-même
   (avec [PRO](#pro--lia-avec-un-abonnement)).
3. Ouvrez le fichier téléchargé. Android demande si vous voulez installer des applications de cette
   source. Touchez **Autoriser**.
4. C'est fait : l'icône **Simple ElektroCAD** est parmi vos applications.

### Windows 10/11

1. **Installez Java**, si vous ne l'avez pas encore. Ouvrez
   [Adoptium Temurin JRE 21](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21),
   choisissez **JRE** et le fichier **.msi**, et installez-le comme n'importe quel programme.
2. Ouvrez le site [simple-ecad.hvac-service.be](https://simple-ecad.hvac-service.be/fr/) et cliquez sur **Installation (.exe)**.
   (Il existe aussi un paquet .msi, si vous préférez.)
3. Lancez le fichier. Vous voyez une fenêtre bleue de Windows (SmartScreen) ? Cliquez sur
   **Informations complémentaires**, puis sur **Exécuter quand même**. Cette fenêtre apparaît parce que le
   programme n'a pas de signature numérique ; il est sûr.
4. C'est fait : Simple ElektroCAD est dans le menu Démarrer et sur le bureau.
   Si Java manque encore, l'application ouvre elle-même la page de téléchargement.

---

## L'écran

<table><tr>
<td width="40%"><img src="img/fr/01_start.png" width="300" alt="Projet vide sur le téléphone"></td>
<td>

La première fois, l'application ouvre un projet vide nommé « Mijn woning ».

- **En haut** se trouvent le nom du projet, la flèche **↶** (annuler) et **⋮** (le menu).
- **Au milieu**, vous voyez la feuille de dessin. Zoomez et déplacez avec deux doigts.
- **En bas**, il y a cinq onglets :
  - **Schéma** — le schéma unifilaire ;
  - **Plan** — le plan des pièces (plan de position) ;
  - **Tableau** — l'aspect du tableau vu de face ;
  - **Blocs** — le schéma sous forme de liste, pour ajouter ou déplacer des éléments ;
  - **IA** — contrôle, calculs et schéma à partir d'une description.
    Un point rouge avec un nombre signifie : autant d'erreurs.

Vous n'avez jamais besoin d'« Enregistrer ». L'application enregistre tout elle-même.

</td></tr></table>

**Sur une tablette ou un ordinateur**, l'écran est large. Tout se trouve alors à côté du dessin : à gauche les
outils, à droite les propriétés de ce que vous touchez. Les onglets sont en haut. Il y en a un de plus : **Côte à côte** montre le schéma et le plan ensemble. Besoin de place ? Touchez **‹**
ou **›** au-dessus d'un panneau : il se replie. Zoomez avec la molette ou avec **−** et **+** sous le dessin.

<img src="img/fr/13_windows.png" width="720" alt="Fenêtre du programme sous Windows">

---

## Premier projet, pas à pas

Vous travaillez sur un exemple tout prêt : vous ne pouvez rien casser. Neuf étapes courtes, environ 20 minutes
en tout. Suivez-les sur le téléphone ou sur l'ordinateur : les boutons portent partout le même nom.

### Étape 1. Ouvrir un exemple

*Pourquoi : sur un exemple, vous pouvez tout essayer sans rien casser.*

<table><tr>
<td width="33%"><img src="img/fr/02_menu.png" width="250" alt="Menu"></td>
<td width="33%"><img src="img/fr/04_examples.png" width="250" alt="Exemples"></td>
<td>

1. Touchez **⋮** en haut à droite.
2. Touchez **Exemples de schémas**.
3. Touchez **Maison avec plan des pièces**.

L'exemple s'ouvre. Il contient déjà un schéma, un plan et un tableau.

Quelque chose ne vous plaît pas ? Touchez **↶**. Cela annule chaque étape.

</td></tr></table>

### Étape 2. Propriétés du projet et vos coordonnées

*Pourquoi : ces données figurent sur chaque feuille. Le contrôleur voit ainsi pour quelle adresse est le
schéma et qui l'a dessiné.*

<table><tr>
<td width="33%"><img src="img/fr/03_project.png" width="250" alt="Propriétés du projet"></td>
<td width="33%"><img src="img/fr/03b_project_installer.png" width="250" alt="Coordonnées de l'installateur"></td>
<td>

1. Touchez **⋮**, puis **Propriétés du projet**.
2. Remplissez ce que vous savez :
   - le **nom** du tableau, p. ex. « ALGEMEEN BORD » ;
   - l'**adresse de l'installation**, le **client** et son adresse ;
   - le **numéro du tableau** ;
   - vos coordonnées d'**installateur** : société, **qualité** (p. ex. installateur ou propriétaire), adresse,
     **numéro de TVA**, téléphone et e-mail ;
   - vos initiales sous **Dessiné par (Getekend)**, la **date** et la **version** des plans (1, 2, …).
   Le RGIE demande que ces données figurent sur chaque feuille.
3. Faites défiler vers le bas. Vous y trouvez les données du raccordement au réseau.
   Vous ne les connaissez pas ? Laissez-les telles quelles. Les valeurs par défaut conviennent à la
   plupart des maisons belges.
4. Touchez **Enregistrer**.

</td></tr></table>

### Étape 3. Le schéma

*Pourquoi : ici, vous voyez le schéma unifilaire tel qu'il sera imprimé, et vous modifiez un circuit.*

<table><tr>
<td width="33%"><img src="img/fr/05_schema.png" width="250" alt="Schéma"></td>
<td width="33%"><img src="img/fr/06_schema_edit.png" width="250" alt="Modifier un disjoncteur"></td>
<td>

1. Touchez **Schéma** en bas. Vous voyez le schéma unifilaire. Zoomez avec deux doigts.
2. Touchez un **disjoncteur** : l'interrupteur qui protège un circuit. Un panneau s'ouvre en bas.
3. Modifiez avec **−** et **+** :
   - les **ampères** du disjoncteur, p. ex. 20 A ;
   - la **section du câble**, p. ex. 2,5 mm².
4. Sous les boutons se trouvent les valeurs calculées. **ΔU** est la tension perdue dans le câble : plus
   le câble est long et fin, plus ce nombre est élevé.

Essayez : mettez le câble à 1,5 mm². Le disjoncteur devient rouge. Cela signifie : ce câble est trop fin
pour ce disjoncteur. Le nombre sur l'onglet **IA** augmente. Touchez **↶** pour revenir en arrière.

Sous chaque disjoncteur se trouve le **nom du circuit**, p. ex. « Stopcontacten keuken » (prises cuisine). L'application
le compose à partir des points et de la pièce. Vous préférez le vôtre ? Remplissez **Libellé** du disjoncteur.

Le schéma ne tient pas sur une feuille ? **‹** et **›** affichent les autres. **Vue d'ensemble** montre le schéma de façon plus compacte.

</td></tr></table>

### Étape 4. Blocs : ajouter une prise

*Pourquoi : dans la liste, vous ajoutez ou déplacez un élément rapidement, sans dessiner.*

<table><tr>
<td width="33%"><img src="img/fr/07_blocks.png" width="250" alt="Blocs"></td>
<td>

Touchez **Blocs** en bas. Vous voyez le schéma sous forme de liste, de haut en bas :
le **TELLER** (le compteur), le **différentiel général**, les **circuits** (A : -F1 – Stopcontacten keuken, B : -F2 – Stopcontacten living…) et dans
chaque circuit les **points** (A.1, A.2… : prises, points lumineux).

Pour ajouter une prise :

1. Touchez **+** à côté du circuit « Keuken ». Vous voyez des groupes : **Prises**, **Éclairage**, **Commande**…
2. Touchez **Prises** et choisissez : normale, double, triple, quadruple ou étanche.
   La nouvelle prise apparaît à la fin du circuit.

Une prise double, triple ou quadruple compte pour **un seul point**. Le RGIE compte aussi ainsi : au plus huit
prises simples ou multiples par circuit.

L'application ne propose que ce que le RGIE permet à cet endroit.

</td></tr></table>

<table><tr>
<td width="50%"><img src="img/fr/21_picker_groups.png" width="250" alt="Les groupes"></td>
<td width="50%"><img src="img/fr/22_picker_sockets.png" width="250" alt="Les prises"></td>
</tr></table>

<!-- page -->

Vous pouvez aussi :

- **⋮** à côté d'un bloc : le monter ou le descendre, le copier, le renommer, le déplacer ou le supprimer.
- **⠿** à gauche d'un bloc : maintenez et faites-le glisser vers un autre circuit.
- **+ Tableau** en haut : ajouter un deuxième tableau.

Sur une tablette ou un ordinateur, les propriétés du bloc sont à côté de la liste :

<img src="img/fr/16_windows_blocks.png" width="720" alt="Blocs sous Windows">

### Étape 5. Le plan de position

*Pourquoi : le plan de position montre au contrôleur où se trouve chaque point dans la maison.*

Touchez **Plan**. Sur une tablette ou un ordinateur, vous voyez cet écran :

- **Gelijkvloers** — l'étage. Touchez-le pour ajouter ou renommer un étage.
- **Sélection** — choisir un élément et le faire glisser. Tirez sur un bord ou un coin pour agrandir ou réduire une pièce.
- **Câble** — dessiner le parcours du câble et mesurer sa longueur. Voir plus loin.
- **Pièce** — ajouter une pièce. Donnez un nom, une largeur et une profondeur. Les portes et les fenêtres
  s'ajoutent ensuite dans le menu de la pièce.
- **Tout verrouiller** — les pièces et le mobilier restent en place, même si votre doigt passe dessus.
- **Plan de fond** — placer le plan de l'architecte sous votre dessin. Voir plus loin.
- **Tracer une pièce** — dessiner une pièce en touchant deux coins.
- **Composants** — tout ce que vous pouvez poser sur le plan. Touchez un symbole, puis le plan. En bas de la liste : **Raccordement et terre** et **Mobilier**.
- **Circuits** — tous les circuits avec la longueur de leur câble. Touchez un circuit pour voir son câble.
- **Propriétés** — modifiez ici ce que vous touchez.

<img src="img/fr/14_windows_plan.png" width="720" alt="Plan sur une tablette ou un ordinateur">

<!-- page -->

<table><tr>
<td width="33%"><img src="img/fr/08_plan.png" width="250" alt="Plan sur le téléphone"></td>
<td>

**Sur le téléphone**, les mêmes boutons sont au-dessus du plan. Touchez **Placer** pour les prises, la lumière et
les interrupteurs, ou **Mobilier** pour une armoire, une baignoire ou un lavabo. Les propriétés sont en bas.

Avant de placer, choisissez un **circuit**, p. ex. « A · -F1 – Stopcontacten keuken ». Le nouveau point va alors dans ce circuit.

Regardez la salle de bains. Autour de la baignoire et de la douche se trouve une ligne pointillée avec
**V1** et **V2**. Ce sont les volumes de la salle de bains. Aucune prise ni aucun interrupteur ne peut s'y
trouver. Si vous en placez un quand même, l'application signale une erreur.

<img src="img/d_badkamer.jpg" width="420" alt="Salle de bain avec les zones humides V1 et V2">

</td></tr></table>

<!-- page -->

<table><tr>
<td width="33%"><img src="img/fr/25_cable.png" width="250" alt="Câbles sur le téléphone"></td>
<td>

**Poser les câbles.** L'application cherche elle-même un chemin dans la maison. Vous pouvez ensuite le changer.

1. Touchez **Câble**.
2. Choisissez le **circuit**.
3. Touchez **Poser**. L'application dessine le câble du tableau vers tous les points, par le couloir et les portes,
   et le mesure, montées et descentes comprises. **Tout poser** le fait pour tous les circuits sans câble.

Dessinez d'abord les portes. Sans porte, le câble traverse le mur et l'application dit combien de trous percer.

Le câble passe ailleurs ? **Tirez sur la ligne.** Ou dessinez-le vous-même : touchez chaque point, dans l'ordre du câble.
Pour une dérivation, touchez **Nouvelle dérivation**, puis le câble, puis le point.

<img src="img/d_kabels.jpg" width="420" alt="Plan des câbles d'une maison">

</td></tr></table>

<!-- page -->

**Contrôler la longueur.** Vous savez ainsi combien de câble il faut, et s'il n'est pas trop long. Pour chaque circuit :

- **Jusqu'au point le plus éloigné** — avec cette longueur, l'application calcule la chute de tension et le court-circuit.
- **Avec réserve** — ces mètres vont dans la liste de matériel.
- **Vert ou rouge** — la longueur permise. Rouge : trop long. Prenez un câble plus gros ou un chemin plus court.
- **Mettre … m dans le schéma** — reprend la longueur mesurée dans le schéma.
- **Réglages du câble** — la hauteur du câble (d'habitude 2,5 m), la réserve, et par les portes ou tout droit.

<img src="img/d_kabellengtes.jpg" width="420" alt="Longueur de chaque câble sur le plan des câbles">

<!-- page -->

**Deux feuilles : courant et lumière.** Chaque feuille montre seulement ce dont vous avez besoin.

1. En haut, touchez **Feuille : Tout**. Sur une tablette ou un ordinateur : voyez à droite, sous **Sur la feuille**.
2. Choisissez **Prises et interrupteurs** ou **Éclairage**.
3. Touchez **Poser**. L'application pose seulement les câbles de cette feuille. Les autres restent.

Que trouvez-vous où ?

- **Prises et interrupteurs** — le câble du tableau vers les prises, les appareils et les interrupteurs.
- **Éclairage** — le fil de l'interrupteur vers les lampes, en arc libre. Chaque groupe de lampes a sa couleur. La partie le long du mur est comptée.
- **Va-et-vient et permutateurs** — le fil va d'interrupteur en interrupteur, puis à la lampe.

L'arc gêne ? **Tirez dessus.** Les interrupteurs sont sur les deux feuilles, chaque mètre de câble sur une seule.

<img src="img/d_kracht.jpg" width="420" alt="Feuille prises et interrupteurs">
<img src="img/d_licht.jpg" width="420" alt="Feuille éclairage">

<!-- page -->

**Dessiner sur le plan de l'architecte.** Ainsi, les pièces ont tout de suite les bonnes dimensions.

1. Touchez **Plan de fond**, puis **Charger le plan**. Choisissez une photo ou un scan (JPG, PNG) ou un dessin DXF.
2. Touchez **Échelle avec deux points**. Touchez deux points dont vous connaissez la distance, p. ex. les coins de la façade.
   Remplissez la distance et touchez **Appliquer**. Pour un DXF, l'échelle est le plus souvent déjà juste.
3. Touchez **Tracer une pièce** et tapez le nom. Touchez un coin de la pièce, puis le coin opposé.
   Faites-le pour chaque pièce. Les murs se collent aux pièces voisines.

Ajoutez ensuite les portes et les fenêtres dans le menu de la pièce.

<img src="img/fr/26_underlay.png" width="720" alt="Plan de l'architecte sous les pièces">

<!-- page -->

**Bien placer le plan de fond.** Touchez **Plan de fond**. Faites glisser le plan à sa place avec le doigt ou la souris. Vous voyez aussi ces réglages :

- **Opacité** — rendez le plan plus pâle ou plus foncé.
- **Rotation** — redressez un scan de travers, par pas d'un demi-degré.
- **Afficher** — cachez le plan un moment, sans le supprimer.
- **Imprimer avec le plan** — cochez ceci si le plan doit figurer sur le PDF. Sinon, il n'y est pas.
- **Calques du dessin** — seulement pour un DXF, sur un écran large. Masquez ce qui ne sert pas, p. ex. le mobilier.

Vous avez un **DWG** ? Enregistrez-le en DXF dans votre logiciel CAO. Vous avez un **PDF** ? Enregistrez la page en JPG ou PNG.

<img src="img/fr/29_underlay_settings.png" width="300" alt="Réglages du plan de fond">

<!-- page -->

**Lignes de circuit : quels points vont ensemble ?** Un arc relie les points d'un même circuit. D'un interrupteur, il va vers les lampes
qu'il commande. Le trajet du câble se trouve sous **Câble**.

- Sur le téléphone, touchez **Lignes de circuit**. Sur une tablette ou un ordinateur, les boutons sont à droite, sous **Sur la feuille**.
- **Toutes** montre tous les circuits. Avec **Circuit actif**, vous choisissez un circuit ; les autres points deviennent gris.
- À l'impression, tous les circuits sont toujours visibles, sauf si vous choisissez **Aucune**.

<img src="img/fr/28_lines.png" width="720" alt="Lignes de circuit sur le plan">

<!-- page -->

**Le schéma et le plan côte à côte.** Sur une tablette ou un ordinateur, vous voyez les deux en même temps.

- Touchez **Côte à côte** en haut. Le schéma est à gauche, le plan à droite.
- Touchez un point dans le schéma. Le plan montre où il se trouve. L'inverse fonctionne aussi.
- Si vous changez quelque chose à gauche, vous le voyez tout de suite à droite.

<img src="img/fr/27_split.png" width="720" alt="Schéma et plan côte à côte">

### Étape 6. La vue du tableau

*Pourquoi : vous voyez si tout tient dans le coffret, et comment vous allez monter le tableau.*

<table><tr>
<td width="33%"><img src="img/fr/09_board.png" width="250" alt="Tableau"></td>
<td>

Touchez **Tableau** en bas. Vous voyez le tableau de face : les rails, chaque appareil à sa largeur
réelle, avec son étiquette.

- L'application choisit elle-même un coffret Hager adapté. Vous en voulez un autre ? Touchez le nom du
  coffret, p. ex. **Gamma 2×13**.
- Touchez un appareil pour le déplacer à gauche, à droite, une rangée plus haut ou plus bas, ou pour
  insérer une place libre (réserve).
- **Auto** remet tout comme l'application l'avait proposé.

Quand vous ajoutez un circuit au schéma, il apparaît de lui-même dans le tableau.

</td></tr></table>

<img src="img/fr/15_windows_board.png" width="720" alt="Tableau sous Windows">

### Étape 7. Le contrôle RGIE

*Pourquoi : l'application trouve les erreurs avant le contrôleur, et les corrige le plus souvent elle-même.*

<table><tr>
<td width="33%"><img src="img/fr/11_ai_errors.png" width="250" alt="Contrôle RGIE"></td>
<td width="33%"><img src="img/fr/12_schema_errors.png" width="250" alt="Erreurs sur le schéma"></td>
<td>

1. Ouvrez un exemple avec des erreurs : **⋮ → Exemples de schémas → Erreurs à contrôler**.
2. Touchez **IA** en bas et descendez jusqu'à **Contrôle selon le RGIE**.
3. Vous voyez combien il y a d'erreurs et d'avertissements. En dessous, chaque erreur est expliquée en
   mots simples, p. ex. « Circuit C : lave-linge — différentiel 30 mA requis ».
4. Choisissez ce que vous voulez faire :
   - touchez le **lien bleu** sous une erreur pour corriger seulement celle-là ;
   - touchez **Afficher** pour voir l'endroit sur le schéma (en rouge) ;
   - touchez **Tout corriger automatiquement** pour tout régler d'un coup.

Regardez ensuite le schéma. Ce n'est pas ce que vous vouliez ? Touchez **↶**.

</td></tr></table>

### Étape 8. Schéma à partir d'une description

*Pourquoi : vous avez un premier schéma en une minute, sans dessiner.*

<table><tr>
<td width="33%"><img src="img/fr/10_ai.png" width="250" alt="Description"></td>
<td>

1. Touchez **IA** en bas. En haut se trouve **Description du schéma**.
2. Tapez quelles pièces il y a et ce qu'elles contiennent, p. ex. :

   > Cuisine : 6 prises, plaque de cuisson, four, lave-vaisselle ; Salle de bain : 2 points lumineux, 1 prise

3. Touchez **Appliquer (hors ligne)**.

L'application crée elle-même les circuits, disjoncteurs, différentiels et câbles, selon le RGIE.
Vous pouvez écrire en français, en néerlandais, en anglais ou en russe.

Vous voulez ajouter ou retirer quelque chose plus tard ? Tapez p. ex. « Garage : +2 prises » ou
« -1 point lumineux » et touchez de nouveau **Appliquer (hors ligne)**.

Également utile :

- **Schéma actuel** montre votre schéma sous forme de texte. Avec **Modifier comme texte**, vous changez
  ce texte.
- **Exemple** remplit un texte d'exemple.
- **Avec Claude** comprend aussi des phrases ordinaires, comme « deux prises doubles près de la fenêtre de
  la cuisine ». C'est une fonction [PRO](#pro--lia-avec-un-abonnement). Dans la version Nano, le bouton
  s'appelle **Avec Gemini Nano**.

Plus bas sur cet onglet se trouvent **Schéma du tableau par photo**, **Calcul des circuits**,
**Répartition des phases** et **Tableaux et matériel**.

</td></tr></table>

### Étape 9. Imprimer un PDF

*Pourquoi : le PDF est ce que vous imprimez, envoyez au client ou remettez au contrôleur.*

1. Touchez **⋮**, puis **Exporter PDF (EPLAN A3, toutes les feuilles)**.
2. Sur le téléphone, vous choisissez où va le PDF : mail, Drive ou imprimante.
   Sous Windows, vous choisissez un dossier pour enregistrer le PDF.

Le PDF contient ces feuilles :

| | |
|---|---|
| <img src="img/s1_titelblad.jpg" width="340" alt="Page de titre"> | **Page de titre** (*titelblad*) — avant chaque tableau : adresse, client, installateur, tension et nature du courant (p. ex. 1N~ 230 V), liste des feuilles et **légende** des symboles. |
| <img src="img/s2_eendraadschema.jpg" width="340" alt="Schéma unifilaire"> | **Schéma unifilaire** (*eendraadschema*) — avec les noms des appareils (-Q0, -FD1, -F1…), les câbles et les numéros des points. |
| <img src="img/s3_situatieschema.jpg" width="340" alt="Plan de position"> | **Plan de position** (*situatieschema*) — le plan avec les points, les volumes de la salle de bains, un récapitulatif des points et une légende. |
| <img src="img/s8_kabelplan.jpg" width="340" alt="Plan des câbles"> | **Plan des câbles** (*kabelplan*) — une feuille pour les prises et interrupteurs, une pour l'éclairage, avec le parcours des câbles, avec la longueur par circuit et la longueur maximale. Seulement si vous avez posé des câbles. |
| <img src="img/s4_bordaanzicht.jpg" width="340" alt="Vue du tableau"> | **Vue du tableau** (*bordaanzicht*) — le tableau de face, avec les places libres. |
| <img src="img/s6_stuklijst.jpg" width="340" alt="Liste de matériel"> | **Liste de matériel** (*stuklijst*) — tout ce qu'il faut acheter : appareils, points, mètres de câble et coffret. |
| <img src="img/s5_berekeningen.jpg" width="340" alt="Calculs"> | **Calculs** (*berekeningen*) — courants et chute de tension par circuit, pour qui veut les vérifier. |

En bas de chaque feuille se trouve un cadre avec vos données de l'étape 2, la version et deux cases vides : vous
et le contrôleur y signez, avec la date, quand l'installation est conforme.

Les symboles sont ceux du RGIE (tableau 2.23). Un point lumineux est une croix **×**, un interrupteur un petit
cercle ouvert avec un trait, une prise un arc avec terre et sécurité enfants.

Via le menu, vous pouvez aussi exporter en **DXF** (pour AutoCAD), en **SVG** (la feuille ouverte, en image),
la **Liste de matériel (CSV)** (pour Excel) et **Exporter le projet (JSON)** (une copie de sécurité).

---

## Votre propre projet de zéro

Maintenant que vous connaissez tout, faites votre propre projet. Suivez cet ordre :

1. Touchez **⋮ → Nouveau projet**.
2. Remplissez vos données via **⋮ → Propriétés du projet** (comme à l'étape 2).
3. Allez dans **IA → Description du schéma**. Tapez les pièces et les appareils et touchez
   **Appliquer (hors ligne)**. C'est le chemin le plus rapide vers un premier schéma.
4. Allez dans **Plan**. Ajoutez chaque pièce avec **+ Pièce**, avec ses dimensions. Ajoutez les portes et
   les fenêtres. Vous avez un plan de l'architecte ? Tracez les pièces par-dessus avec **Plan de fond** (voir l'étape 5).
5. Touchez **Depuis le schéma**. L'application pose les points du schéma sur le plan. Déplacez-les au bon endroit.
6. Vérifiez les disjoncteurs, câbles et longueurs de câble dans **Schéma** ou **Blocs**.
7. Allez dans **IA → Contrôle selon le RGIE** et corrigez les erreurs, jusqu'à « Erreurs : 0 ».
8. Vérifiez dans **Tableau** si tout tient dans le coffret.
9. Faites le PDF : **⋮ → Exporter PDF (EPLAN A3, toutes les feuilles)**.

Besoin d'un autre tableau, p. ex. pour le garage ou un étage ? Allez dans **Schéma → Tableaux →
Ajouter un tableau…**. Choisissez
**Sous-tableau — depuis un circuit d'un autre tableau** s'il est alimenté par un autre tableau. Choisissez
**Raccordement séparé (compteur propre)** s'il a son propre compteur.

---

## Borne de recharge, panneaux solaires et batterie

*Pourquoi : ces appareils ont leur propre différentiel et leurs propres règles. L'application place tout le groupe d'un coup.*

<table><tr>
<td width="33%"><img src="img/fr/24_kits.png" width="250" alt="Groupes prêts à l'emploi"></td>
<td>

1. Touchez **Blocs** en bas, puis **+** à côté de **TELLER**.
2. Touchez **Groupes prêts à l'emploi avec leur différentiel**.
3. Choisissez ce que vous installez :
   - **Borne de recharge** : un différentiel de 30 mA type B, un disjoncteur et la borne ;
   - **Panneaux solaires** : un différentiel, un disjoncteur, l'onduleur et une chaîne de panneaux ;
   - **Panneaux solaires avec batterie** : la même chose, avec un onduleur hybride et une batterie.
4. Touchez les panneaux dans **Schéma**. Réglez leur nombre avec **−** et **+**. L'application choisit un onduleur
   adapté et recalcule le courant du circuit.
5. Touchez **Toutes les propriétés** pour remplir le reste : la puissance d'un panneau, la tension, et la
   capacité de la batterie.

</td></tr></table>

<!-- page -->

Le groupe se place **à côté** du différentiel principal, pas derrière. En cas de défaut, une borne peut laisser
fuir du courant continu. Ce courant aveugle un différentiel ordinaire (type A). La figure 3.1 du RGIE le dessine
aussi ainsi.

Regardez l'exemple **Maison avec panneaux solaires, batterie et borne** (⋮ → Exemples de schémas) :

<img src="img/s7_zonnepanelen.jpg" width="720" alt="Schéma avec borne, onduleur, panneaux et batterie">

**Trop de panneaux ?** L'application avertit si l'onduleur ou le disjoncteur est trop petit, et si la tension devient
trop haute pour l'onduleur. Une *chaîne* est une rangée de panneaux branchés l'un après l'autre. Répartissez alors les panneaux sur deux chaînes.

Pour les panneaux solaires, le RGIE demande aussi des cadres mis à la terre, des câbles marqués et deux panneaux
d'avertissement. L'application vous le rappelle sur l'onglet **IA**. Demandez au fabricant de l'onduleur quel type
de différentiel il faut.

---

## PRO : l'IA avec un abonnement

Tout ce que vous avez vu plus haut est et reste **gratuit** : schéma, plan, tableau, contrôle RGIE, PDF
et DXF. **PRO** ajoute une IA qui rend le travail plus rapide :

- **Avec Claude** (étape 8) : l'IA fait un schéma à partir de phrases ordinaires ;
- **Schéma du tableau par photo** : prenez en photo un tableau existant, l'IA en fait un schéma ;
- **Analyse** : l'IA relit votre schéma et donne des conseils.

| | |
|---|---|
| Prix | **€ 9,99 HTVA par mois** (vous payez € 12,09 TVAC, TVA 21 %) |
| Paiement | via Mollie : Bancontact, iDEAL ou carte. Ensuite automatiquement chaque mois. |
| Résiliation | quand vous voulez, dans l'application. PRO fonctionne jusqu'à la fin du mois payé. |

### Utilisation de l'IA

Dans **⋮ → PRO**, vous voyez **IA ce mois-ci : … jetons**. C'est la quantité de texte que l'IA a lue et
écrite pour vous ce mois-ci. Un jeton correspond à peu près à une syllabe. Un schéma à partir d'une
description prend en général quelques milliers de jetons. Le 1er du mois, le compteur repart à zéro.

L'abonnement est prévu pour un usage normal. Si vous utilisez l'IA exceptionnellement beaucoup, elle peut
faire une pause jusqu'au 1er du mois suivant. Le reste de l'application continue de fonctionner normalement.

### Si quelque chose ne fonctionne pas

| Ce que vous voyez | Ce que vous faites |
|---|---|
| « Paiement pas encore confirmé » | Attendez une minute. Touchez ensuite **Actualiser le statut**. |
| « Le paiement a échoué » | Touchez de nouveau **Passer à PRO** et payez encore une fois. |
| L'IA dit que l'utilisation de ce mois est épuisée | Attendez le 1er du mois. Le reste de l'application fonctionne. |
| « Reconnectez-vous » | Touchez **⋮ → PRO** et demandez un nouveau code. |
| Pas d'internet | L'IA ne fonctionne pas. Tout le reste, si. |

<!-- page -->

### Démarrer PRO, pas à pas

<table><tr>
<td width="50%"><img src="img/fr/18_pro.png" width="250" alt="PRO : se connecter"></td>
<td width="50%"><img src="img/fr/19_pro_active.png" width="250" alt="PRO actif"></td>
</tr></table>

1. Touchez **⋮ → PRO**. Vous voyez ce que fait PRO et ce qu'il coûte.
2. Saisissez votre **adresse e-mail** et touchez **Recevoir le code**. Pas besoin de mot de passe.
3. Vous recevez un e-mail avec un **code à 6 chiffres**. Tapez ce code dans l'application et touchez
   **Se connecter**. Pas d'e-mail ? Regardez dans vos indésirables. Mauvaise adresse ? Touchez **Autre e-mail**.
4. Touchez **Passer à PRO**. La page de paiement de Mollie s'ouvre.
5. Payez. Vous voyez ensuite « Merci ». Revenez à l'application.
6. Touchez **Actualiser le statut**. En vert, il y a maintenant **PRO actif, prochain renouvellement le …**.

C'est fait. Sur l'onglet **IA**, les boutons avec Claude fonctionnent maintenant tout de suite.

### Résilier et se déconnecter

- **Résilier :** touchez **Résilier l'abonnement**, puis **Oui, résilier**. Mollie ne prélève plus rien.
  PRO fonctionne encore jusqu'à la date indiquée dans la fenêtre. Vous pouvez toujours **Passer à PRO**
  plus tard.
- **Se déconnecter :** touchez **Se déconnecter**. Cet appareil est déconnecté, mais votre abonnement
  continue. Connectez-vous avec la même adresse e-mail pour utiliser PRO sur un autre appareil, p. ex.
  sous Windows.

---

## Référence

### Menu ⋮

| Élément | Ce qu'il fait |
|---|---|
| Propriétés du projet | Les données pour les feuilles : adresse, client, installateur, numéro du tableau, et les données du raccordement. |
| Nouveau projet | Commence un projet vide. Vous récupérez le précédent avec ↶. |
| Exemples de schémas | Cinq exemples pour s'exercer. Les données sont inventées. |
| Exporter PDF / DXF / SVG | Les feuilles de dessin, à imprimer ou à envoyer. |
| CSV | La liste de matériel, à ouvrir dans Excel. |
| JSON | Une copie de sécurité du projet, ou pour le transférer vers un autre appareil. |
| Profil de contrôle | La sévérité du contrôle. Vous pouvez rendre le RGIE plus strict, jamais plus souple. |
| PRO | Se connecter, souscrire ou résilier l'abonnement, et voir combien d'IA vous avez utilisé ce mois-ci. |
| Язык · Taal · Langue · Language | La langue de l'application. |
| Manuel d'utilisation (PDF) | Ouvre ce manuel, dans la langue de l'application. |
| Rechercher des mises à jour | Cherche une nouvelle version et donne le lien de téléchargement. L'application le fait aussi elle-même, une fois par jour. |

<!-- page -->

### Ce que l'application contrôle

- **Différentiel** (l'interrupteur qui vous protège contre l'électrocution) : au plus 300 mA à
  l'origine. 30 mA pour la salle de bains, le lave-linge, le sèche-linge, le lave-vaisselle et tout ce qui
  est à l'extérieur.
- **Prises :** au plus 8 par circuit, sur un câble d'au moins 2,5 mm² et un disjoncteur d'au plus 20 A.
- **Section du câble :** le câble doit supporter le courant du disjoncteur. L'application tient compte de
  la façon dont le câble est posé (dans un tube, avec d'autres câbles, dans la chaleur).
- **Gros appareils** comme le four et la plaque de cuisson : chacun sur son propre circuit. Une borne de
  recharge reçoit un différentiel de type B, à côté du différentiel principal.
- **Chute de tension :** au plus 3 % pour l'éclairage et 5 % pour le reste. Les câbles longs et fins
  perdent trop.
- **Longueur de câble :** si le schéma indique moins de câble que le plan, l'application avertit et reprend la bonne longueur.
- **Court-circuit :** le disjoncteur doit couper assez vite en cas de court-circuit, et être assez
  robuste pour le courant du réseau.
- **Volumes** de la salle de bains (V1/V2) et la zone d'éclaboussures autour du lavabo.
- **Le tableau :** est-ce que tout tient, et reste-t-il de la place libre.

<img src="img/d_berekeningen.jpg" width="720" alt="Calculs">

<!-- page -->

### Bon à savoir

- **Icônes :** chaque appareil montre son symbole comme sur le dessin. Vous le reconnaissez ainsi vite.
- **Prise double :** c'est un seul point. Choisissez-la dans le groupe **Prises**, ou sélectionnez le point sur le
  plan et touchez **+ prise**.
- **Pose du câble :** choisissez sur le disjoncteur **sous tube dans le mur**, **dans le mur, sans tube**, **sous tube sur le mur**, **apparent sur le mur**
  ou **enterré**. Les signes du RGIE apparaissent à côté du câble. Sans choix, l'application dessine « in buis in wand ».
- **Domotique :** choisissez le groupe **Domotique**, ou cochez sur un interrupteur ou une prise comment vous le
  commandez : bouton-poussoir, sans fil, programme ou détecteur.
- **Prise étanche** (extérieur, garage) : ouvrez la prise et choisissez « étanche » sous **Exécution**. Le dessin
  montre alors un **h**.
- **Classe de feu du câble :** l'application écrit « XVB Cca 3G2,5 », comme le RGIE. Une autre classe se choisit
  sur le disjoncteur, sous **Classe de réaction au feu du câble (CPR)**.
- **Plus de symboles :** variateur, bouton-poussoir, détecteur de mouvement, thermostat, minuterie, horloge
  programmable, applique, réglette, projecteur, éclairage de secours, sonnette et radiateur à accumulation.
  Vous les trouvez dans le menu **+**.
- **Placement libre :** un point ne doit pas forcément être au mur, p. ex. un point lumineux au milieu de la pièce.
- **À l'extérieur :** vous pouvez aussi poser des points dans le jardin ou sur la terrasse. Ces circuits
  doivent être sur 30 mA.
- **Autre circuit :** sélectionnez le point sur le plan et choisissez un autre circuit dans le menu.
- **Choisir un autre type :** touchez un interrupteur, une lampe ou un appareil et choisissez sous **Type d'appareil**.
  Il reste à sa place.
- **Va-et-vient et permutateur** (commander une lampe de deux ou trois endroits) sont dans la liste des appareils.
  Placez le second va-et-vient sur le même circuit. L'application le relie au premier et aux lampes.
- **Autres appareils dans le tableau** (p. ex. un contacteur ou un parafoudre) : saisissez vous-même la largeur.

---

## Lexique

L'application et les dessins utilisent les termes belges en néerlandais. Voici ce qu'ils signifient.

| Mot | Ce qu'il signifie |
|---|---|
| **Eendraadschema** | Schéma unifilaire : le schéma du tableau, chaque circuit sur une ligne. Le contrôle le demande. |
| **Situatieschema** | Plan de position : le plan des pièces avec l'emplacement de chaque prise, point lumineux et interrupteur. |
| **AREI / RGIE** | Le règlement belge sur les installations électriques. |
| **Keuring** | Contrôle de conformité de l'installation par un organisme agréé. |
| **Kring** | Circuit : tout ce qui se trouve derrière un disjoncteur, p. ex. les prises de la cuisine. Chaque circuit a une lettre : A, B, C… |
| **Automaat** | Disjoncteur : l'interrupteur qui protège un circuit. Sur le dessin : -F1, -F2… |
| **Differentieel** | Différentiel : l'interrupteur qui vous protège contre l'électrocution : 300 mA pour toute la maison, 30 mA pour les locaux humides. Sur le dessin : -FD1… |
| **Hoofdschakelaar** | Interrupteur général : coupe tout le tableau. Sur le dessin : -Q0. |
| **TELLER** | Le compteur : là où le courant du réseau arrive. |
| **Verdeelbord** | Tableau de distribution : le coffret avec les disjoncteurs. Un *onderverdeelbord* (sous-tableau) est alimenté par un autre tableau. |
| **Bordaanzicht** | Le tableau dessiné de face. |
| **Stuklijst** | Liste de matériel : tout le matériel. |
| **Punt** | Point : une prise, un point lumineux ou un interrupteur. Chaque point a un numéro : A.1, A.2… |
| **ΔU** | Chute de tension dans le câble, en %. |
| **Ib, In, Iz** | Le courant dont l'appareil a besoin, le courant du disjoncteur, et le courant que le câble supporte. |
| **Ik, Zs** | Le courant en cas de court-circuit, et la résistance du circuit. Ensemble, ils décident si le disjoncteur coupe à temps. |
| **TT, Ra** | La façon dont la maison est mise à la terre (en Belgique généralement TT), et la résistance de la prise de terre. |

---

## Questions fréquentes

**Quelque chose a mal tourné. Comment revenir en arrière ?**
Touchez **↶** en haut. Chaque toucher annule une étape.

**Où est mon projet ?**
Sur votre appareil. L'application l'enregistre elle-même. Vous voulez une copie ? Touchez
**⋮ → Exporter le projet (JSON)**. Sur un autre appareil, ouvrez-le avec **Importer un projet (JSON)**.

**Pourquoi la prise de la salle de bains est-elle rouge ?**
Elle se trouve dans un volume (V1/V2), ou le circuit n'a pas de différentiel 30 mA. Déplacez le point sur
le plan, ou touchez le lien bleu sur l'onglet **IA** pour la corriger.

**Le schéma et le plan sont-ils deux dessins séparés ?**
Non. Un point sur le plan est le même point que dans le schéma. Si vous changez l'un, l'autre change aussi.

**Pourquoi je vois moins de feuilles que dans le PDF ?**
Chaque onglet montre ses propres feuilles : le schéma sous **Schéma**, le plan sous **Plan**, le tableau sous **Tableau**.
Le PDF et le DXF contiennent tout, avec en plus les pages de titre, la liste de matériel et les calculs.

**Sous Windows, l'application ne démarre pas.**
Java manque sans doute. Cliquez sur **Java downloaden** dans le menu Démarrer, ou ouvrez
[Adoptium](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21).

**Faut-il internet ?**
Seulement pour l'IA (PRO). Tout le reste fonctionne hors ligne.

**Combien coûte PRO ?**
€ 9,99 HTVA par mois. Voir [PRO](#pro--lia-avec-un-abonnement). Tout le reste est gratuit.

**Est-ce que je reçois une facture ?**
Oui. Après chaque paiement, Mollie envoie une confirmation à votre adresse e-mail.

**Puis-je remettre ce PDF au contrôleur ?**
Oui, c'est une bonne base. Mais vous restez responsable : vérifiez le schéma avant de le remettre.

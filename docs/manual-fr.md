# Simple ElektroCAD — manuel pour débutants

*Version 1.0.3 et ultérieure · Android et Windows 10/11 · [Nederlands](manual-nl.md) · [English](manual-en.md) · [Русский](manual-ru.md)*

Simple ElektroCAD vous aide à dessiner le **schéma unifilaire** (*eendraadschema*) et le **plan de
position** (*situatieschema*) d'une maison ou d'un appartement, les contrôle selon les règles du RGIE et
imprime un jeu complet de feuilles A3 (PDF, ou DXF pour AutoCAD).

Ce manuel vous guide pas à pas : d'abord l'installation, ensuite la visite d'un exemple tout prêt
(9 étapes, environ 20 minutes), puis comment démarrer votre propre projet. À la fin : une référence et un
lexique.

> Le contrôle dans l'application est un modèle simplifié du RGIE pour l'habitation. Il aide le
> concepteur, mais ne remplace ni le règlement ni le contrôle de conformité (*keuring*).

> **Langue.** L'application parle néerlandais, français, anglais et russe :
> **⋮ → Язык · Taal · Langue · Language**. Au premier démarrage, elle prend la langue de l'appareil.
> Les dessins eux-mêmes (PDF/DXF) sont toujours en néerlandais, tout comme les noms dans les exemples
> fournis (Keuken, Gelijkvloers…). Les boutons de ce manuel sont nommés comme dans la version française.

<img src="img/fr/17_language.png" width="250" alt="Choix de la langue">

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
- [PRO : l'IA avec un abonnement](#pro--lia-avec-un-abonnement)
- [Référence](#référence)
- [Lexique](#lexique)
- [Questions fréquentes](#questions-fréquentes)

---

## Ce qu'il vous faut

- Un téléphone avec Android 8.0+ **ou** un ordinateur avec Windows 10/11 (64 bits).
- Pour Windows : **Java 17+**, gratuit (voir plus bas où le trouver).
- Internet uniquement pour télécharger l'application et pour les fonctions d'IA (PRO). Tout le reste
  fonctionne hors ligne.
- Pratique : un plan de la maison avec les dimensions des pièces, et une liste de ce qui va où
  (prises, points lumineux, appareils).

---

## Installation

### Android

1. Sur le téléphone, ouvrez la page **Releases** du projet sur GitHub.
2. Téléchargez `SimpleElektroCAD-<version>.apk`. Si vous avez un téléphone récent avec Gemini Nano
   (Pixel 9/10, Galaxy S25/S26 et d'autres), vous pouvez aussi prendre `SimpleElektroCAD-Nano-<version>.apk` :
   l'IA sur le téléphone lui-même (avec [PRO](#pro--lia-avec-un-abonnement)).
3. Ouvrez le fichier téléchargé. Android demande si l'installation depuis cette source est permise —
   autorisez-la.
4. L'icône **Simple ElektroCAD** apparaît parmi vos applications.

### Windows 10/11

1. **Java.** Vous ne savez pas s'il est installé ? Installez-le :
   [Adoptium Temurin JRE 21](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21)
   → choisissez **JRE** et le fichier **.msi** → installez-le comme n'importe quel programme.
2. Depuis la page **Releases**, téléchargez `SimpleElektroCAD-Setup-<version>.exe` (le plus simple) ou
   le `.msi`.
3. Lancez-le. Si Windows affiche la fenêtre bleue SmartScreen : **Informations complémentaires →
   Exécuter quand même** (l'installateur n'est pas signé, c'est normal).
4. S'il ne trouve pas Java, il propose la page de téléchargement. Le menu Démarrer reçoit
   **Simple ElektroCAD** et le lien **Download Java** ; le bureau reçoit un raccourci.

---

## L'écran

<table><tr>
<td width="40%"><img src="img/fr/01_start.png" width="300" alt="Projet vide sur le téléphone"></td>
<td>

Au premier démarrage s'ouvre un projet vide « Mijn woning ».

- **En haut :** le nom du projet, la flèche **↶ Annuler** et **⋮ Menu**.
- **Sous le titre** (onglet Schéma) : **Tableaux**, **Vue d'ensemble**, les pages **‹ 1/3 ›**.
- **Au milieu :** la feuille de dessin. Zoomez et déplacez avec deux doigts.
- **En bas, cinq onglets :**
  - **Schéma** — le schéma unifilaire ;
  - **Plan** — le plan de position ;
  - **Tableau** — l'aspect du tableau vu de face ;
  - **Blocs** — le schéma sous forme de liste, pour le modifier ;
  - **IA** — description, contrôle, calcul. Le point rouge avec un nombre = nombre d'erreurs.

Le projet est enregistré automatiquement — il n'y a pas de bouton « Enregistrer ».

</td></tr></table>

Sous Windows, tout est pareil, simplement plus large ; zoom avec la molette, déplacement en faisant
glisser :

<img src="img/fr/13_windows.png" width="720" alt="Fenêtre du programme sous Windows">

---

## Premier projet, pas à pas

### Étape 1. Ouvrir un exemple

<table><tr>
<td width="33%"><img src="img/fr/02_menu.png" width="250" alt="Menu"></td>
<td width="33%"><img src="img/fr/04_examples.png" width="250" alt="Exemples"></td>
<td>

1. Touchez **⋮** (menu) en haut à droite.
2. Choisissez **Exemples de schémas**.
3. Touchez **Maison avec plan des pièces**.

L'exemple contient déjà un schéma, un étage et un tableau — idéal pour tout essayer.
Rien ne peut mal tourner : chaque action s'annule avec **↶**.

</td></tr></table>

### Étape 2. Propriétés du projet et vos coordonnées

<table><tr>
<td width="33%"><img src="img/fr/03_project.png" width="250" alt="Propriétés du projet"></td>
<td width="33%"><img src="img/fr/03b_project_installer.png" width="250" alt="Coordonnées de l'installateur"></td>
<td>

**Propriétés du projet**. Ces données vont dans le cartouche de chaque feuille et sur la page de titre :

- **Nom** — p. ex. « ALGEMEEN BORD » ;
- **Adresse de l'installation**, **Client** et son adresse ;
- **Numéro du tableau** ;
- **Installateur** : société, adresse, **numéro de TVA**, **téléphone**, e-mail ;
- **Dessiné par** — vos initiales, **Date**.

Plus bas (faites défiler), les données du raccordement : **schéma de liaison à la terre** (en Belgique
généralement TT), **Ra** de la prise de terre, **Ik max** du gestionnaire de réseau. Si vous ne les
connaissez pas, laissez-les telles quelles.

Touchez **Enregistrer**.

</td></tr></table>

### Étape 3. Le schéma

<table><tr>
<td width="33%"><img src="img/fr/05_schema.png" width="250" alt="Schéma"></td>
<td width="33%"><img src="img/fr/06_schema_edit.png" width="250" alt="Modifier un disjoncteur"></td>
<td>

Onglet **Schéma** — schéma unifilaire dans le style EPLAN. Écartez deux doigts pour zoomer.

**Touchez un disjoncteur** — un panneau apparaît en bas :

- **− 20 A +** — courant nominal du disjoncteur ;
- **− 2,5 mm² +** — section du câble ;
- courbe, pôles, longueur du câble ;
- une ligne de valeurs : Ib, Iz, **ΔU** (chute de tension), Ik ;
- **Toutes les propriétés**, **Ajouter**, 🗑 supprimer.

Tout est recalculé immédiatement. Essayez de mettre la section à 1,5 mm² — le disjoncteur devient
rouge (erreur) et le nombre sur l'onglet **IA** augmente. Retour avec **↶**.

**‹ 1/6 ›** — pages ; **Vue d'ensemble** — une vue compacte au lieu de la feuille A3.

</td></tr></table>

### Étape 4. Blocs : ajouter une prise

<table><tr>
<td width="33%"><img src="img/fr/07_blocks.png" width="250" alt="Blocs"></td>
<td>

L'onglet **Blocs** montre le schéma sous forme de liste : alimentation **TELLER** (compteur) →
**différentiel général** → circuits **A Keuken, B Living…** → points **A.1, A.2…** (prises, points
lumineux).

- **+** à droite d'une ligne — ajouter un bloc à l'intérieur. P. ex. **+** sur le circuit « Keuken » →
  prise. L'application ne propose que ce qui y est permis.
- **⋮** — menu du bloc : monter / descendre, dupliquer, renommer, déplacer vers…, supprimer, toutes les
  propriétés.
- **⠿** à gauche — saisissez le bloc et déposez-le ailleurs (autre circuit, autre différentiel).
- Crayon à côté du nom du tableau — renommer le tableau ; **+ Tableau** — ajouter un tableau.

</td></tr></table>

Sous Windows, la même chose dans une fenêtre large :

<img src="img/fr/16_windows_blocks.png" width="720" alt="Blocs sous Windows">

### Étape 5. Le plan de position

<table><tr>
<td width="33%"><img src="img/fr/08_plan.png" width="250" alt="Plan sur le téléphone"></td>
<td>

Onglet **Plan**. Les boutons en haut :

- **Gelijkvloers** — l'étage (menu : nouvel étage, renommer, supprimer) ;
- **+ Pièce** — une nouvelle pièce (nom, largeur, profondeur), ensuite portes et fenêtres dans son menu ;
- **Sélection** — choisir et faire glisser : touchez d'abord une pièce, puis faites-la glisser
  (par un bord ou un coin = changer la taille) ;
- **Placer** — prises, points lumineux, interrupteurs : **chaque toucher = un nouveau point** ;
  prises et interrupteurs se collent d'eux-mêmes au mur ;
- **Mobilier** — armoire, table, baignoire, douche, lavabo (en pointillés, pas dans le schéma).

Avant de placer, choisissez un **circuit** (p. ex. « A Keuken ») — le point y est ajouté. Si vous
choisissez un **groupe (différentiel)**, l'application crée elle-même un nouveau disjoncteur avec le bon
câble.

</td></tr></table>

<img src="img/fr/14_windows_plan.png" width="720" alt="Plan sous Windows">

Regardez la salle de bains : autour de la baignoire et de la douche se trouve une ligne pointillée
**V1 / V2**. Ce sont les volumes de la salle de bains selon le RGIE : une prise ou un interrupteur à
l'intérieur est une erreur.

### Étape 6. La vue du tableau

<table><tr>
<td width="33%"><img src="img/fr/09_board.png" width="250" alt="Tableau"></td>
<td>

Onglet **Tableau** — l'aspect du tableau vu de face : rails DIN, appareils à leur largeur réelle,
étiquettes.

- Le coffret est choisi automatiquement (Hager Volta, Gamma, Vega, Vega D) ; prenez-en un autre avec le
  bouton en haut (**Gamma 2×13**).
- **Touchez un appareil** — déplacez-le à gauche/droite, une rangée plus haut/plus bas, insérez une
  réserve.
- **Auto** — rétablir la disposition automatique.

Les nouveaux circuits du schéma apparaissent d'eux-mêmes dans le tableau.

</td></tr></table>

<img src="img/fr/15_windows_board.png" width="720" alt="Tableau sous Windows">

### Étape 7. Le contrôle RGIE

<table><tr>
<td width="33%"><img src="img/fr/11_ai_errors.png" width="250" alt="Contrôle RGIE"></td>
<td width="33%"><img src="img/fr/12_schema_errors.png" width="250" alt="Erreurs sur le schéma"></td>
<td>

Pour cela, ouvrez l'exemple **Erreurs à contrôler** via ⋮ → Exemples de schémas.

Sur l'onglet **IA**, descendez jusqu'à **Contrôle selon le RGIE** : le nombre d'erreurs et
d'avertissements, et en dessous chaque constat en mots simples. P. ex. « Circuit C : lave-linge —
différentiel 30 mA requis ».

- le lien bleu sous le constat — corriger ce point-là ;
- **Afficher** — aller à cet endroit du schéma (marqué en rouge) ;
- **Tout corriger automatiquement**.

Touchez « Tout corriger automatiquement » et regardez le schéma. Pas bon ? **↶**.

</td></tr></table>

### Étape 8. Schéma à partir d'une description

<table><tr>
<td width="33%"><img src="img/fr/10_ai.png" width="250" alt="Description"></td>
<td>

En haut de l'onglet **IA** se trouve **Description du schéma**. Pas besoin de dessiner, vous pouvez
écrire :

> Cuisine : 6 prises, plaque de cuisson, four, lave-vaisselle ; Salle de bain : 2 points lumineux, 1 prise

et toucher **Appliquer (hors ligne)**. L'application crée elle-même les circuits, disjoncteurs,
différentiels et câbles selon le RGIE. Vous pouvez écrire en français, en néerlandais, en anglais ou en
russe.

- « Garage : +2 prises » — ajouter à l'existant ; « -1 point lumineux » — retirer.
- **Schéma actuel** — votre schéma sous forme de texte ; **Modifier comme texte** — changez-le et
  appliquez à nouveau.
- **Exemple** — remplir un texte d'exemple.
- **Avec Claude** — comprend un texte libre dans chacune des langues de l'application (« deux prises
  doubles près de la fenêtre de la cuisine… »). C'est une fonction [PRO](#pro--lia-avec-un-abonnement).
  Dans la version Nano : **Avec Gemini Nano**, également avec PRO.

Plus bas sur cet onglet : **Schéma du tableau par photo**, **Calcul des circuits**, **Répartition des
phases**, **Tableaux et matériel**.

</td></tr></table>

### Étape 9. Imprimer un PDF

**⋮ → Exporter PDF (EPLAN A3, toutes les feuilles)**. Sur le téléphone s'ouvre « Partager » (mail, Drive,
imprimer), sous Windows la fenêtre « Enregistrer sous ». Le PDF contient le jeu complet :

| | |
|---|---|
| <img src="img/s1_titelblad.jpg" width="340" alt="Page de titre"> | **Page de titre** (*titelblad*) — avant le schéma de chaque tableau et sous-tableau : adresse, client, installateur avec numéro de TVA et contact, données du raccordement, liste des feuilles. |
| <img src="img/s2_eendraadschema.jpg" width="340" alt="Schéma unifilaire"> | **Schéma unifilaire** (*eendraadschema*) — avec repères (-Q0, -FD1, -F1…), câbles et numéros de points. |
| <img src="img/s3_situatieschema.jpg" width="340" alt="Plan de position"> | **Plan de position** (*situatieschema*) — étage avec points, volumes de la salle de bains, tableau « Overzicht punten » et légende. |
| <img src="img/s4_bordaanzicht.jpg" width="340" alt="Vue du tableau"> | **Vue du tableau** (*bordaanzicht*) — face avant du tableau avec occupation et réserves. |
| <img src="img/s6_stuklijst.jpg" width="340" alt="Liste de matériel"> | **Liste de matériel** (*stuklijst*) — appareils, points, mètres de câble, coffret. |
| <img src="img/s5_berekeningen.jpg" width="340" alt="Calculs"> | **Calculs** (*berekeningen*) — par circuit : Ib, In, Iz, ΔU, Zs, Ik. |

En bas de chaque feuille se trouve le cartouche avec vos données (étape 2) et « Blad n / N ».

Également dans le menu : **DXF** (toutes les feuilles pour AutoCAD), **SVG** (feuille actuelle),
**Liste de matériel (CSV)** (pour Excel), **Exporter le projet (JSON)**.

---

## Votre propre projet de zéro

1. **Nouveau projet**.
2. **⋮ → Propriétés du projet** — adresse, client, vos coordonnées (étape 2).
3. **IA → Description du schéma** — listez les pièces et les appareils, **Appliquer (hors ligne)**.
   C'est le chemin le plus rapide vers un premier schéma.
4. **Plan → + Pièce** pour chaque pièce (nom, dimensions), ensuite portes et fenêtres.
5. **Depuis le schéma** — placer les points du schéma ; points supplémentaires avec **Placer**.
6. **Schéma / Blocs** — vérifiez courants nominaux, câbles et longueurs.
7. **IA → Contrôle selon le RGIE** — jusqu'à « Erreurs : 0 ».
8. **Tableau** — vérifiez la disposition et le coffret.
9. **⋮ → Exporter PDF.**

Besoin d'un autre tableau (garage, appartement, sous-tableau à l'étage) ? **Schéma → Tableaux →
Ajouter un tableau…** : un *sous-tableau* est alimenté par un circuit d'un autre tableau, une
*alimentation séparée* a son propre compteur.

---

## PRO : l'IA avec un abonnement

Tout ce que vous avez vu plus haut — schéma, plan, tableau, contrôle RGIE, PDF et DXF — est et reste
**gratuit**. **PRO** ajoute l'IA :

- **Avec Claude** (étape 8) : un schéma à partir d'un texte libre ;
- **Schéma du tableau par photo** : un schéma à partir d'une photo d'un tableau existant ;
- **Analyse du schéma** par l'IA.

L'IA passe par le serveur de Simple ElektroCAD tant que votre abonnement est actif.

| | |
|---|---|
| Prix | **9,99 € HTVA par mois** (vous payez 12,09 € TVAC, TVA 21 %) |
| Paiement | via Mollie : Bancontact, iDEAL, carte ; ensuite automatiquement chaque mois |
| Résiliation | à tout moment dans l'application ; PRO fonctionne jusqu'à la fin du mois payé |

### Démarrer PRO, pas à pas

<table><tr>
<td width="50%"><img src="img/fr/18_pro.png" width="250" alt="PRO : se connecter"></td>
<td width="50%"><img src="img/fr/19_pro_active.png" width="250" alt="PRO actif"></td>
</tr></table>

1. **⋮ → PRO**. La fenêtre montre ce que fait PRO et le prix.
2. Saisissez votre **e-mail** et touchez **Recevoir le code**. Pas besoin de mot de passe.
3. Ouvrez l'e-mail de Simple ElektroCAD, tapez le **code à 6 chiffres** et touchez **Se connecter**.
   (Pas d'e-mail ? Regardez dans les indésirables. **Autre e-mail** vous ramène en arrière.)
4. Touchez **Passer à PRO · € 9,99 HTVA par mois**. Le navigateur ouvre la page de paiement de Mollie.
5. Payez. Vous voyez ensuite la page « Merci » ; revenez à l'application.
6. Touchez **Actualiser le statut**. Il y a maintenant en vert **PRO actif, prochain renouvellement le …**.

Sur l'onglet **IA**, les boutons avec Claude fonctionnent tout de suite. Sans PRO, l'onglet montre le
cadre **IA — dans la version PRO** avec le bouton **En savoir plus sur PRO**, et un bouton Claude ouvre la
fenêtre PRO.

### Utilisation de l'IA

Dans **⋮ → PRO**, vous voyez **IA ce mois-ci : … jetons** : la quantité de texte que l'IA a lue et
écrite pour vous ce mois-ci (un jeton correspond à peu près à une syllabe). Le compteur repart à zéro le
1er du mois. Un schéma à partir d'une description prend en général quelques milliers de jetons.

L'abonnement couvre un usage normal. En cas d'usage exceptionnellement intensif, l'IA peut refuser
jusqu'au 1er du mois suivant ; le reste de l'application continue de fonctionner normalement.

### Résilier et se déconnecter

- **Résilier l'abonnement** → **Oui, résilier**. Mollie ne prélève plus rien ; PRO fonctionne jusqu'à la
  date indiquée dans la fenêtre. Plus tard, vous pouvez de nouveau **Passer à PRO**.
- **Se déconnecter** — déconnecte cet appareil. Votre abonnement continue ; connectez-vous avec le même
  e-mail pour l'utiliser sur un autre appareil (téléphone ou Windows).

### Si quelque chose ne fonctionne pas

| Ce que vous voyez | Que faire |
|---|---|
| « Paiement pas encore confirmé » | Attendez une minute et touchez **Actualiser le statut**. |
| « Le paiement a échoué » | Touchez de nouveau **Passer à PRO** et payez à nouveau. |
| L'IA dit que l'utilisation de ce mois est épuisée | Attendez le 1er du mois. |
| « Reconnectez-vous » | **⋮ → PRO**, demandez un nouveau code. |
| Pas d'internet | L'IA ne fonctionne pas ; tout le reste, si. |

---

## Référence

### Menu ⋮

| Élément | Ce qu'il fait |
|---|---|
| Propriétés du projet | Nom, adresses, client, installateur (adresse, TVA, téléphone, e-mail), numéro du tableau, liaison à la terre, Ra, Ik max, Zs du réseau. |
| Nouveau projet | Projet vide (le précédent revient avec ↶). |
| Exemples de schémas | 4 exemples : immeuble à appartements, maison, schéma avec erreurs, maison avec plan des pièces. Données fictives. |
| Exporter PDF / DXF / SVG | Feuilles de dessin. |
| CSV | Liste de matériel pour Excel. |
| JSON | Sauvegarde et transfert vers un autre appareil. |
| Profil de contrôle | Limites du contrôle (ΔU, prises par circuit, réserves…), préréglages RGIE et Strict. Ne peut que rendre le RGIE plus strict. |
| PRO | Connexion par code e-mail, souscrire ou résilier l'abonnement, statut et jetons d'IA de ce mois. |
| Язык · Taal · Langue · Language | Langue de l'application : Nederlands, Français, English, Русский. |
| Manuel d'utilisation (PDF) | Ouvre ce manuel dans la langue de l'application. |
| Rechercher des mises à jour | Compare avec la dernière version sur GitHub et donne le lien vers le bon fichier (APK ou installateur Windows). Cela se fait aussi tout seul, une fois par jour au démarrage. |

### Ce que l'application contrôle

- Différentiel ≤ 300 mA à l'origine ; 30 mA pour la salle de bains, le lave-linge, le sèche-linge et le
  lave-vaisselle, les volumes et les points extérieurs ; avec Ra 30–100 Ω, 30 mA sur tous les circuits.
- Au maximum 8 prises par circuit ; circuits de prises au moins 2,5 mm² et au plus 20 A.
- La section du câble convient au disjoncteur, compte tenu du mode de pose (tube, groupement,
  température).
- Gros appareils sur leur propre circuit ; borne de recharge sur un différentiel de type A/B.
- Chute de tension ΔU ≤ 3 % pour l'éclairage et 5 % pour le reste.
- Courant de court-circuit suffisant pour faire déclencher le disjoncteur ; pouvoir de coupure
  Icn ≥ Ik max.
- Volumes V1/V2 et zone d'éclaboussures du lavabo ; points extérieurs.
- Charge du raccordement, place et réserves dans le tableau.

### Bon à savoir

- **Icônes** — dans la liste Blocs, dans le menu **+** et lors du placement sur le plan, chaque appareil
  montre son symbole : prise, point lumineux, interrupteurs comme sur le plan de position, appareils avec
  leur icône, disjoncteur et différentiel comme sur le schéma unifilaire.
- **Prise double** = un point : sélectionnez le point sur le plan → **+ prise**.
- **Placement libre** sur le plan — un point pas au mur (p. ex. un point lumineux au milieu de la pièce).
- **À l'extérieur**, vous pouvez aussi placer des points : près de la façade, ils vont sur le mur
  extérieur, plus loin ils sont libres (jardin, terrasse) ; ces circuits doivent être sur 30 mA.
- **Point vers un autre circuit** — sélectionnez le point sur le plan et choisissez un autre circuit dans
  le menu.
- **Va-et-vient et permutateur** sont dans la liste des appareils.
- **Composant de tableau** (contacteur, relais temporisé, parafoudre) — saisissez vous-même la largeur en
  modules.

---

## Lexique

L'application et les dessins utilisent les termes belges en néerlandais. Voici ce qu'ils signifient.

| Terme | Signification |
|---|---|
| **Eendraadschema** | Schéma unifilaire : chaque circuit dessiné avec une seule ligne. Obligatoire pour le contrôle. |
| **Situatieschema** | Plan de position : les pièces avec l'emplacement des points. |
| **AREI / RGIE** | Règlement général sur les installations électriques (Belgique). |
| **Keuring** | Contrôle de conformité de l'installation par un organisme agréé. |
| **Kring** | Circuit : un circuit derrière un disjoncteur, p. ex. toutes les prises de la cuisine. Lettre A, B, C… |
| **Automaat** | Disjoncteur d'un circuit (-F1, -F2…). |
| **Differentieel** | Interrupteur différentiel (-FD1, -FI1…) : 300 mA à l'origine, 30 mA pour les locaux humides. |
| **Hoofdschakelaar** | Interrupteur général (-Q0). |
| **TELLER** | Compteur, le raccordement au réseau. |
| **(Onder)verdeelbord** | Tableau (divisionnaire) de distribution. |
| **Bordaanzicht** | Vue de face du tableau. |
| **Stuklijst** | Liste de matériel. |
| **Punt** | Un point de raccordement : prise, point lumineux, interrupteur. Numéro A.1, A.2… |
| **ΔU** | Chute de tension dans le câble, en %. |
| **Ib / In / Iz** | Courant d'emploi / courant nominal du disjoncteur / courant admissible du câble. |
| **Ik, Zs** | Courant de court-circuit et impédance de boucle — ils déterminent si le disjoncteur déclenche à temps. |
| **TT, Ra** | Schéma de liaison à la terre (en Belgique généralement TT) et résistance de la prise de terre. |
| **BTW** | Numéro de TVA de l'entreprise (BE 0123.456.789). |

---

## Questions fréquentes

**Quelque chose a mal tourné — comment annuler ?** Le bouton **↶** en haut annule les actions une par
une.

**Où le projet est-il enregistré ?** Automatiquement, sur l'appareil. Pour une copie : **⋮ → Exporter le
projet (JSON)** ; ouvrez-la sur un autre appareil avec **Importer un projet (JSON)**.

**Pourquoi la prise de la salle de bains est-elle rouge ?** Elle se trouve dans le volume V1/V2 ou le
circuit n'a pas de différentiel 30 mA. Déplacez le point sur le plan ou touchez « Corriger » sur
l'onglet **IA**.

**Le schéma et le plan sont-ils deux choses séparées ?** Non, un seul modèle : un point sur le plan est
un appareil du schéma. Le bouton **Depuis le schéma** sur le plan place les appareils qui ne sont pas
encore sur le plan.

**Pourquoi y a-t-il moins de feuilles à l'écran que dans le PDF ?** Les pages de titre ne sont que dans
le PDF et le DXF.

**Windows : l'application ne démarre pas.** Java 17+ est nécessaire : le lien **Download Java** dans le
menu Démarrer ou [Adoptium](https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21).

**Faut-il internet ?** Non, sauf pour les fonctions d'IA (PRO). La variante Nano fait tourner l'IA sur le
téléphone lui-même, mais vérifie l'abonnement PRO en ligne.

**Combien coûte PRO et qu'est-ce que j'obtiens ?** 9,99 € HTVA par mois pour les fonctions d'IA. Voir
[PRO](#pro--lia-avec-un-abonnement). Tout le reste est gratuit.

**Est-ce que je reçois une facture ?** Après chaque paiement, Mollie envoie une confirmation à votre
e-mail.

**Puis-je remettre ce PDF lors du contrôle ?** C'est une bonne base, mais l'installateur est responsable
du schéma : vérifiez-le avant de le remettre.

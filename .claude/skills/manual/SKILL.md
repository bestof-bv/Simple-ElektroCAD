---
name: manual
description: Change the user manual of Simple ElektroCAD (docs/manual-nl, -fr, -en, -ru and their PDFs and screenshots). Use when a function changed that the manual describes, or when the user asks for a change in the manual.
---

# User manual

Four languages, one structure. A change goes into **all four** or it is not finished. Rules for the text: "Writing: plain
language" in CLAUDE.md. Look of the sheets: `DESIGN.md` → User manual.

1. **Text.** Write `docs/manual-nl.md` first, then `-fr`, `-en`, `-ru` with the same headings, lists and pictures. Button names come
   from `core/src/main/resources/i18n/texts.tsv`, letter for letter.
2. **Screenshots**, when a screen changed. Per language, into a scratch folder first:
   `./gradlew -q :desktop:test --tests '*ManualShots*' -PmanualShots=<dir> -PmanualLang=<lang>`.
   Copy only the pictures that really changed to `docs/img/<lang>/` (Russian: `docs/img/` itself), with `marks.tsv`. A renumbered list means other
   `mark(n, …)` numbers in `ManualShots.kt`.
3. **PDFs**, all four; the languages can run at the same time:
   `python3 tools/manual/mk.py docs/manual-<lang>.md <tmp>/<lang>.html && node tools/manual/pdf.js <tmp>/<lang>.html $PWD/docs/manual-<lang>.pdf`.
   When a sheet runs over, shorten the text or split the sheet with `<!-- page -->`; do not make the type smaller.
4. **Look at the pages** (`pdftoppm -r 60 -png`), every changed sheet in every language: markers on the right button, nothing cut
   off, pictures in the right language.
5. **Check:** `python3 tools/version.py` and `./gradlew -q :core:test --tests '*ManualTest*'`.
6. **Links** in the manual go to `simple-ecad.hvac-service.be`, never to GitHub.
7. **Commit.** A changed PDF is on the website a minute after the push. Is the function not released yet? Put `[skip ci]` in the
   commit message.

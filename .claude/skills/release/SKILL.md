---
name: release
description: Publish a new version of Simple ElektroCAD (Android, Windows, manuals, website). Use when the user asks for a release or a new version number, e.g. "Run release 1.1.1" or «выпустить версию».
---

# Release

Only when the user asked for this release. A version can be published **once**: releases are immutable.

1. **Number.** Take the user's. None given: propose the next one (`gh api repos/bestof-bv/Simple-ElektroCAD/releases/latest --jq .tag_name`) and ask.
2. **Write it everywhere:** `python3 tools/version.py X.Y.Z`. Run it without a number to check: all lines must be equal.
3. **Menu picture.** It shows the version. For each language (nl, fr, en, ru) take the pictures into a scratch folder and copy
   only `02_menu.png` to `docs/img/<lang>/` (Russian: `docs/img/` itself), unless other screens changed too. Look at the picture: is the number right?
4. **PDFs.** Follow the `manual` skill, steps 3 to 5, for all four languages.
5. **Tests**, all of them, in parallel (see "Build and test" in CLAUDE.md). Nothing red goes out.
6. **Commit and push** on the working branch. Changing `docs/manual-*.pdf` publishes the website at once: put `[skip ci]` in the
   message, the release publishes the site again by itself.
7. **Start:** `gh api -X POST repos/bestof-bv/Simple-ElektroCAD/actions/workflows/release.yml/dispatches -f ref=<branch> -f 'inputs[version]=X.Y.Z'`.
   It takes several minutes. When it fails before publishing, fix the cause and run it again with the same number.
8. **Check what visitors get:** the release has 8 files (2 APK, EXE, MSI, 4 PDF); the download buttons on
   `https://simple-ecad.hvac-service.be/`, `/fr/` and `/en/` point at the new files and answer 200;
   `manual/manual-<lang>.pdf` on the site is identical to the one in `docs/`. The workflow `Website` runs after the release: wait for it.
9. **Tell the user** in their language what is new and give the website link, never a GitHub page.

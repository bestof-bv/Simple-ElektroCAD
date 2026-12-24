"""The version number in the manuals and in the pictures of the app.

python3 tools/version.py            shows where which version stands; exit code 1 when they differ
python3 tools/version.py 1.1.1      writes the new number everywhere

The apps themselves get their number from the release workflow. After a change, retake the menu picture and
build the four PDFs: see .claude/skills/release/SKILL.md.
"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TESTS = "desktop/src/test/kotlin/com/simpleelektrocad/app/"
KOTLIN = r'(override val version = ")(\d+\.\d+\.\d+)(")'
MANUAL = r"(?m)(^\*(?:Versie|Version|Версия) )(\d+\.\d+\.\d+)( )"
PLACES = {f"docs/manual-{l}.md": MANUAL for l in ("nl", "fr", "en", "ru")} | {TESTS + f: KOTLIN for f in ("ManualShots.kt", "PromoVideo.kt")}

new = sys.argv[1] if len(sys.argv) > 1 else None
if new and not re.fullmatch(r"\d+\.\d+\.\d+", new):
    sys.exit("version must look like 1.1.1")
found = {}
for name, pattern in PLACES.items():
    path = ROOT / name
    text = path.read_text(encoding="utf-8")
    hits = re.findall(pattern, text)
    if len(hits) != 1:
        sys.exit(f"{name}: expected one version, found {len(hits)}")
    found[name] = new or hits[0][1]
    if new:
        path.write_text(re.sub(pattern, rf"\g<1>{new}\g<3>", text), encoding="utf-8")
for name, version in found.items():
    print(version, name)
sys.exit(len(set(found.values())) > 1)

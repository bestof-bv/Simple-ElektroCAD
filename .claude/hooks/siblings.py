"""After a git commit: were files that belong together changed together? Only a reminder, it blocks nothing.

Reads the PostToolUse event of the Bash tool on stdin, looks at the last commit and tells Claude what is missing.
"""
import json, re, subprocess, sys, time

LANGS = ("nl", "fr", "en", "ru")
THEME = "app/src/main/java/com/simpleelektrocad/app/ui/Theme.kt"
TOKENS = {"DESIGN.md", "site/css/tokens.css", THEME}
GROUPS = [
    ("the manual texts", {f"docs/manual-{l}.md" for l in LANGS}),
    ("the manual PDFs", {f"docs/manual-{l}.pdf" for l in LANGS}),
    ("the website pages", {"site/index.html", "site/fr/index.html", "site/en/index.html"}),
    ("the app icons", {"app/src/main/res/drawable/ic_launcher.xml", "desktop/installer/app.ico",
                       "desktop/src/main/resources/icon.png", "site/img/icon-512.png"}),
]

def git(*args):
    return subprocess.run(["git", *args], capture_output=True, text=True, timeout=8).stdout

def missing(changed, colours):
    """changed: files of the commit; colours: the files among TOKENS in which a colour value changed."""
    out = []
    for name, files in GROUPS:
        left = files - changed
        if left and left != files:
            out.append(f"{name}: not in this commit: {', '.join(sorted(left))}")
    for l in LANGS:
        if f"docs/manual-{l}.md" in changed and f"docs/manual-{l}.pdf" not in changed:
            out.append(f"docs/manual-{l}.md changed, but its PDF was not built again")
    if colours and TOKENS - colours:
        out.append(f"the design tokens: a colour changed in {', '.join(sorted(colours))}, not in {', '.join(sorted(TOKENS - colours))}")
    return out

def main():
    event = json.load(sys.stdin)
    if not re.search(r"\bgit\b[^\n;|&]*\bcommit\b", event.get("tool_input", {}).get("command", "")):
        return
    if time.time() - int(git("log", "-1", "--format=%ct") or 0) > 300:
        return  # nothing was committed just now
    changed = set(git("show", "--name-only", "--format=", "HEAD").split("\n")) - {""}
    colours = {f for f in TOKENS & changed
               if re.search(r"(?m)^[+-](?![+-]).*(#[0-9a-fA-F]{6}\b|0x[0-9a-fA-F]{8})", git("show", "--format=", "HEAD", "--", f))}
    todo = missing(changed, colours)
    if todo:
        text = "Files that belong together (CLAUDE.md). Check whether these need the same change:\n- " + "\n- ".join(todo)
        print(json.dumps({"hookSpecificOutput": {"hookEventName": "PostToolUse", "additionalContext": text}}))

if __name__ == "__main__":
    try:
        main()
    except Exception as e:  # a reminder must never get in the way of the work
        print(e, file=sys.stderr)

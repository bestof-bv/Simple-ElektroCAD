"""Write direct download links of the latest release into the website, at deploy time (pages.yml).

python3 tools/site_links.py release.json site/index.html
release.json is the answer of GET /repos/{owner}/{repo}/releases/latest. A button whose file is not in
the release keeps its link to the release page.
"""
import json, re, sys

rel = json.load(open(sys.argv[1], encoding="utf-8"))
page = sys.argv[2]
assets = {a["name"]: a["browser_download_url"] for a in rel.get("assets", [])}

def find(test):
    return next((url for name, url in assets.items() if test(name)), None)

links = {
    "hero-apk": find(lambda n: n.endswith(".apk") and "nano" not in n.lower()),
    "dl-apk": find(lambda n: n.endswith(".apk") and "nano" not in n.lower()),
    "dl-nano": find(lambda n: n.endswith(".apk") and "nano" in n.lower()),
    "dl-exe": find(lambda n: n.endswith(".exe")),
    "dl-msi": find(lambda n: n.endswith(".msi")),
    "hero-win": "#download",
}
html = open(page, encoding="utf-8").read()
for el, url in links.items():
    if not url:
        continue
    html, n = re.subn(r'(id="%s"[^>]*?href=")[^"]*(")' % re.escape(el), r"\g<1>%s\g<2>" % url, html)
    if n != 1:
        sys.exit(f"{el}: expected one link, found {n}")
    print(f"{el} -> {url}")
open(page, "w", encoding="utf-8").write(html)

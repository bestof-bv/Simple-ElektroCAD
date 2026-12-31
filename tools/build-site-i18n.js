#!/usr/bin/env node
// Generates the static language pages site/fr/index.html and site/en/index.html
// from site/index.html (Dutch, the source) + tools/site-i18n/translations.json,
// and writes site/sitemap.xml. Run:  node tools/build-site-i18n.js
const fs = require("fs"), path = require("path");
const root = path.join(__dirname, "..");
const src = fs.readFileSync(path.join(root, "site/index.html"), "utf8");
const T = JSON.parse(fs.readFileSync(path.join(__dirname, "site-i18n/translations.json"), "utf8"));
const D = "https://simple-ecad.hvac-service.be/";
const NL = {
  title: "Eendraadschema maken – AREI-controle | Simple ElektroCAD",
  desc: "Teken het eendraadschema, situatieschema en bord van een woning en laat de app alles controleren volgens het AREI. Gratis voor Android en Windows.",
  ld: "Gratis app om het eendraadschema, situatieschema en bord van een woning te tekenen en automatisch te controleren volgens het AREI (België). Afdrukken als A3-bladen in PDF of DXF.",
  kw: "eendraadschema, AREI, situatieschema, elektrisch schema woning, bordaanzicht, stuklijst, keuring",
};
const once = (s, a, b) => {
  const n = s.split(a).length - 1;
  if (n < 1) throw new Error("not found: " + a.slice(0, 60));
  return s.split(a).join(b);
};
const esc = s => s.replace(/&/g, "&amp;").replace(/"/g, "&quot;").replace(/</g, "&lt;");
const escText = s => s.replace(/&/g, "&amp;").replace(/</g, "&lt;");

for (const l of ["fr", "en"]) {
  const t = T[l], url = D + l + "/";
  let h = src;
  h = once(h, '<html lang="nl">', `<html lang="${l}">`);
  h = once(h, `<title>${NL.title}</title>`, `<title>${escText(t.metaTitle)}</title>`);
  h = once(h, NL.desc, esc(t.metaDesc));
  h = once(h, `content="${NL.title}"`, `content="${esc(t.metaTitle)}"`);
  h = once(h, NL.ld, t.ldDesc.replace(/"/g, '\\"'));
  h = once(h, NL.kw, t.keywords);
  h = once(h, '"inLanguage":["nl","fr","en","ru"]', `"inLanguage":"${l}"`);
  h = once(h, `<link rel="canonical" href="${D}">`, `<link rel="canonical" href="${url}">`);
  h = once(h, `<meta property="og:url" content="${D}">`, `<meta property="og:url" content="${url}"><meta property="og:locale" content="${t.locale}">`);
  h = once(h, `"url":"${D}"`, `"url":"${url}"`);
  // visible text
  h = h.replace(/(<(\w+)\b[^>]*\sdata-i="(\w+)"[^>]*>)([\s\S]*?)(<\/\2>)/g, (m, open, tag, key, body, close) => {
    if (t[key] === undefined) throw new Error("missing translation: " + key);
    if (/</.test(body)) throw new Error("markup inside data-i=" + key);
    return open + escText(t[key]) + close;
  });
  h = h.replace(/(<img\b[^>]*?)\salt="[^"]*"([^>]*\sdata-ia="(\w+)")/g, (m, a, b, key) => {
    if (t[key] === undefined) throw new Error("missing alt: " + key);
    return `${a} alt="${esc(t[key])}"${b}`;
  });
  h = h.replace(/(<img\b[^>]*?)(\sdata-ia="(\w+)")([^>]*?)\salt="[^"]*"/g, (m, a, b, key, c) => `${a}${b}${c} alt="${esc(t[key])}"`);
  if (l === "fr") h = once(h, "<b>AREI</b>", "<b>RGIE</b>");
  // language switcher: mark current page
  h = once(h, ' aria-current="page">NL</a>', ">NL</a>");
  h = once(h, `lang="${l}">${l.toUpperCase()}</a>`, `lang="${l}" aria-current="page">${l.toUpperCase()}</a>`);
  // relative assets (pages live one folder deeper)
  h = h.replace(/(\s(?:src|href))="(img|css|manual)\//g, '$1="../$2/');
  // version line in the script
  h = once(h, 'const VER = "Versie {0} · gratis · Nederlands, Français, English, Русский";', `const VER = ${JSON.stringify(t.verOf)};`);
  fs.mkdirSync(path.join(root, "site", l), { recursive: true });
  fs.writeFileSync(path.join(root, "site", l, "index.html"), h);
  console.log("wrote site/" + l + "/index.html");
}

const alt = [["nl", D], ["fr", D + "fr/"], ["en", D + "en/"], ["x-default", D]]
  .map(([h, u]) => `    <xhtml:link rel="alternate" hreflang="${h}" href="${u}"/>`).join("\n");
const urls = [D, D + "fr/", D + "en/"].map((u, i) =>
  `  <url>\n    <loc>${u}</loc>\n${alt}\n    <changefreq>monthly</changefreq>\n    <priority>${i ? "0.9" : "1.0"}</priority>\n  </url>`).join("\n");
fs.writeFileSync(path.join(root, "site/sitemap.xml"),
  `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:xhtml="http://www.w3.org/1999/xhtml">\n${urls}\n</urlset>\n`);
console.log("wrote site/sitemap.xml");

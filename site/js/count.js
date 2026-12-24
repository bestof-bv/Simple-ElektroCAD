// Counts opened pages and clicks on the download buttons: language of the page and the site the visitor came from.
// The buttons stay direct links; if counting fails, the download goes on.
// Cookie "stat", only after the visitor's choice, 180 days: "no", or two dates (agreed on, last visit). It tells a
// returning visitor from a new one; there is no visitor id and the dates never leave the device.
{
  const URL_ = "https://hklbielhfukntjiktajw.supabase.co/functions/v1/count";
  const FILE = { "hero-apk": "apk", "dl-apk": "apk", "dl-nano": "nano", "dl-exe": "exe", "dl-msi": "msi" };

  // ?utm_source=… of a campaign link, ?bron=… carried over from another language page, else the referring site
  const query = new URLSearchParams(location.search);
  let from = "";
  try { from = new URL(document.referrer).hostname; } catch { /* opened directly */ }
  if (from === location.hostname) from = "";
  const source = query.get("utm_source") || query.get("bron") || from || "direct";

  if (source !== "direct") {
    for (const a of document.querySelectorAll(".lang a")) {
      const u = new URL(a.href); u.searchParams.set("bron", source.slice(0, 80)); a.href = u.href;
    }
  }

  const lang = document.documentElement.lang;
  const send = what => {
    if (!navigator.webdriver) navigator.sendBeacon?.(URL_, JSON.stringify({ ...what, lang, source: source.slice(0, 80) }));
  };
  const count = e => {
    if (e.type !== "auxclick" || e.button === 1) send({ file: FILE[e.currentTarget.id] });
  };
  for (const id in FILE) {
    const a = document.getElementById(id);
    a?.addEventListener("click", count);
    a?.addEventListener("auxclick", count);
  }

  // --- visits ---
  const DAYS = 180, today = new Date().toISOString().slice(0, 10);
  const read = () => document.cookie.match(/(?:^|; )stat=([^;]*)/)?.[1] ?? "";
  const write = (value, days) => {
    document.cookie = `stat=${value}; Max-Age=${days * 86400}; Path=/; SameSite=Lax${location.protocol === "https:" ? "; Secure" : ""}`;
  };
  const visit = () => {
    const [agreed, last] = read().split("/");
    if (!last) return send({ visit: "view" });
    send({ visit: last < today ? "back" : "view" });
    const left = DAYS - Math.round((Date.parse(today) - Date.parse(agreed)) / 864e5);
    write(`${agreed}/${today}`, Math.max(left, 0)); // the choice ends 180 days after it was made
  };
  if (document.prerendering) document.addEventListener("prerenderingchange", visit, { once: true });
  else visit();

  // --- the question: both answers weigh the same, the page stays usable without one ---
  const T = {
    nl: ["Mogen we een cookie plaatsen?", "Zo zien we of je hier al eerder was. De cookie bewaart alleen twee datums: je akkoord en je laatste bezoek. Na 180 dagen verdwijnt hij.", "Weigeren", "Toestaan"],
    fr: ["Pouvons-nous placer un cookie ?", "Nous voyons ainsi si vous êtes déjà venu. Le cookie garde seulement deux dates : votre accord et votre dernière visite. Il disparaît après 180 jours.", "Refuser", "Autoriser"],
    en: ["May we place a cookie?", "It shows us whether you have been here before. The cookie only keeps two dates: when you agreed and your last visit. It disappears after 180 days.", "Refuse", "Allow"],
  }[lang];
  const ask = focus => {
    document.querySelector(".cookie")?.remove();
    const box = document.createElement("section");
    box.className = "cookie"; box.setAttribute("aria-label", "Cookie");
    const text = document.createElement("p"), title = document.createElement("b");
    title.textContent = T[0]; text.append(title, " " + T[1]);
    const buttons = [T[2], T[3]].map((label, yes) => {
      const b = document.createElement("button"); b.type = "button"; b.textContent = label;
      b.addEventListener("click", () => {
        const had = read().includes("/");
        if (!yes) write("no", DAYS);
        else if (!had) { write(`${today}/${today}`, DAYS); send({ visit: "new" }); }
        box.remove();
      });
      return b;
    });
    box.append(text, ...buttons); document.body.append(box);
    if (focus) buttons[0].focus();
  };
  if (!read()) ask(false);
  document.getElementById("cookie-choice")?.addEventListener("click", () => ask(true));
}

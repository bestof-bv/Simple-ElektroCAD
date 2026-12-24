// Counts clicks on the download buttons: file, language of the page and the site the visitor came from.
// No cookies, nothing stored on the device. The buttons stay direct links; if counting fails, the download goes on.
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

  const count = e => {
    if (navigator.webdriver || e.type === "auxclick" && e.button !== 1) return;
    const file = FILE[e.currentTarget.id];
    navigator.sendBeacon?.(URL_, JSON.stringify({ file, lang: document.documentElement.lang, source: source.slice(0, 80) }));
  };
  for (const id in FILE) {
    const a = document.getElementById(id);
    a?.addEventListener("click", count);
    a?.addEventListener("auxclick", count);
  }
}

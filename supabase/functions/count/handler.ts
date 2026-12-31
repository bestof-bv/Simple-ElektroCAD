// Counters of the website (site/js/count.js sends one beacon per opened page and per click on a download button).
// Stores only day, file or kind of visit, page language and the host the visitor came from: never an IP address or user agent.

export interface Deps { env: (name: string) => string | undefined; fetch: typeof fetch }

const SITES = ["https://simple-ecad.hvac-service.be", "https://bestof-bv.github.io"];
const FILES = ["apk", "nano", "exe", "msi"];
const VISITS = ["view", "back", "new"];
const LANGS = ["nl", "fr", "en"];

/** Host name without "www.", or "other" when it is not one. Paths and queries never arrive in the table. */
export function sourceOf(v: unknown): string {
  const s = String(v ?? "").trim().toLowerCase().replace(/^www\./, "");
  if (s === "" || s === "direct") return "direct";
  return /^[a-z0-9]([a-z0-9.-]{0,78}[a-z0-9])?$/.test(s) ? s : "other";
}

export async function handle(req: Request, d: Deps): Promise<Response> {
  if (req.method !== "POST") return new Response(null, { status: 405 });
  if (!SITES.includes(req.headers.get("origin") ?? "")) return new Response(null, { status: 403 });
  const text = await req.text();
  if (text.length > 500) return new Response(null, { status: 413 });
  let b: any;
  try { b = JSON.parse(text); } catch { return new Response(null, { status: 400 }); }
  if (!LANGS.includes(b?.lang)) return new Response(null, { status: 400 });
  const common = { p_lang: b.lang, p_source: sourceOf(b.source) };
  const [rpc, args] = FILES.includes(b.file) ? ["count_download", { p_file: b.file, ...common }]
    : VISITS.includes(b.visit) ? ["count_visit", { p_visit: b.visit, ...common }] : [];
  if (!rpc) return new Response(null, { status: 400 });

  const key = d.env("SUPABASE_SERVICE_ROLE_KEY")!;
  const r = await d.fetch(`${d.env("SUPABASE_URL")}/rest/v1/rpc/${rpc}`, {
    method: "POST",
    headers: { apikey: key, authorization: `Bearer ${key}`, "content-type": "application/json" },
    body: JSON.stringify(args),
  });
  if (!r.ok) console.error(rpc, r.status, await r.text());
  return new Response(null, { status: r.ok ? 204 : 502 });
}

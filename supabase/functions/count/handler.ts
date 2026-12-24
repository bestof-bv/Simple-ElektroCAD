// Download counter of the website (site/js/count.js sends one beacon per click on a download button).
// Stores only day, file, page language and the host the visitor came from: never an IP address or user agent.

export interface Deps { env: (name: string) => string | undefined; fetch: typeof fetch }

const SITES = ["https://simple-ecad.hvac-service.be", "https://bestof-bv.github.io"];
const FILES = ["apk", "nano", "exe", "msi"];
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
  if (!FILES.includes(b?.file) || !LANGS.includes(b?.lang)) return new Response(null, { status: 400 });

  const key = d.env("SUPABASE_SERVICE_ROLE_KEY")!;
  const r = await d.fetch(`${d.env("SUPABASE_URL")}/rest/v1/rpc/count_download`, {
    method: "POST",
    headers: { apikey: key, authorization: `Bearer ${key}`, "content-type": "application/json" },
    body: JSON.stringify({ p_file: b.file, p_lang: b.lang, p_source: sourceOf(b.source) }),
  });
  if (!r.ok) console.error("count_download", r.status, await r.text());
  return new Response(null, { status: r.ok ? 204 : 502 });
}

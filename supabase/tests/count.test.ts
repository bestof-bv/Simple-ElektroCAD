// Tests for the "count" edge function (download and visit counters of the website).
// Run: node --experimental-transform-types --test supabase/tests/count.test.ts
import { test } from "node:test";
import assert from "node:assert/strict";
import { handle, sourceOf } from "../functions/count/handler.ts";

const SITE = "https://simple-ecad.hvac-service.be";

async function send(body: unknown, origin: string | null = SITE, method = "POST", dbStatus = 204) {
  const calls: any[] = [];
  const res = await handle(
    new Request("https://ref.supabase.co/functions/v1/count", {
      method, headers: { ...(origin ? { origin } : {}), "x-forwarded-for": "10.1.2.3" },
      body: method === "POST" ? (typeof body === "string" ? body : JSON.stringify(body)) : undefined,
    }),
    {
      env: (n) => ({ SUPABASE_URL: "https://ref.supabase.co", SUPABASE_SERVICE_ROLE_KEY: "service" })[n],
      fetch: (async (url: any, init: any) => { calls.push({ url: String(url), init }); return new Response(null, { status: dbStatus }); }) as typeof fetch,
    },
  );
  return { status: res.status, calls };
}

test("a click is counted with file, language and source only", async () => {
  const { status, calls } = await send({ file: "apk", lang: "nl", source: "www.google.com" });
  assert.equal(status, 204);
  assert.equal(calls[0].url, "https://ref.supabase.co/rest/v1/rpc/count_download");
  assert.deepEqual(JSON.parse(calls[0].init.body), { p_file: "apk", p_lang: "nl", p_source: "google.com" });
  assert.ok(!JSON.stringify(calls).includes("10.1.2.3"), "no IP address goes to the database");
});

test("an opened page is counted, with the kind of visit", async () => {
  for (const visit of ["view", "back", "new"]) {
    const { status, calls } = await send({ visit, lang: "fr", source: "instagram" });
    assert.equal(status, 204);
    assert.equal(calls[0].url, "https://ref.supabase.co/rest/v1/rpc/count_visit");
    assert.deepEqual(JSON.parse(calls[0].init.body), { p_visit: visit, p_lang: "fr", p_source: "instagram" });
  }
  assert.equal((await send({ visit: "all", lang: "nl" })).status, 400);
});

test("other sites, unknown values and broken bodies are refused", async () => {
  const good = { file: "exe", lang: "fr", source: "direct" };
  for (const [r, want] of [
    [await send(good, "https://evil.example"), 403], [await send(good, null), 403], [await send(good, SITE, "GET"), 405],
    [await send({ ...good, file: "zip" }), 400], [await send({ ...good, lang: "de" }), 400],
    [await send("{"), 400], [await send("null"), 400], [await send({ ...good, source: "a".repeat(600) }), 413],
  ] as const) {
    assert.equal(r.status, want); assert.equal(r.calls.length, 0);
  }
});

test("a database error is reported", async () => {
  assert.equal((await send({ file: "msi", lang: "en" }, SITE, "POST", 500)).status, 502);
});

test("the source is a host name, never an address with a path", () => {
  assert.equal(sourceOf("WWW.Facebook.com"), "facebook.com");
  assert.equal(sourceOf(""), "direct"); assert.equal(sourceOf(undefined), "direct");
  assert.equal(sourceOf("google.com/search?q=naam"), "other"); assert.equal(sourceOf("<b>"), "other");
});

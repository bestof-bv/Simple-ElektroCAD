// Tests for the "pro" edge function against an in-memory Supabase, Mollie and Anthropic.
// Run: node --experimental-transform-types --test supabase/tests/pro.test.ts
import { test } from "node:test";
import assert from "node:assert/strict";
import { addInterval, aiCost, handle, settings, type Deps } from "../functions/pro/handler.ts";

const BASE = "https://ref.supabase.co/functions/v1/pro";

function world(extraEnv: Record<string, string> = {}) {
  const users: Record<string, { id: string; email: string }> = { "tok-anna": { id: "u-anna", email: "anna@example.com" } };
  const tables: Record<string, any[]> = { subscriptions: [], mollie_payments: [], ai_usage: [] };
  const mollie = { customers: [] as any[], payments: {} as Record<string, any>, subscriptions: [] as any[], deleted: [] as string[], patched: [] as any[] };
  const anthropic: any[] = [];
  let clock = new Date("2026-12-21T10:00:00Z");
  const keyOf: Record<string, string> = { subscriptions: "user_id", mollie_payments: "id" };

  const fake: typeof fetch = async (input: any, init: any = {}) => {
    const url = new URL(String(input));
    const method = init.method ?? "GET";
    const body = init.body ? JSON.parse(init.body) : undefined;
    const ok = (b: unknown, status = 200) => new Response(b === undefined ? "" : JSON.stringify(b), { status });
    const h = new Headers(init.headers);
    if (url.host === "ref.supabase.co") {
      if (url.pathname === "/auth/v1/user") {
        const u = users[(h.get("authorization") ?? "").replace("Bearer ", "")];
        return u ? ok(u) : ok({ msg: "bad jwt" }, 401);
      }
      assert.equal(h.get("apikey"), "service", "database calls use the service key");
      const m = url.pathname.match(/^\/rest\/v1\/(rpc\/)?(\w+)$/)!;
      if (m[1]) {
        if (m[2] === "bump_ai_usage") {
          let row = tables.ai_usage.find((r) => r.user_id === body.p_user);
          if (!row) tables.ai_usage.push(row = { user_id: body.p_user, day: clock.toISOString().slice(0, 10), requests: 0, input_tokens: 0, output_tokens: 0, cost: 0 });
          row.requests++;
          return ok(row.requests);
        }
        if (m[2] === "ai_month_cost") return ok(tables.ai_usage.filter((r) => r.user_id === body.p_user).reduce((a, r) => a + r.cost, 0));
        assert.equal(m[2], "add_ai_usage");
        const row = tables.ai_usage.find((r) => r.user_id === body.p_user)!;
        row.input_tokens += body.p_in; row.output_tokens += body.p_out; row.cost += body.p_cost;
        return ok(undefined, 204);
      }
      const t = tables[m[2]];
      if (method === "GET") {
        const filters = [...url.searchParams].filter(([k]) => !["select", "order", "limit"].includes(k));
        return ok(t.filter((r) => filters.every(([k, v]) => v.startsWith("gte.") ? String(r[k]) >= v.slice(4) : String(r[k]) === v.replace(/^eq\./, ""))));
      }
      const k = keyOf[m[2]];
      const i = t.findIndex((r) => r[k] === body[k]);
      if (i >= 0) t[i] = { ...t[i], ...body }; else t.push({ processed: false, ...body });
      return ok(undefined, 201);
    }
    if (url.host === "api.mollie.com") {
      assert.equal(h.get("authorization"), "Bearer live_mollie");
      const p = url.pathname.replace("/v2", "");
      if (p === "/customers" && method === "POST") {
        const c = { id: `cst_${mollie.customers.length + 1}`, ...body };
        mollie.customers.push(c);
        return ok(c, 201);
      }
      if (p === "/payments" && method === "POST") {
        const id = `tr_${Object.keys(mollie.payments).length + 1}`;
        mollie.payments[id] = { id, status: "open", ...body, _links: { checkout: { href: `https://pay.mollie.com/${id}` } } };
        return ok(mollie.payments[id], 201);
      }
      if (p.startsWith("/payments/")) return ok(mollie.payments[p.split("/")[2]]);
      const sm = p.match(/^\/customers\/(\w+)\/subscriptions(?:\/(\w+))?$/);
      if (sm && method === "POST") {
        const s = { id: `sub_${mollie.subscriptions.length + 1}`, customerId: sm[1], ...body };
        mollie.subscriptions.push(s);
        return ok(s, 201);
      }
      if (sm && method === "DELETE") { mollie.deleted.push(sm[2]); return ok({}, 200); }
      if (sm && method === "PATCH") { mollie.patched.push([sm[2], body]); return ok({}, 200); }
    }
    if (url.host === "api.anthropic.com") {
      assert.equal(h.get("x-api-key"), "sk-service");
      anthropic.push(body);
      return ok({ id: "msg_1", type: "message", model: body.model, content: [{ type: "text", text: "ok" }], usage: { input_tokens: 10, output_tokens: 5 } });
    }
    throw new Error(`unexpected ${method} ${url}`);
  };

  const env: Record<string, string> = {
    SUPABASE_URL: "https://ref.supabase.co", SUPABASE_SERVICE_ROLE_KEY: "service", MOLLIE_API_KEY: "live_mollie",
    ANTHROPIC_API_KEY: "sk-service", AI_DAILY_LIMIT: "2", ...extraEnv,
  };
  const deps: Deps = { env: (n) => env[n], fetch: fake, now: () => clock };
  // the edge runtime hands the function an internal URL, not the public one
  const call = (path: string, init: RequestInit = {}) => handle(new Request(`http://localhost:9000/pro${path}`, init), deps);
  const pay = (id: string, extra: Record<string, unknown> = {}) => {
    Object.assign(mollie.payments[id], { status: "paid", paidAt: clock.toISOString() }, extra);
    return call("/webhook", { method: "POST", body: `id=${id}`, headers: { "content-type": "application/x-www-form-urlencoded" } });
  };
  return { tables, mollie, anthropic, call, pay, setClock: (d: string) => { clock = new Date(d); } };
}

const auth = { authorization: "Bearer tok-anna" };
const aiCall = (w: ReturnType<typeof world>) => w.call("/ai/v1/messages", {
  method: "POST", headers: { "x-api-key": "tok-anna", "anthropic-version": "2023-06-01" },
  body: JSON.stringify({ model: "something-else", max_tokens: 999999, messages: [{ role: "user", content: "hi" }] }),
});

test("intervals", () => {
  assert.equal(addInterval(new Date("2026-01-31T00:00:00Z"), "1 month").toISOString().slice(0, 10), "2026-03-03");
  assert.equal(addInterval(new Date("2026-12-21T00:00:00Z"), "12 months").toISOString().slice(0, 10), "2027-12-21");
  assert.equal(addInterval(new Date("2026-12-21T00:00:00Z"), "14 days").toISOString().slice(0, 10), "2027-01-04");
});

test("status without and with sign-in", async () => {
  const w = world();
  assert.deepEqual(await (await w.call("/status")).json(), {
    signedIn: false, active: false, price: "12.09", priceExcl: "9.99", vatRate: 21, currency: "EUR", interval: "1 month",
  });
  const s = await (await w.call("/status", { headers: auth })).json();
  assert.equal(s.signedIn, true); assert.equal(s.email, "anna@example.com"); assert.equal(s.active, false);
});

test("AI is refused without PRO and without sign-in", async () => {
  const w = world();
  assert.equal((await w.call("/ai/v1/messages", { method: "POST", body: "{}" })).status, 401);
  const r = await aiCall(w);
  assert.equal(r.status, 403);
  assert.equal((await r.json()).error.type, "permission_error");
  assert.equal(w.anthropic.length, 0);
});

test("checkout, first payment, subscription, AI, renewal, cancel", async () => {
  const w = world();
  const c = await (await w.call("/checkout", { method: "POST", headers: auth })).json();
  assert.equal(c.url, "https://pay.mollie.com/tr_1");
  const first = w.mollie.payments.tr_1;
  assert.equal(first.sequenceType, "first");
  assert.equal(first.customerId, "cst_1");
  assert.equal(first.webhookUrl, `${BASE}/webhook`);
  assert.deepEqual(first.amount, { currency: "EUR", value: "12.09" }); // 9.99 + 21% BTW

  // webhook while still open changes nothing
  await w.call("/webhook", { method: "POST", body: "id=tr_1" });
  assert.equal(w.tables.subscriptions[0].status, "pending");

  assert.equal((await w.pay("tr_1")).status, 200);
  const sub = w.tables.subscriptions[0];
  assert.equal(sub.status, "active");
  assert.equal(sub.mollie_subscription_id, "sub_1");
  assert.equal(w.mollie.subscriptions[0].startDate, "2027-01-21");
  assert.equal(sub.current_period_end, "2027-01-21T10:00:00.000Z"); // one month; 3 grace days on top when checking

  // a repeated webhook does not extend again
  await w.pay("tr_1");
  assert.equal(w.tables.subscriptions[0].current_period_end, "2027-01-21T10:00:00.000Z");
  assert.equal(w.mollie.subscriptions.length, 1);

  const st = await (await w.call("/status", { headers: auth })).json();
  assert.equal(st.active, true); assert.equal(st.renews, true);

  // AI goes through with the service key, model and max_tokens are clamped
  const r = await aiCall(w);
  assert.equal(r.status, 200);
  assert.equal(w.anthropic[0].model, "claude-opus-5-5");
  assert.equal(w.anthropic[0].max_tokens, 16000);
  assert.equal(w.tables.ai_usage[0].input_tokens, 10);
  assert.equal(w.tables.ai_usage[0].cost, (10 * 4 + 5 * 20) / 1e6);
  await aiCall(w);
  assert.equal((await aiCall(w)).status, 429, "daily limit of 2");

  // Mollie charges the next month: a recurring payment of the subscription
  w.setClock("2027-01-21T06:00:00Z");
  w.mollie.payments.tr_9 = { id: "tr_9", customerId: "cst_1", subscriptionId: "sub_1", sequenceType: "recurring", amount: { value: "12.09" } };
  await w.pay("tr_9");
  assert.equal(w.tables.subscriptions[0].current_period_end, "2027-02-21T10:00:00.000Z");

  // cancel: Mollie subscription deleted, access stays until the end of the period
  const cancel = await (await w.call("/cancel", { method: "POST", headers: auth })).json();
  assert.equal(cancel.until, "2027-02-21T10:00:00.000Z");
  assert.deepEqual(w.mollie.deleted, ["sub_1"]);
  const after = await (await w.call("/status", { headers: auth })).json();
  assert.equal(after.active, true); assert.equal(after.renews, false);

  // after the period AI stops
  w.setClock("2027-02-25T00:00:00Z");
  assert.equal((await aiCall(w)).status, 403);
});

test("a failed recurring payment marks past_due; access ends with the period", async () => {
  const w = world();
  await w.call("/checkout", { method: "POST", headers: auth });
  await w.pay("tr_1");
  w.mollie.payments.tr_5 = { id: "tr_5", customerId: "cst_1", subscriptionId: "sub_1", sequenceType: "recurring", status: "failed", amount: { value: "12.09" } };
  await w.call("/webhook", { method: "POST", body: "id=tr_5" });
  assert.equal(w.tables.subscriptions[0].status, "past_due");
  assert.equal(w.tables.subscriptions[0].current_period_end, "2027-01-21T10:00:00.000Z");
});

test("a forged webhook id for an unknown payment is ignored", async () => {
  const w = world();
  assert.equal((await w.call("/webhook", { method: "POST", body: "id=sub_x" })).status, 200);
  assert.equal(w.tables.subscriptions.length, 0);
});

test("Refresh status settles a paid payment when Mollie's webhook never came", async () => {
  const w = world();
  await w.call("/checkout", { method: "POST", headers: auth });
  Object.assign(w.mollie.payments.tr_1, { status: "paid", paidAt: "2026-12-21T10:01:00Z" });
  const st = await (await w.call("/status", { headers: auth })).json();
  assert.equal(st.active, true);
  assert.equal(st.status, "active");
  assert.equal(w.mollie.subscriptions[0].webhookUrl, `${BASE}/webhook`);
  // a late webhook afterwards changes nothing and re-points the subscription webhook
  await w.call("/webhook", { method: "POST", body: "id=tr_1" });
  assert.equal(w.mollie.subscriptions.length, 1);
  assert.deepEqual(w.mollie.patched, [["sub_1", { webhookUrl: `${BASE}/webhook` }]]);
});

test("AI cost per model, cache tokens included", () => {
  const s = settings(() => undefined);
  assert.equal(aiCost("claude-opus-5-5", { input_tokens: 1e6, output_tokens: 1e6 }, s), 24);
  assert.equal(aiCost("claude-haiku-5-5", { input_tokens: 1e6, output_tokens: 0 }, s), 0.1);
  assert.equal(aiCost("claude-sonnet-5-5", { cache_creation_input_tokens: 1e6, cache_read_input_tokens: 1e6 }, s), 2 * 1.35);
  assert.equal(aiCost("unknown-model", { output_tokens: 1e6 }, s), 20, "priced as the dearest model");
  const eur = settings((n) => (n === "AI_USD_RATE" ? "0.9" : undefined));
  assert.ok(Math.abs(aiCost("claude-opus-5-5", { output_tokens: 1e6 }, eur) - 18) < 1e-9);
});

test("monthly AI limit stops AI and stays internal", async () => {
  const w = world({ AI_MONTHLY_LIMIT: "0.0002", AI_DAILY_LIMIT: "100" });
  await w.call("/checkout", { method: "POST", headers: auth });
  await w.pay("tr_1");
  assert.equal((await aiCall(w)).status, 200); // 0.00014 spent
  assert.equal((await aiCall(w)).status, 200); // 0.00028: over the limit after this answer
  const r = await aiCall(w);
  assert.equal(r.status, 429);
  const msg = (await r.json()).error.message;
  assert.match(msg, /used up/);
  assert.doesNotMatch(msg, /\d\.\d\d/, "the limit itself stays internal");
  assert.equal(w.anthropic.length, 2);
  const st = await (await w.call("/status", { headers: auth })).json();
  assert.equal(st.aiUsed, undefined); assert.equal(st.aiLimit, undefined);
  assert.equal(st.aiTokens, 30, "the user sees only tokens: 2 x (10 in + 5 out)");
  w.setClock("2027-01-01T00:00:00Z");
  assert.equal((await (await w.call("/status", { headers: auth })).json()).aiTokens, 0, "a new month starts at zero");
});

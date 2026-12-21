// Simple ElektroCAD PRO: one edge function for the subscription (Mollie) and the AI proxy.
//
//   GET  /pro/status               who is signed in, is PRO active, price          (user token)
//   POST /pro/checkout             starts the first Mollie payment, returns its URL (user token)
//   POST /pro/cancel               cancels the Mollie subscription                  (user token)
//   POST /pro/webhook              Mollie calls this with id=tr_... (no token: we ask Mollie)
//   POST /pro/ai/v1/messages       Anthropic Messages API with the service key      (user token)
//
// The app talks to /pro/ai as if it were the Anthropic API: its "API key" is the user's Supabase
// access token. No user ever sees the service key. See supabase/README.md for the set-up.

type Env = (name: string) => string | undefined;
type Fetch = typeof fetch;

export interface Deps {
  env: Env;
  fetch: Fetch;
  now: () => Date;
}

const ANTHROPIC = "https://api.anthropic.com";
const MOLLIE = "https://api.mollie.com/v2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-api-key, apikey, content-type, anthropic-version, anthropic-beta, x-client-info",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
};

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });
}

/** Anthropic-shaped error, so the SDK in the app shows the message. */
function aiError(status: number, type: string, message: string): Response {
  return json({ type: "error", error: { type, message } }, status);
}

export interface Settings {
  price: string;
  currency: string;
  interval: string;
  description: string;
  redirectUrl: string;
  dailyLimit: number;
  maxTokens: number;
  models: string[];
  graceDays: number;
}

export function settings(env: Env): Settings {
  const price = Number(env("PRO_PRICE") ?? "4.99");
  return {
    price: price.toFixed(2),
    currency: env("PRO_CURRENCY") ?? "EUR",
    interval: env("PRO_INTERVAL") ?? "1 month",
    description: env("PRO_DESCRIPTION") ?? "Simple ElektroCAD PRO",
    redirectUrl: env("PRO_REDIRECT_URL") ?? "https://bestof-bv.github.io/Simple-ElektroCAD/pro.html",
    dailyLimit: Number(env("AI_DAILY_LIMIT") ?? "100"),
    maxTokens: Number(env("AI_MAX_TOKENS") ?? "16000"),
    models: (env("AI_MODELS") ?? "claude-opus-5-5,claude-sonnet-5-5,claude-haiku-5-5").split(",").map((s) => s.trim()).filter(Boolean),
    graceDays: Number(env("PRO_GRACE_DAYS") ?? "3"),
  };
}

/** Adds a Mollie interval ("1 month", "12 months", "14 days", "1 year") to a date. */
export function addInterval(from: Date, interval: string): Date {
  const m = interval.trim().match(/^(\d+)\s+(day|days|week|weeks|month|months|year|years)$/);
  if (!m) throw new Error(`bad interval ${interval}`);
  const n = Number(m[1]);
  const d = new Date(from.getTime());
  switch (m[2].replace(/s$/, "")) {
    case "day": d.setUTCDate(d.getUTCDate() + n); break;
    case "week": d.setUTCDate(d.getUTCDate() + 7 * n); break;
    case "month": d.setUTCMonth(d.getUTCMonth() + n); break;
    case "year": d.setUTCFullYear(d.getUTCFullYear() + n); break;
  }
  return d;
}

export interface Subscription {
  user_id: string;
  mollie_customer_id: string | null;
  mollie_subscription_id: string | null;
  status: string;
  current_period_end: string | null;
}

/** Paid until current_period_end; a few grace days cover a late Mollie charge. */
export function isActive(sub: Subscription | null, now: Date, graceDays = 0): boolean {
  return !!sub?.current_period_end && new Date(sub.current_period_end).getTime() + graceDays * 86400000 > now.getTime();
}

// ------------------------------------------------------------------------------------------ helpers

class Supa {
  constructor(private d: Deps) {}
  private url = (p: string) => `${this.d.env("SUPABASE_URL")}${p}`;
  private get key() { return this.d.env("SUPABASE_SERVICE_ROLE_KEY") ?? ""; }
  private headers(extra: Record<string, string> = {}) {
    return { apikey: this.key, Authorization: `Bearer ${this.key}`, "Content-Type": "application/json", ...extra };
  }

  /** The user behind an access token, or null. */
  async user(token: string): Promise<{ id: string; email?: string } | null> {
    if (!token) return null;
    const r = await this.d.fetch(this.url("/auth/v1/user"), { headers: { apikey: this.key, Authorization: `Bearer ${token}` } });
    if (!r.ok) return null;
    const u = await r.json();
    return u?.id ? { id: u.id, email: u.email } : null;
  }

  async select<T>(table: string, query: string): Promise<T[]> {
    const r = await this.d.fetch(this.url(`/rest/v1/${table}?${query}`), { headers: this.headers() });
    if (!r.ok) throw new Error(`select ${table}: ${r.status} ${await r.text()}`);
    return await r.json();
  }

  async upsert(table: string, row: Record<string, unknown>, onConflict: string): Promise<void> {
    const r = await this.d.fetch(this.url(`/rest/v1/${table}?on_conflict=${onConflict}`), {
      method: "POST",
      headers: this.headers({ Prefer: "resolution=merge-duplicates,return=minimal" }),
      body: JSON.stringify(row),
    });
    if (!r.ok) throw new Error(`upsert ${table}: ${r.status} ${await r.text()}`);
  }

  async rpc<T>(fn: string, args: Record<string, unknown>): Promise<T> {
    const r = await this.d.fetch(this.url(`/rest/v1/rpc/${fn}`), { method: "POST", headers: this.headers(), body: JSON.stringify(args) });
    if (!r.ok) throw new Error(`rpc ${fn}: ${r.status} ${await r.text()}`);
    const t = await r.text();
    return (t ? JSON.parse(t) : null) as T;
  }

  async subscription(userId: string): Promise<Subscription | null> {
    return (await this.select<Subscription>("subscriptions", `user_id=eq.${userId}&select=*`))[0] ?? null;
  }

  async subscriptionByCustomer(customerId: string): Promise<Subscription | null> {
    return (await this.select<Subscription>("subscriptions", `mollie_customer_id=eq.${encodeURIComponent(customerId)}&select=*`))[0] ?? null;
  }
}

class Mollie {
  constructor(private d: Deps) {}
  async call(method: string, path: string, body?: unknown): Promise<any> {
    const r = await this.d.fetch(`${MOLLIE}${path}`, {
      method,
      headers: { Authorization: `Bearer ${this.d.env("MOLLIE_API_KEY")}`, "Content-Type": "application/json" },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
    const t = await r.text();
    if (!r.ok) throw new Error(`Mollie ${method} ${path}: ${r.status} ${t}`);
    return t ? JSON.parse(t) : null;
  }
}

function bearer(req: Request): string {
  const a = req.headers.get("authorization") ?? "";
  if (a.toLowerCase().startsWith("bearer ")) return a.slice(7).trim();
  return (req.headers.get("x-api-key") ?? "").trim();
}

/**
 * Public address of this function for Mollie webhooks. Built from SUPABASE_URL: inside the edge
 * runtime the request URL is an internal one that Mollie cannot reach.
 */
function webhookUrl(d: Deps): string {
  return d.env("PRO_WEBHOOK_URL") ?? `${(d.env("SUPABASE_URL") ?? "").replace(/\/$/, "")}/functions/v1/pro/webhook`;
}

// ------------------------------------------------------------------------------------------ routes

async function status(req: Request, d: Deps): Promise<Response> {
  const s = settings(d.env);
  const db = new Supa(d);
  const user = await db.user(bearer(req));
  const plan = { price: s.price, currency: s.currency, interval: s.interval };
  if (!user) return json({ signedIn: false, active: false, ...plan });
  let sub = await db.subscription(user.id);
  if (sub?.status === "pending") {
    // the webhook may be late or lost: ask Mollie about the last payment ourselves
    const open = await db.select<{ id: string }>("mollie_payments", `user_id=eq.${user.id}&processed=eq.false&order=created_at.desc&limit=1&select=id`);
    if (open[0]) { await processPayment(d, open[0].id); sub = await db.subscription(user.id); }
  }
  return json({
    signedIn: true,
    email: user.email ?? "",
    active: isActive(sub, d.now(), s.graceDays),
    status: sub?.status ?? "none",
    until: sub?.current_period_end ?? null,
    renews: sub?.status === "active",
    ...plan,
  });
}

async function checkout(req: Request, d: Deps): Promise<Response> {
  const s = settings(d.env);
  const db = new Supa(d);
  const mollie = new Mollie(d);
  const user = await db.user(bearer(req));
  if (!user) return json({ error: "not signed in" }, 401);
  let sub = await db.subscription(user.id);
  if (sub?.status === "active" && isActive(sub, d.now())) return json({ error: "already active" }, 409);

  let customerId = sub?.mollie_customer_id ?? null;
  if (!customerId) {
    const c = await mollie.call("POST", "/customers", { email: user.email, metadata: { user_id: user.id } });
    customerId = c.id as string;
  }
  const payment = await mollie.call("POST", "/payments", {
    amount: { currency: s.currency, value: s.price },
    description: `${s.description} — ${s.interval}`,
    customerId,
    sequenceType: "first",
    redirectUrl: s.redirectUrl,
    webhookUrl: webhookUrl(d),
    metadata: { user_id: user.id, kind: "pro_first" },
  });
  await db.upsert("subscriptions", {
    user_id: user.id,
    mollie_customer_id: customerId,
    status: sub && isActive(sub, d.now()) ? sub.status : "pending",
    updated_at: d.now().toISOString(),
  }, "user_id");
  await db.upsert("mollie_payments", {
    id: payment.id, user_id: user.id, status: payment.status, amount: s.price, sequence_type: "first",
  }, "id");
  return json({ url: payment._links?.checkout?.href, paymentId: payment.id });
}

async function cancel(req: Request, d: Deps): Promise<Response> {
  const db = new Supa(d);
  const user = await db.user(bearer(req));
  if (!user) return json({ error: "not signed in" }, 401);
  const sub = await db.subscription(user.id);
  if (sub?.mollie_customer_id && sub.mollie_subscription_id) {
    try {
      await new Mollie(d).call("DELETE", `/customers/${sub.mollie_customer_id}/subscriptions/${sub.mollie_subscription_id}`);
    } catch (e) {
      // already canceled at Mollie: still record it
      if (!String(e).includes(" 422 ") && !String(e).includes(" 404 ")) throw e;
    }
  }
  if (sub) await db.upsert("subscriptions", { user_id: user.id, status: "canceled", mollie_subscription_id: null, updated_at: d.now().toISOString() }, "user_id");
  return json({ ok: true, until: sub?.current_period_end ?? null });
}

/**
 * Mollie posts only an id; we fetch the payment from Mollie, so a forged call changes nothing.
 * Every paid payment (first or recurring) extends access by one interval; a paid first payment
 * also creates the Mollie subscription that charges the following intervals.
 */
async function webhook(req: Request, d: Deps): Promise<Response> {
  const form = new URLSearchParams(await req.text());
  const id = form.get("id") ?? "";
  if (!id.startsWith("tr_")) return new Response("ignored", { status: 200 });
  return new Response(await processPayment(d, id), { status: 200 });
}

/** Brings our tables in line with a Mollie payment; safe to call any number of times. */
async function processPayment(d: Deps, id: string): Promise<string> {
  const s = settings(d.env);
  const db = new Supa(d);
  const mollie = new Mollie(d);
  const p = await mollie.call("GET", `/payments/${id}`);
  let sub = p.customerId ? await db.subscriptionByCustomer(p.customerId) : null;
  const userId: string | undefined = p.metadata?.user_id ?? sub?.user_id;
  if (!userId) return "unknown customer";

  const known = (await db.select<{ processed: boolean }>("mollie_payments", `id=eq.${id}&select=processed`))[0];
  await db.upsert("mollie_payments", {
    id, user_id: userId, status: p.status, amount: p.amount?.value ?? "", sequence_type: p.sequenceType ?? null,
    subscription_id: p.subscriptionId ?? null, paid_at: p.paidAt ?? null,
  }, "id");
  if (p.status !== "paid") {
    if (p.subscriptionId && ["failed", "expired", "canceled"].includes(p.status) && sub) {
      await db.upsert("subscriptions", { user_id: userId, status: "past_due", updated_at: d.now().toISOString() }, "user_id");
    }
    return "ok";
  }
  if (known?.processed) {
    // keep the Mollie subscription pointed at the right webhook (repairs older subscriptions)
    if (p.sequenceType === "first" && sub?.mollie_subscription_id && p.customerId) {
      await mollie.call("PATCH", `/customers/${p.customerId}/subscriptions/${sub.mollie_subscription_id}`, { webhookUrl: webhookUrl(d) }).catch(() => {});
    }
    return "already processed";
  }

  const paidAt = new Date(p.paidAt ?? d.now().toISOString());
  const prevEnd = sub?.current_period_end ? new Date(sub.current_period_end) : null;
  const from = prevEnd && prevEnd > paidAt ? prevEnd : paidAt;
  const periodEnd = addInterval(from, s.interval);

  let subscriptionId = sub?.mollie_subscription_id ?? p.subscriptionId ?? null;
  if (p.sequenceType === "first" && !subscriptionId) {
    const created = await mollie.call("POST", `/customers/${p.customerId}/subscriptions`, {
      amount: { currency: s.currency, value: s.price },
      interval: s.interval,
      startDate: periodEnd.toISOString().slice(0, 10),
      description: s.description,
      webhookUrl: webhookUrl(d),
      metadata: { user_id: userId },
    });
    subscriptionId = created.id;
  }
  await db.upsert("subscriptions", {
    user_id: userId,
    mollie_customer_id: p.customerId,
    mollie_subscription_id: subscriptionId,
    status: "active",
    current_period_end: periodEnd.toISOString(),
    updated_at: d.now().toISOString(),
  }, "user_id");
  await db.upsert("mollie_payments", { id, user_id: userId, status: p.status, amount: p.amount?.value ?? "", processed: true }, "id");
  return "ok";
}

async function ai(req: Request, d: Deps, path: string): Promise<Response> {
  const s = settings(d.env);
  const db = new Supa(d);
  if (path !== "/v1/messages") return aiError(404, "not_found_error", `Only /v1/messages is available, not ${path}`);
  const user = await db.user(bearer(req));
  if (!user) return aiError(401, "authentication_error", "Sign in to Simple ElektroCAD PRO again.");
  const sub = await db.subscription(user.id);
  if (!isActive(sub, d.now(), s.graceDays)) return aiError(403, "permission_error", "AI is part of Simple ElektroCAD PRO. Your subscription is not active.");
  const count = await db.rpc<number>("bump_ai_usage", { p_user: user.id });
  if (count > s.dailyLimit) return aiError(429, "rate_limit_error", `Daily AI limit reached (${s.dailyLimit} requests). Try again tomorrow.`);

  let body: any;
  try { body = await req.json(); } catch { return aiError(400, "invalid_request_error", "Body is not JSON"); }
  if (!s.models.includes(body.model)) body.model = s.models[0];
  body.max_tokens = Math.min(Number(body.max_tokens) || s.maxTokens, s.maxTokens);
  delete body.stream; // the app does not stream; keeps usage accounting simple

  const headers: Record<string, string> = {
    "x-api-key": d.env("ANTHROPIC_API_KEY") ?? "",
    "anthropic-version": req.headers.get("anthropic-version") ?? "2023-06-01",
    "content-type": "application/json",
  };
  const beta = req.headers.get("anthropic-beta");
  if (beta) headers["anthropic-beta"] = beta;
  const r = await d.fetch(`${ANTHROPIC}/v1/messages`, { method: "POST", headers, body: JSON.stringify(body) });
  const text = await r.text();
  if (r.ok) {
    try {
      const u = JSON.parse(text).usage ?? {};
      await db.rpc("add_ai_tokens", { p_user: user.id, p_in: u.input_tokens ?? 0, p_out: u.output_tokens ?? 0 });
    } catch { /* accounting must not break the answer */ }
  }
  return new Response(text, { status: r.status, headers: { ...cors, "Content-Type": "application/json" } });
}

export async function handle(req: Request, d: Deps): Promise<Response> {
  if (req.method === "OPTIONS") return new Response(null, { headers: cors });
  const u = new URL(req.url);
  const i = u.pathname.indexOf("/pro");
  const path = i >= 0 ? u.pathname.slice(i + 4) : u.pathname;
  try {
    if (path === "/status" && req.method === "GET") return await status(req, d);
    if (path === "/checkout" && req.method === "POST") return await checkout(req, d);
    if (path === "/cancel" && req.method === "POST") return await cancel(req, d);
    if (path === "/webhook" && req.method === "POST") return await webhook(req, d);
    if (path.startsWith("/ai/") && req.method === "POST") return await ai(req, d, path.slice(3));
    return json({ error: "not found" }, 404);
  } catch (e) {
    console.error(e);
    // Mollie retries a webhook that does not answer 200; anything else gets the error
    return path.startsWith("/ai/") ? aiError(500, "api_error", "PRO server error") : json({ error: "server error" }, 500);
  }
}

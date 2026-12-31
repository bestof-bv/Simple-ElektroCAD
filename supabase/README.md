# Simple ElektroCAD PRO — server

PRO = the AI functions (schema from a description, board from a photo, schema review) for a
monthly subscription paid through **Mollie**. The user never enters an API key: the app signs in
to **Supabase** and its AI requests go through the `pro` edge function, which checks the
subscription and calls the Anthropic API with the service key.

```
app ──sign-in code──▶ Supabase Auth
app ──/pro/status, /pro/checkout, /pro/cancel──▶ edge function "pro" ──▶ Mollie API
Mollie ──/pro/webhook (id=tr_…)──▶ "pro" ──fetches the payment from Mollie──▶ table subscriptions
app ──/pro/ai/v1/messages (token)──▶ "pro" ──checks PRO + daily limit──▶ Anthropic API
```

Everything else in the app (schema, plan, board, AREI check, PDF/DXF) stays free and offline.

## Files

| Path | What |
|---|---|
| `migrations/20261221000000_pro.sql` | tables `subscriptions`, `mollie_payments`, `ai_usage`; row-level security; usage functions |
| `migrations/20261221120000_ai_cost.sql` | AI spend per user (`ai_usage.cost`, `add_ai_usage`, `ai_month_cost`) |
| `functions/pro/handler.ts` | the edge function logic (no imports, plain `fetch`); `index.ts` starts it |
| `migrations/20261224090000_downloads.sql` | table `downloads` and `count_download()` for the website's download counter |
| `migrations/20261224130000_visits.sql` | table `visits` and `count_visit()` for the website's visit counter |
| `functions/count/handler.ts` | download and visit counters: takes the beacon of `site/js/count.js`; test `tests/count.test.ts` |
| `config.toml` | `verify_jwt = false` for `pro` (it checks tokens itself; Mollie sends none) |
| `tests/pro.test.ts` | tests against fake Supabase/Mollie/Anthropic: `node --experimental-transform-types --test supabase/tests/pro.test.ts` |
| `../core/src/main/resources/pro.properties` | project URL and anon (publishable) key used by the app |

## Set-up (once)

1. **Supabase project** (a separate one for this app, region EU): apply the migration
   (`supabase db push`, or paste the SQL in the SQL editor) and deploy the function:
   `supabase functions deploy pro --no-verify-jwt`.
2. **Sign-in by code**: Authentication → Email templates → *Magic Link*: put the code in the mail,
   e.g. `<p>Uw code: <b>{{ .Token }}</b></p>`. Under Authentication → URL configuration nothing is
   needed (no links are used). For real volume set up your own SMTP (the built-in mailer is limited).
3. **Secrets** (Edge Functions → Secrets):

   | Name | Value |
   |---|---|
   | `MOLLIE_API_KEY` | `test_…` first, `live_…` when payments are approved |
   | `ANTHROPIC_API_KEY` | the service's Anthropic key |
   | `PRO_PRICE_EXCL` | price excl. BTW, default `9.99` |
   | `PRO_VAT_RATE` | BTW in %, default `21`; Mollie charges price × (1 + rate), `12.09` by default |
   | `PRO_INTERVAL` | `1 month` (or `12 months`) |
   | `PRO_REDIRECT_URL` | page shown after payment, default the site's `pro.html` |
   | `AI_DAILY_LIMIT` | requests per user per day, default `100` |
   | `AI_MONTHLY_LIMIT` | AI spend per user per calendar month, default `7.99` (in `PRO_CURRENCY`) |
   | `AI_PRICES` | JSON `{"model": [input, output]}` in USD per million tokens; defaults to the Anthropic list prices |
   | `AI_USD_RATE` | units of `PRO_CURRENCY` per USD, default `1` (a dollar counted as a euro: on the safe side) |
   | `AI_MODELS` | allowed models, first = default (optional) |
   | `PRO_GRACE_DAYS` | days of access after a late renewal, default `3` |

4. **Mollie**: an account with recurring payments enabled (needs a mandate method: card,
   Bancontact or iDEAL → SEPA direct debit). The webhook URL is sent with every payment; nothing to
   configure in the dashboard.
5. **App**: fill `core/src/main/resources/pro.properties` with the project URL and the anon key,
   then release. With empty values the app shows "PRO not available".

## How a subscription runs

1. *Oformit PRO* → `/pro/checkout` creates the Mollie customer and a **first payment**
   (`sequenceType=first`) and returns the checkout URL; the app opens it in the browser.
2. Mollie calls `/pro/webhook`; the function fetches the payment from Mollie (the call itself is
   never trusted). Paid → access until *paid date + interval*, and a Mollie **subscription** is
   created that charges from that date on.
3. Every paid renewal extends access by one interval; a failed one marks `past_due` and access
   ends with the period (+ grace days).
4. *Cancel* deletes the Mollie subscription; access stays until the end of the paid period.

Usage is counted per user and day in `ai_usage` (requests, tokens and cost). Every answer is priced
from its token usage; once a user's spend this month reaches `AI_MONTHLY_LIMIT`, AI answers 429
until the 1st of next month. The limit is internal: `/status` and the app show only the tokens used this month (`aiTokens`).

## Visit and download counters of the website

A click on a download button of the website sends a beacon to `/functions/v1/count`; the button itself stays a
direct link to the file. The table `downloads` keeps one row per day, file (`apk`, `nano`, `exe`, `msi`), page
language and source (host the visitor came from, or `direct`), with a count. No cookies, no IP address, no user agent.
Links in a campaign can name themselves: `https://simple-ecad.hvac-service.be/?utm_source=facebook-groep`.
Updates from inside the app and downloads from GitHub are not in it; GitHub's own count per file includes everything.

```sql
select source, sum(count) from downloads where day > current_date - 30 group by 1 order by 2 desc;
```

Opened pages go to the table `visits`: one row per day, language and source, with `views` (everybody), `new_ones`
(visitors who agreed to the cookie that day) and `returning_ones` (visitors with the cookie, once per day). The cookie `stat`
holds only two dates, or `no` after a refusal; without consent only the view is counted.

```sql
select day, sum(views) views, sum(new_ones) as first_time, sum(returning_ones) as came_back from visits group by 1 order by 1 desc;
```

Deploy: `supabase functions deploy count --no-verify-jwt`.

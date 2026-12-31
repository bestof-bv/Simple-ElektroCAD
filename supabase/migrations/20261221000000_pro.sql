-- Simple ElektroCAD PRO: subscriptions paid through Mollie, AI usage per day.
-- Only the edge function "pro" (service role) writes; users may read their own subscription.

create table public.subscriptions (
  user_id uuid primary key references auth.users (id) on delete cascade,
  mollie_customer_id text unique,
  mollie_subscription_id text unique,
  -- none | pending | active | past_due | canceled
  status text not null default 'none',
  -- access ends here; renewed by every paid Mollie payment
  current_period_end timestamptz,
  updated_at timestamptz not null default now()
);

create table public.mollie_payments (
  id text primary key,                 -- tr_...
  user_id uuid not null references auth.users (id) on delete cascade,
  status text not null,
  amount text not null,
  sequence_type text,
  subscription_id text,
  paid_at timestamptz,
  processed boolean not null default false,
  created_at timestamptz not null default now()
);

create table public.ai_usage (
  user_id uuid not null references auth.users (id) on delete cascade,
  day date not null,
  requests integer not null default 0,
  input_tokens bigint not null default 0,
  output_tokens bigint not null default 0,
  primary key (user_id, day)
);

alter table public.subscriptions enable row level security;
alter table public.mollie_payments enable row level security;
alter table public.ai_usage enable row level security;

create policy "read own subscription" on public.subscriptions
  for select to authenticated using ((select auth.uid()) = user_id);
create policy "read own usage" on public.ai_usage
  for select to authenticated using ((select auth.uid()) = user_id);

revoke insert, update, delete on public.subscriptions, public.mollie_payments, public.ai_usage from anon, authenticated;

-- Counts one AI request; returns the number of requests today (after this one).
create or replace function public.bump_ai_usage(p_user uuid)
returns integer
language sql
security definer
set search_path = ''
as $$
  insert into public.ai_usage as u (user_id, day, requests)
  values (p_user, current_date, 1)
  on conflict (user_id, day) do update set requests = u.requests + 1
  returning requests;
$$;

create or replace function public.add_ai_tokens(p_user uuid, p_in bigint, p_out bigint)
returns void
language sql
security definer
set search_path = ''
as $$
  update public.ai_usage set input_tokens = input_tokens + p_in, output_tokens = output_tokens + p_out
  where user_id = p_user and day = current_date;
$$;

revoke execute on function public.bump_ai_usage(uuid) from public, anon, authenticated;
revoke execute on function public.add_ai_tokens(uuid, bigint, bigint) from public, anon, authenticated;
grant execute on function public.bump_ai_usage(uuid) to service_role;
grant execute on function public.add_ai_tokens(uuid, bigint, bigint) to service_role;

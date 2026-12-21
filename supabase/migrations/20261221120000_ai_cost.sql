-- AI spend per user: the edge function prices every answer and refuses AI once the month's total
-- reaches AI_MONTHLY_LIMIT (see supabase/README.md).

alter table public.ai_usage add column cost numeric(12, 6) not null default 0;
-- earlier usage priced at the default model's rate (USD 4 / 20 per million tokens, 1 USD = 1 EUR)
update public.ai_usage set cost = (input_tokens * 4 + output_tokens * 20) / 1e6;

drop function public.add_ai_tokens(uuid, bigint, bigint);

create or replace function public.add_ai_usage(p_user uuid, p_in bigint, p_out bigint, p_cost numeric)
returns void
language sql
security definer
set search_path = ''
as $$
  update public.ai_usage
  set input_tokens = input_tokens + p_in, output_tokens = output_tokens + p_out, cost = cost + p_cost
  where user_id = p_user and day = current_date;
$$;

-- AI spend of the current calendar month (UTC).
create or replace function public.ai_month_cost(p_user uuid)
returns numeric
language sql
stable
security definer
set search_path = ''
as $$
  select coalesce(sum(cost), 0) from public.ai_usage
  where user_id = p_user and day >= date_trunc('month', current_date)::date;
$$;

revoke execute on function public.add_ai_usage(uuid, bigint, bigint, numeric) from public, anon, authenticated;
revoke execute on function public.ai_month_cost(uuid) from public, anon, authenticated;
grant execute on function public.add_ai_usage(uuid, bigint, bigint, numeric) to service_role;
grant execute on function public.ai_month_cost(uuid) to service_role;

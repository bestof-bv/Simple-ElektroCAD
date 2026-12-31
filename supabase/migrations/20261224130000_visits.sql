-- Visit counter of the website: one row per day, page language and referring site.
-- Only numbers, like public.downloads: no IP address, no visitor id, no time of day.
--   views     pages opened, everybody
--   new_ones  visitors who agreed to the cookie that day (the cookie holds dates only)
--   returning_ones  visitors with the cookie on their first page of a later day
-- Only the edge function "count" (service role) reads and writes; look at it in the Table Editor.

create table public.visits (
  day date not null,
  lang text not null check (lang in ('nl', 'fr', 'en')),
  source text not null check (source ~ '^[a-z0-9.-]{1,80}$'),
  views integer not null default 0,
  new_ones integer not null default 0,
  returning_ones integer not null default 0,
  primary key (day, lang, source)
);

alter table public.visits enable row level security;
revoke all on public.visits from anon, authenticated;
grant select, insert, update on public.visits to service_role;

-- p_visit: 'view' a page, 'back' a page by a returning visitor, 'new' the visitor just agreed to the cookie
-- (the page itself was already counted). At most 200 different sources a day, the rest is "other".
create or replace function public.count_visit(p_visit text, p_lang text, p_source text)
returns void
language plpgsql
security invoker
set search_path = ''
as $$
declare
  today date := (now() at time zone 'Europe/Brussels')::date;
  src text := p_source;
begin
  if p_visit not in ('view', 'back', 'new') then
    raise exception 'unknown visit %', p_visit;
  end if;
  if not exists (select 1 from public.visits v where v.day = today and v.source = src)
     and (select count(distinct v.source) from public.visits v where v.day = today) >= 200 then
    src := 'other';
  end if;
  insert into public.visits as v (day, lang, source, views, new_ones, returning_ones)
  values (today, p_lang, src, (p_visit <> 'new')::int, (p_visit = 'new')::int, (p_visit = 'back')::int)
  on conflict (day, lang, source) do update set
    views = v.views + excluded.views,
    new_ones = v.new_ones + excluded.new_ones,
    returning_ones = v.returning_ones + excluded.returning_ones;
end;
$$;

revoke execute on function public.count_visit(text, text, text) from public, anon, authenticated;
grant execute on function public.count_visit(text, text, text) to service_role;

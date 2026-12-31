-- Download counter of the website: one row per day, file, page language and referring site.
-- Only numbers: no IP address, no cookie, no user agent, no time of day.
-- Only the edge function "count" (service role) reads and writes; look at it in the Table Editor.

create table public.downloads (
  day date not null,
  file text not null check (file in ('apk', 'nano', 'exe', 'msi')),
  lang text not null check (lang in ('nl', 'fr', 'en')),
  -- host name of the site the visitor came from, "direct" or "other"
  source text not null check (source ~ '^[a-z0-9.-]{1,80}$'),
  count integer not null default 0,
  primary key (day, file, lang, source)
);

alter table public.downloads enable row level security;
revoke all on public.downloads from anon, authenticated;
grant select, insert, update on public.downloads to service_role;

-- Counts one download. At most 200 different sources a day get a row of their own, the rest is
-- "other": invented referrers can not fill the table.
create or replace function public.count_download(p_file text, p_lang text, p_source text)
returns void
language plpgsql
security invoker
set search_path = ''
as $$
declare
  today date := (now() at time zone 'Europe/Brussels')::date;
  src text := p_source;
begin
  if not exists (select 1 from public.downloads d where d.day = today and d.source = src)
     and (select count(distinct d.source) from public.downloads d where d.day = today) >= 200 then
    src := 'other';
  end if;
  insert into public.downloads as d (day, file, lang, source, count)
  values (today, p_file, p_lang, src, 1)
  on conflict (day, file, lang, source) do update set count = d.count + 1;
end;
$$;

revoke execute on function public.count_download(text, text, text) from public, anon, authenticated;
grant execute on function public.count_download(text, text, text) to service_role;

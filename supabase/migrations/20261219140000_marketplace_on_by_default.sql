-- Applied to the live project on 19 Dec 2026, after the owner said the marketplace should always be on.
-- New cities start with the marketplace ON, and get their settings row at once so the app sees it.
alter table public.mp_settings alter column marketplace_enabled set default true;

create or replace function public.trg_mp_city_settings()
returns trigger
language plpgsql security definer set search_path to 'public' as $$
begin
  insert into public.mp_settings(city_id) values (new.id) on conflict do nothing;
  return new;
end $$;
revoke all on function public.trg_mp_city_settings() from public, anon, authenticated;
drop trigger if exists mp_city_settings on public.cities;
create trigger mp_city_settings after insert on public.cities
  for each row execute function public.trg_mp_city_settings();

-- Sindhanur was switched on the same day (data change, not part of this file):
-- update public.mp_settings set marketplace_enabled = true where city_id = 'a5cd2248-f0f9-41b4-ad54-a31293a8257f';

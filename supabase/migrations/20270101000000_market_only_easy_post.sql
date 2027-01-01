-- ---------------------------------------------------------------------------------------------------------------
-- Myzaar for now runs only Property and Second-hand (1 Jan 2027).
--
--   1. city_sections: one row per city with two switches, Food and Stores. Both OFF for now, so the customer app
--      and website hide Food and Stores completely. City Admin (or super admin) turns them back on. Nothing about
--      orders, hotels, shops, menus or wallets is deleted or changed; vendor apps, the rider app and vendors' own
--      websites do not read this table.
--   2. Two marketplace switches per city, both OFF for now:
--        show_seller_video  - the "selfie video" step when someone becomes a seller
--        show_listing_video - the video step when someone posts (Property and Second-hand)
--      While a switch is OFF the apps do not ask for that video, and the server never requires it
--      (require_listing_video only counts while show_listing_video is ON). Photos stay as they are.
--   3. Shorter post forms: fewer required questions for property types and second-hand items. The other
--      questions stay, as optional.
--
-- Works whether the Jobs removal (20261231120000_remove_jobs.sql) runs before or after it.
-- Safe to run more than once.
-- ---------------------------------------------------------------------------------------------------------------

-- 1. Food and Stores switches ----------------------------------------------------------------------------------
create table if not exists public.city_sections (
  city_id    uuid primary key references public.cities(id) on delete cascade,
  food_on    boolean not null default false,
  stores_on  boolean not null default false,
  updated_at timestamptz not null default now(),
  updated_by uuid default auth.uid()
);
comment on table public.city_sections is 'Which shopping sections the customer app and website show in a city. Off = hidden (nothing deleted).';

alter table public.city_sections enable row level security;
drop policy if exists city_sections_read on public.city_sections;
create policy city_sections_read on public.city_sections for select using (true);
drop policy if exists city_sections_super_admin on public.city_sections;
create policy city_sections_super_admin on public.city_sections for all
  using ((select public.is_super_admin())) with check ((select public.is_super_admin()));
drop policy if exists city_sections_city_admin on public.city_sections;
create policy city_sections_city_admin on public.city_sections for all
  using (public.is_city_admin_for(city_id)) with check (public.is_city_admin_for(city_id));

grant select on public.city_sections to anon, authenticated;
grant insert, update on public.city_sections to authenticated;

create or replace function public.trg_city_sections_touch() returns trigger
language plpgsql set search_path to 'public' as $$
begin
  new.updated_at := now();
  new.updated_by := coalesce(auth.uid(), new.updated_by);
  return new;
end $$;
drop trigger if exists city_sections_touch on public.city_sections;
create trigger city_sections_touch before update on public.city_sections
  for each row execute function public.trg_city_sections_touch();

-- every city starts with Food and Stores hidden (a row already there is left as it is)
insert into public.city_sections (city_id) select id from public.cities on conflict (city_id) do nothing;

-- 2. Video switches ----------------------------------------------------------------------------------------------
alter table public.mp_settings add column if not exists show_seller_video boolean not null default false;
alter table public.mp_settings add column if not exists show_listing_video boolean not null default false;

-- the post video can only be required while it is shown
create or replace function pg_temp.cut_from_function(p_fn regprocedure, p_old text, p_new text) returns void language plpgsql as $$
declare v_def text := pg_get_functiondef(p_fn); v_hits int;
begin
  v_hits := (length(v_def) - length(replace(v_def, p_old, ''))) / length(p_old);
  if v_hits <> 1 then raise exception 'STOP: expected 1 match in %, found %: %', p_fn, v_hits, p_old; end if;
  execute replace(v_def, p_old, p_new);
end $$;

do $$ begin
  if pg_get_functiondef('public.trg_mp_listing_media_rules()'::regprocedure) !~ 'show_listing_video' then
    perform pg_temp.cut_from_function('public.trg_mp_listing_media_rules()',
      'if s.require_listing_video and ', 'if s.require_listing_video and s.show_listing_video and ');
  end if;
end $$;

-- City Admin saves the two new switches like the others
create or replace function public.mp_admin_update_settings(p_city_id uuid, p_patch jsonb)
 returns mp_settings
 language plpgsql
 security definer
 set search_path to 'public'
as $function$
begin
  if not public.mp_can_moderate(p_city_id) then raise exception 'NOT_ALLOWED'; end if;
  perform public.mp_settings_for(p_city_id);
  update public.mp_settings set
    marketplace_enabled = coalesce((p_patch->>'marketplace_enabled')::boolean, marketplace_enabled),
    post_radius_km = coalesce((p_patch->>'post_radius_km')::numeric, post_radius_km),
    allow_far_manual_review = coalesce((p_patch->>'allow_far_manual_review')::boolean, allow_far_manual_review),
    listing_life_days = coalesce((p_patch->>'listing_life_days')::int, listing_life_days),
    availability_ping_days = coalesce((p_patch->>'availability_ping_days')::int, availability_ping_days),
    availability_hide_days = coalesce((p_patch->>'availability_hide_days')::int, availability_hide_days),
    report_autohide_threshold = coalesce((p_patch->>'report_autohide_threshold')::int, report_autohide_threshold),
    offer_expiry_hours = coalesce((p_patch->>'offer_expiry_hours')::int, offer_expiry_hours),
    max_active_listings = coalesce((p_patch->>'max_active_listings')::int, max_active_listings),
    auto_approve_enabled = coalesce((p_patch->>'auto_approve_enabled')::boolean, auto_approve_enabled),
    contact_unlock_enabled = coalesce((p_patch->>'contact_unlock_enabled')::boolean, contact_unlock_enabled),
    contact_unlock_amount = coalesce((p_patch->>'contact_unlock_amount')::numeric, contact_unlock_amount),
    boost_enabled = coalesce((p_patch->>'boost_enabled')::boolean, boost_enabled),
    boost_price = coalesce((p_patch->>'boost_price')::numeric, boost_price),
    boost_days = coalesce((p_patch->>'boost_days')::int, boost_days),
    seller_review_hours = coalesce((p_patch->>'seller_review_hours')::int, seller_review_hours),
    seller_auto_verify = coalesce((p_patch->>'seller_auto_verify')::boolean, seller_auto_verify),
    require_listing_video = coalesce((p_patch->>'require_listing_video')::boolean, require_listing_video),
    require_place_selfie = coalesce((p_patch->>'require_place_selfie')::boolean, require_place_selfie),
    show_seller_video = coalesce((p_patch->>'show_seller_video')::boolean, show_seller_video),
    show_listing_video = coalesce((p_patch->>'show_listing_video')::boolean, show_listing_video),
    expiry_warn_days = coalesce((p_patch->>'expiry_warn_days')::int, expiry_warn_days),
    banner_title = case when p_patch ? 'banner_title' then nullif(btrim(left(p_patch->>'banner_title', 80)), '') else banner_title end,
    banner_subtitle = case when p_patch ? 'banner_subtitle' then nullif(btrim(left(p_patch->>'banner_subtitle', 140)), '') else banner_subtitle end,
    scam_keywords = case when p_patch ? 'scam_keywords'
        then array(select jsonb_array_elements_text(p_patch->'scam_keywords')) else scam_keywords end,
    banned_keywords = case when p_patch ? 'banned_keywords'
        then array(select jsonb_array_elements_text(p_patch->'banned_keywords')) else banned_keywords end
  where city_id = p_city_id;
  return public.mp_settings_for(p_city_id);
end $function$;

-- 3. Shorter post forms: only what a buyer needs first; the rest becomes optional -------------------------------
update public.mp_category_fields f set is_required = false
from public.mp_categories c
where c.id = f.category_id and f.is_required and (c.slug, f.key) in (
  -- property
  ('pg_room', 'sharing'),
  ('sale_house', 'khata'),
  ('sale_commercial', 'area_sqft'), ('sale_commercial', 'khata'),
  ('plots_land', 'plot_type'), ('plots_land', 'khata'),
  -- vehicles
  ('veh_two', 'model'), ('veh_two', 'owners'), ('veh_two', 'rc_available'),
  ('veh_car', 'model'), ('veh_car', 'owners'), ('veh_car', 'rc_available'),
  ('veh_commercial', 'fuel'), ('veh_commercial', 'owners'), ('veh_commercial', 'rc_available'),
  ('farm_tractor', 'owners'), ('farm_tractor', 'rc_available'),
  -- tools, mobiles, electronics, appliances
  ('farm_tools', 'working'),
  ('mob_phone', 'model'), ('mob_phone', 'bill_available'),
  ('mob_laptop', 'bill_available'),
  ('mob_camera', 'brand'),
  ('app_heavy', 'brand'), ('app_heavy', 'working')
);

notify pgrst, 'reload schema';

-- check (read only): switches and how many required questions each type has now
select c.name, s.food_on, s.stores_on, m.show_seller_video, m.show_listing_video, m.require_listing_video
from public.cities c
left join public.city_sections s on s.city_id = c.id
left join public.mp_settings m on m.city_id = c.id;

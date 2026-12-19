-- Local stand-in for the live Supabase schema (only what the marketplace migration touches).
create extension if not exists pgcrypto;
do $$ begin
  if not exists (select 1 from pg_roles where rolname='anon') then create role anon nologin; end if;
  if not exists (select 1 from pg_roles where rolname='authenticated') then create role authenticated nologin; end if;
  if not exists (select 1 from pg_roles where rolname='service_role') then create role service_role nologin bypassrls; end if;
end $$;
create schema if not exists auth;
create schema if not exists storage;
create schema if not exists cron;
create table auth.users(id uuid primary key, phone text);
create or replace function auth.uid() returns uuid language sql stable as $$ select nullif(current_setting('request.jwt.claim.sub', true), '')::uuid $$;
grant usage on schema auth to anon, authenticated;
grant execute on function auth.uid() to anon, authenticated;
grant usage on schema public to anon, authenticated;

create table public.cities(id uuid primary key, name text);
create table public.profiles(id uuid primary key, full_name text, phone text);
create table public.notifications(id bigserial primary key, user_id uuid, user_type text, title text, body text, data jsonb, is_read boolean, created_at timestamptz default now());
create or replace function public.create_user_notification(p_user_id uuid, p_user_type text, p_title text, p_body text, p_data jsonb default '{}'::jsonb)
returns public.notifications language plpgsql security definer set search_path to 'public' as $f$
declare n public.notifications;
begin
 if p_user_id is null or p_title is null then raise exception 'Invalid notification'; end if;
 insert into public.notifications(user_id,user_type,title,body,data,is_read) values(p_user_id,p_user_type,p_title,p_body,coalesce(p_data,'{}'::jsonb),false) returning * into n;
 return n;
end $f$;
create or replace function public.is_super_admin() returns boolean language sql stable as $$ select current_setting('test.super', true) = 'on' $$;
create or replace function public.haversine_km(lat1 numeric, lng1 numeric, lat2 numeric, lng2 numeric) returns numeric language sql immutable as $$
  select (6371 * 2 * asin(sqrt(power(sin(radians((lat2-lat1)/2)),2) + cos(radians(lat1))*cos(radians(lat2))*power(sin(radians((lng2-lng1)/2)),2))))::numeric $$;
create or replace function public.set_updated_at() returns trigger language plpgsql as $$ begin new.updated_at := now(); return new; end $$;
create table storage.buckets(id text primary key, public boolean, file_size_limit bigint, allowed_mime_types text[]);
insert into storage.buckets values ('mp-listing-media', true, 6291456, '{image/jpeg,image/png,image/webp,video/mp4,video/quicktime}');

create table public.mp_categories(id uuid primary key default gen_random_uuid(), parent_id uuid references public.mp_categories(id) on delete cascade, slug text not null unique, name_en text not null, name_kn text, icon text,
  listing_kind text not null check (listing_kind in ('property','job','item')), sort_order int not null default 0, is_active boolean not null default false, min_price numeric not null default 0,
  requires_ownership_proof boolean not null default false, created_at timestamptz not null default now(), image_path text);
create table public.mp_settings(city_id uuid primary key references public.cities(id) on delete cascade, marketplace_enabled boolean not null default false, post_radius_km numeric not null default 5,
  allow_far_manual_review boolean not null default false, listing_life_days int not null default 30, availability_ping_days int not null default 7, availability_hide_days int not null default 14,
  report_autohide_threshold int not null default 3, offer_expiry_hours int not null default 24, max_active_listings int not null default 5, auto_approve_enabled boolean not null default true,
  contact_unlock_enabled boolean not null default false, contact_unlock_amount numeric not null default 0, scam_keywords text[] not null default array['advance','send money'], banned_keywords text[] not null default '{}',
  updated_at timestamptz not null default now(), banner_title text, banner_subtitle text, boost_enabled boolean not null default false, boost_price numeric not null default 0, boost_days int not null default 7);
create table public.mp_seller_profiles(user_id uuid primary key references auth.users(id) on delete cascade, city_id uuid not null references public.cities(id), display_name text not null check (char_length(display_name) between 2 and 80),
  seller_type text not null default 'individual' check (seller_type in ('owner','broker','employer','individual')), status text not null default 'pending' check (status in ('pending','verified','rejected','blocked')),
  selfie_video_path text, id_proof_path text, submitted_at timestamptz, reviewed_by uuid, reviewed_at timestamptz, rejection_reason text, created_at timestamptz not null default now(), updated_at timestamptz not null default now(),
  rating_avg numeric(3,2), rating_count int not null default 0);
create table public.mp_seller_private(user_id uuid primary key references public.mp_seller_profiles(user_id) on delete cascade, phone text not null check (char_length(phone) >= 10), whatsapp text);
create table public.mp_listings(id uuid primary key default gen_random_uuid(), seller_id uuid not null references public.mp_seller_profiles(user_id), city_id uuid not null references public.cities(id),
  category_id uuid not null references public.mp_categories(id), title text not null check (char_length(title) between 3 and 120), description text, price numeric not null check (price >= 0),
  price_period text not null default 'once', deposit numeric, condition text, lat numeric not null, lng numeric not null, locality text, attributes jsonb not null default '{}', status text not null default 'draft'
  check (status in ('draft','pending_review','live','sold','expired','hidden','rejected')), review_reason text, seller_name text, seller_verified boolean not null default false, needs_confirmation boolean not null default false,
  last_confirmed_at timestamptz not null default now(), published_at timestamptz, expires_at timestamptz, sold_at timestamptz, created_at timestamptz not null default now(), updated_at timestamptz not null default now(),
  seller_rating numeric(3,2), seller_rating_count int not null default 0, featured_until timestamptz);
create table public.mp_listing_media(id uuid primary key default gen_random_uuid(), listing_id uuid not null references public.mp_listings(id) on delete cascade, kind text not null check (kind in ('photo','selfie','video')),
  storage_bucket text not null, storage_path text not null, sort_order int not null default 0, sha256 text, size_bytes bigint, created_at timestamptz not null default now(), phash bigint);
create table public.mp_listing_private(listing_id uuid primary key references public.mp_listings(id) on delete cascade, posted_device_hash text, device_lat numeric, device_lng numeric, post_distance_km numeric, location_flag text not null default 'ok');
create table public.mp_listing_views(listing_id uuid not null references public.mp_listings(id) on delete cascade, viewer_key text not null, day date not null default current_date, primary key (listing_id, viewer_key, day));
create table public.mp_offers(id uuid primary key default gen_random_uuid(), thread_id uuid not null, listing_id uuid not null references public.mp_listings(id) on delete cascade, buyer_id uuid not null references auth.users(id),
  amount numeric not null check (amount > 0), message text, made_by text not null, status text not null default 'pending', counter_of uuid, depth int not null default 0, expires_at timestamptz not null, responded_at timestamptz, created_at timestamptz not null default now());
create table public.mp_user_blocks(blocker_id uuid not null default auth.uid() references auth.users(id), blocked_id uuid not null references auth.users(id), created_at timestamptz not null default now(), primary key (blocker_id, blocked_id), check (blocker_id <> blocked_id));
create table public.mp_badges(id uuid primary key default gen_random_uuid(), seller_id uuid references public.mp_seller_profiles(user_id) on delete cascade, listing_id uuid references public.mp_listings(id) on delete cascade, badge text not null, approved_by uuid, approved_at timestamptz not null default now(), revoked_at timestamptz);
create table public.mp_scam_flags(id uuid primary key default gen_random_uuid(), listing_id uuid references public.mp_listings(id) on delete cascade, seller_id uuid, flag text not null, detail jsonb, status text not null default 'open', created_at timestamptz not null default now());
create table public.mp_device_blocks(device_hash text primary key, city_id uuid, reason text, blocked_by uuid, blocked_at timestamptz not null default now());
create table public.mp_unlocks(id uuid primary key default gen_random_uuid(), offer_id uuid not null unique, listing_id uuid not null, buyer_id uuid not null, amount numeric not null, status text not null default 'created');
create table public.mp_ratings(offer_id uuid primary key, listing_id uuid not null, seller_id uuid not null, buyer_id uuid not null, stars int not null, comment text, created_at timestamptz not null default now());

create or replace function public.mp_can_moderate(p_city_id uuid) returns boolean language sql stable security definer as $$ select current_setting('test.moderator', true) = 'on' $$;
alter table public.mp_listings enable row level security;
alter table public.mp_seller_profiles enable row level security;
alter table public.mp_offers enable row level security;
create policy mp_listings_read on public.mp_listings for select using (status = 'live' or seller_id = (select auth.uid()) or public.mp_can_moderate(city_id));
create policy mp_listings_update_own on public.mp_listings for update to authenticated using (seller_id = (select auth.uid()) and status in ('draft','pending_review','live','rejected')) with check (seller_id = (select auth.uid()));
grant select (review_reason,attributes,category_id,city_id,created_at,deposit,description,expires_at,featured_until,id,last_confirmed_at,lat,lng,locality,needs_confirmation,price,price_period,published_at,seller_id,seller_name,seller_rating,seller_rating_count,seller_verified,sold_at,status,title,updated_at,condition) on public.mp_listings to anon, authenticated;
grant update (deposit,title,attributes,locality,condition,description,price,price_period) on public.mp_listings to authenticated;
grant select on public.mp_categories to anon, authenticated;

create or replace function public.mp_settings_for(p_city_id uuid) returns public.mp_settings language plpgsql security definer set search_path to 'public' as $f$
declare s public.mp_settings;
begin
  select * into s from public.mp_settings where city_id = p_city_id;
  if not found then insert into public.mp_settings(city_id) values (p_city_id) on conflict do nothing; select * into s from public.mp_settings where city_id = p_city_id; end if;
  return s;
end $f$;
create or replace function public.mp_add_flag(p_listing uuid, p_seller uuid, p_flag text, p_detail jsonb) returns void language sql security definer as $$
  insert into public.mp_scam_flags(listing_id, seller_id, flag, detail) values (p_listing, p_seller, p_flag, p_detail) $$;
-- the live mp_nearby_listings / mp_track_view / mp_get_contact exist before the migration; stubs keep DROP happy
create or replace function public.mp_nearby_listings(p_city_id uuid, p_lat numeric DEFAULT NULL, p_lng numeric DEFAULT NULL, p_radius_km numeric DEFAULT 10, p_category_id uuid DEFAULT NULL, p_query text DEFAULT '', p_sort text DEFAULT 'nearest', p_limit integer DEFAULT 20, p_offset integer DEFAULT 0)
returns table(id uuid) language sql as $$ select null::uuid where false $$;
create or replace function public.mp_daily_sweep() returns void language sql as $$ select $$;
grant select on public.notifications to authenticated;
alter table public.mp_user_blocks enable row level security;
create policy mp_user_blocks_own on public.mp_user_blocks for all to authenticated using (blocker_id = (select auth.uid())) with check (blocker_id = (select auth.uid()));
grant select, delete on public.mp_user_blocks to authenticated;
grant insert (blocked_id) on public.mp_user_blocks to authenticated;

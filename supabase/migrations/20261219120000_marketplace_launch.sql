-- =====================================================================================================================
-- Marketplace launch: Jobs Apply flow, filters, location privacy, lighter seller onboarding, expiry pings, seller card.
--
-- Applied to the live project on 19 Dec 2026 (as two Supabase migrations: marketplace_launch_part1 and _part2), after the owner said yes.
-- Everything here is additive or replaces marketplace (mp_*) functions only. No data is changed, and the marketplace
-- stays OFF in every city (mp_settings.marketplace_enabled is not touched).
-- Tested on a local Postgres copy of the mp_* schema (see supabase/tests/marketplace_launch_test.sql).
-- =====================================================================================================================

begin;

-- ---------------------------------------------------------------------------------------------------------------------
-- 1. New city settings (City Admin can change them through mp_admin_update_settings)
-- ---------------------------------------------------------------------------------------------------------------------
alter table public.mp_settings
  add column if not exists seller_review_hours int not null default 24 check (seller_review_hours between 1 and 168),
  add column if not exists seller_auto_verify boolean not null default false,
  add column if not exists require_listing_video boolean not null default false,
  add column if not exists require_place_selfie boolean not null default false,
  add column if not exists expiry_warn_days int not null default 3 check (expiry_warn_days between 1 and 14);

-- mp_settings uses column grants; the app reads these new ones.
grant select (seller_review_hours, seller_auto_verify, require_listing_video, require_place_selfie, expiry_warn_days)
  on public.mp_settings to anon, authenticated;

-- ---------------------------------------------------------------------------------------------------------------------
-- 2. Location privacy: the public sees a point snapped to a ~500 m grid, never the exact house.
--    The exact point stays in lat/lng for server functions, the seller and moderators (mp_listing_private has the
--    device point too). A buyer gets the exact point only after the seller accepts the offer (mp_offer_location).
-- ---------------------------------------------------------------------------------------------------------------------
alter table public.mp_listings
  add column if not exists lat_public numeric generated always as (round(lat / 0.005) * 0.005) stored,
  add column if not exists lng_public numeric generated always as (round(lng / 0.005) * 0.005) stored;

revoke select on public.mp_listings from anon, authenticated;
revoke select (lat, lng) on public.mp_listings from anon, authenticated;
grant select (id, seller_id, city_id, category_id, title, description, price, price_period, deposit, condition, locality,
              attributes, status, review_reason, seller_name, seller_verified, needs_confirmation, last_confirmed_at,
              published_at, expires_at, sold_at, created_at, updated_at, seller_rating, seller_rating_count, featured_until,
              lat_public, lng_public)
  on public.mp_listings to anon, authenticated;

-- A seller may only edit while the post is in one of these states, and may never move it into another state by hand
-- (status itself has no update grant today; this keeps it safe if a wider grant is ever added).
drop policy if exists mp_listings_update_own on public.mp_listings;
create policy mp_listings_update_own on public.mp_listings for update to authenticated
  using (seller_id = (select auth.uid()) and status in ('draft', 'pending_review', 'live', 'rejected'))
  with check (seller_id = (select auth.uid()) and status in ('draft', 'pending_review', 'live', 'rejected'));

-- Exact point of the post for the two sides of an accepted offer (same fee rule as the phone number).
create or replace function public.mp_offer_location(p_offer_id uuid)
returns table(lat numeric, lng numeric, locality text)
language plpgsql stable security definer set search_path to 'public' as $$
declare v_uid uuid := auth.uid(); o public.mp_offers; l public.mp_listings; s public.mp_settings;
begin
  if v_uid is null then raise exception 'AUTH_REQUIRED'; end if;
  select * into o from public.mp_offers where id = p_offer_id;
  if not found or o.status <> 'accepted' then raise exception 'OFFER_NOT_ACCEPTED'; end if;
  select * into l from public.mp_listings where id = o.listing_id;
  if v_uid = o.buyer_id then
    s := public.mp_settings_for(l.city_id);
    if s.contact_unlock_enabled and s.contact_unlock_amount > 0
       and not exists (select 1 from public.mp_unlocks u where u.offer_id = o.id and u.buyer_id = v_uid and u.status = 'paid') then
      raise exception 'UNLOCK_PAYMENT_REQUIRED';
    end if;
  elsif v_uid <> l.seller_id then
    raise exception 'NOT_ALLOWED';
  end if;
  return query select l.lat, l.lng, l.locality;
end $$;

-- ---------------------------------------------------------------------------------------------------------------------
-- 3. Jobs: people apply (no price offers). The employer sees applicants with their phone and can shortlist.
-- ---------------------------------------------------------------------------------------------------------------------
create table if not exists public.mp_applications (
  id uuid primary key default gen_random_uuid(),
  listing_id uuid not null references public.mp_listings(id) on delete cascade,
  applicant_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  name text not null check (char_length(name) between 2 and 80),
  phone text not null check (phone ~ '^[0-9]{10,15}$'),
  experience text check (experience is null or char_length(experience) <= 40),
  note text check (note is null or char_length(note) <= 300),
  status text not null default 'applied' check (status in ('applied', 'shortlisted', 'rejected', 'hired', 'withdrawn')),
  seen_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  unique (listing_id, applicant_id)
);
create index if not exists mp_applications_listing_idx on public.mp_applications(listing_id, created_at desc);
create index if not exists mp_applications_applicant_idx on public.mp_applications(applicant_id, created_at desc);

alter table public.mp_applications enable row level security;
drop policy if exists mp_applications_read on public.mp_applications;
create policy mp_applications_read on public.mp_applications for select to authenticated
  using (applicant_id = (select auth.uid())
         or exists (select 1 from public.mp_listings l where l.id = mp_applications.listing_id
                    and (l.seller_id = (select auth.uid()) or public.mp_can_moderate(l.city_id))));
-- reads only; every write goes through the functions below
revoke all on public.mp_applications from anon, authenticated;
grant select on public.mp_applications to authenticated;

drop trigger if exists mp_applications_updated on public.mp_applications;
create trigger mp_applications_updated before update on public.mp_applications
  for each row execute function public.set_updated_at();

create or replace function public.mp_clean_phone(p text) returns text
language sql immutable set search_path to 'public' as $$
  select case
    when p is null then null
    when length(regexp_replace(p, '\D', '', 'g')) = 12 and regexp_replace(p, '\D', '', 'g') like '91%'
      then right(regexp_replace(p, '\D', '', 'g'), 10)
    else nullif(regexp_replace(p, '\D', '', 'g'), '')
  end
$$;

create or replace function public.mp_apply_job(p_listing_id uuid, p_name text, p_phone text default null,
                                               p_experience text default null, p_note text default null)
returns uuid
language plpgsql security definer set search_path to 'public' as $$
declare v_uid uuid := auth.uid(); l public.mp_listings; v_kind text; v_phone text; v_id uuid; v_old public.mp_applications; v_recent int;
begin
  if v_uid is null then raise exception 'AUTH_REQUIRED'; end if;
  select * into l from public.mp_listings where id = p_listing_id and status = 'live';
  if not found then raise exception 'LISTING_NOT_AVAILABLE'; end if;
  select listing_kind into v_kind from public.mp_categories where id = l.category_id;
  if v_kind is distinct from 'job' then raise exception 'NOT_A_JOB'; end if;
  if l.seller_id = v_uid then raise exception 'OWN_LISTING'; end if;
  if exists (select 1 from public.mp_user_blocks b
             where (b.blocker_id = v_uid and b.blocked_id = l.seller_id) or (b.blocker_id = l.seller_id and b.blocked_id = v_uid)) then
    raise exception 'BLOCKED';
  end if;
  if char_length(btrim(coalesce(p_name, ''))) < 2 then raise exception 'NAME_REQUIRED'; end if;

  v_phone := coalesce(public.mp_clean_phone(nullif(btrim(p_phone), '')),
                      public.mp_clean_phone((select u.phone from auth.users u where u.id = v_uid)),
                      public.mp_clean_phone((select p.phone from public.profiles p where p.id = v_uid)));
  if v_phone is null or v_phone !~ '^[0-9]{10,15}$' then raise exception 'PHONE_REQUIRED'; end if;

  select count(*) into v_recent from public.mp_applications
   where applicant_id = v_uid and created_at > now() - interval '24 hours';
  if v_recent >= 30 then raise exception 'TOO_MANY_APPLICATIONS'; end if;

  select * into v_old from public.mp_applications where listing_id = l.id and applicant_id = v_uid;
  if found then
    if v_old.status <> 'withdrawn' then raise exception 'ALREADY_APPLIED'; end if;
    update public.mp_applications set status = 'applied', name = left(btrim(p_name), 80), phone = v_phone,
        experience = nullif(left(btrim(coalesce(p_experience, '')), 40), ''), note = nullif(left(btrim(coalesce(p_note, '')), 300), ''),
        seen_at = null, created_at = now()
      where id = v_old.id;
    return v_old.id;
  end if;

  insert into public.mp_applications(listing_id, applicant_id, name, phone, experience, note)
  values (l.id, v_uid, left(btrim(p_name), 80), v_phone,
          nullif(left(btrim(coalesce(p_experience, '')), 40), ''), nullif(left(btrim(coalesce(p_note, '')), 300), ''))
  returning id into v_id;
  return v_id;
end $$;

create or replace function public.mp_withdraw_application(p_id uuid)
returns void
language plpgsql security definer set search_path to 'public' as $$
declare v_uid uuid := auth.uid();
begin
  if v_uid is null then raise exception 'AUTH_REQUIRED'; end if;
  update public.mp_applications set status = 'withdrawn'
   where id = p_id and applicant_id = v_uid and status in ('applied', 'shortlisted');
  if not found then raise exception 'APPLICATION_CLOSED'; end if;
end $$;

create or replace function public.mp_set_application_status(p_id uuid, p_status text)
returns void
language plpgsql security definer set search_path to 'public' as $$
declare v_uid uuid := auth.uid(); a public.mp_applications; l public.mp_listings;
begin
  if v_uid is null then raise exception 'AUTH_REQUIRED'; end if;
  if p_status not in ('applied', 'shortlisted', 'rejected', 'hired') then raise exception 'BAD_STATUS'; end if;
  select * into a from public.mp_applications where id = p_id;
  if not found then raise exception 'APPLICATION_NOT_FOUND'; end if;
  select * into l from public.mp_listings where id = a.listing_id;
  if l.seller_id <> v_uid and not coalesce(public.mp_can_moderate(l.city_id), false) then raise exception 'NOT_ALLOWED'; end if;
  if a.status = 'withdrawn' then raise exception 'APPLICATION_CLOSED'; end if;
  update public.mp_applications set status = p_status, seen_at = coalesce(seen_at, now()) where id = p_id;
end $$;

-- The employer's list for one job, newest first. Marks them seen.
create or replace function public.mp_job_applicants(p_listing_id uuid)
returns table(id uuid, name text, phone text, experience text, note text, status text, is_new boolean, created_at timestamptz)
language plpgsql security definer set search_path to 'public' as $$
declare v_uid uuid := auth.uid(); l public.mp_listings;
begin
  if v_uid is null then raise exception 'AUTH_REQUIRED'; end if;
  select * into l from public.mp_listings where mp_listings.id = p_listing_id;
  if not found then raise exception 'LISTING_NOT_FOUND'; end if;
  if l.seller_id <> v_uid and not coalesce(public.mp_can_moderate(l.city_id), false) then raise exception 'NOT_ALLOWED'; end if;
  return query
    select a.id, a.name, a.phone, a.experience, a.note, a.status, a.seen_at is null, a.created_at
    from public.mp_applications a
    where a.listing_id = p_listing_id and a.status <> 'withdrawn'
    order by case a.status when 'shortlisted' then 0 when 'applied' then 1 when 'hired' then 2 else 3 end, a.created_at desc;
  if l.seller_id = v_uid then
    update public.mp_applications a set seen_at = now() where a.listing_id = p_listing_id and a.seen_at is null and a.status <> 'withdrawn';
  end if;
end $$;

-- Counts for the employer's own jobs (My listings shows "5 applied, 2 new").
create or replace function public.mp_job_applicant_counts()
returns table(listing_id uuid, total bigint, new_count bigint)
language sql stable security definer set search_path to 'public' as $$
  select a.listing_id, count(*), count(*) filter (where a.seen_at is null)
  from public.mp_applications a join public.mp_listings l on l.id = a.listing_id
  where l.seller_id = auth.uid() and a.status <> 'withdrawn'
  group by a.listing_id
$$;

-- The job seeker's own applications. The employer's phone shows once they shortlist or hire.
create or replace function public.mp_my_applications()
returns table(id uuid, listing_id uuid, title text, employer_name text, salary numeric, price_period text, locality text,
              listing_status text, status text, employer_phone text, created_at timestamptz)
language sql stable security definer set search_path to 'public' as $$
  select a.id, a.listing_id, l.title, coalesce(sp.display_name, l.seller_name), l.price, l.price_period, l.locality,
         l.status, a.status,
         case when a.status in ('shortlisted', 'hired') then coalesce(pr.whatsapp, pr.phone) end,
         a.created_at
  from public.mp_applications a
  join public.mp_listings l on l.id = a.listing_id
  left join public.mp_seller_profiles sp on sp.user_id = l.seller_id
  left join public.mp_seller_private pr on pr.user_id = l.seller_id
  where a.applicant_id = auth.uid()
  order by a.created_at desc
  limit 100
$$;

create or replace function public.trg_mp_application_notify()
returns trigger
language plpgsql security definer set search_path to 'public' as $$
declare l public.mp_listings;
begin
  select * into l from public.mp_listings where id = new.listing_id;
  if not found then return new; end if;
  if tg_op = 'INSERT' or (tg_op = 'UPDATE' and old.status = 'withdrawn' and new.status = 'applied') then
    perform public.create_user_notification(l.seller_id, 'customer', 'New job application: ' || left(new.name, 40),
      left(new.name, 40) || ' applied for "' || left(l.title, 60) || '". Open My listings to call them.',
      jsonb_build_object('type', 'market_job_applied', 'listing_id', new.listing_id, 'application_id', new.id));
  elsif tg_op = 'UPDATE' and new.status is distinct from old.status then
    if new.status = 'shortlisted' then
      perform public.create_user_notification(new.applicant_id, 'customer', 'You are shortlisted!',
        'The employer shortlisted you for "' || left(l.title, 60) || '". Open My applications to call them.',
        jsonb_build_object('type', 'market_job_status', 'listing_id', new.listing_id, 'application_id', new.id, 'status', new.status));
    elsif new.status = 'hired' then
      perform public.create_user_notification(new.applicant_id, 'customer', 'You got the job!',
        'The employer marked you as hired for "' || left(l.title, 60) || '".',
        jsonb_build_object('type', 'market_job_status', 'listing_id', new.listing_id, 'application_id', new.id, 'status', new.status));
    elsif new.status = 'rejected' then
      perform public.create_user_notification(new.applicant_id, 'customer', 'Application update',
        'The employer has picked other people for "' || left(l.title, 60) || '". Keep applying, new jobs come every day.',
        jsonb_build_object('type', 'market_job_status', 'listing_id', new.listing_id, 'application_id', new.id, 'status', new.status));
    end if;
  end if;
  return new;
exception when others then
  return new;
end $$;

drop trigger if exists mp_application_notify on public.mp_applications;
create trigger mp_application_notify after insert or update of status on public.mp_applications
  for each row execute function public.trg_mp_application_notify();

-- Price offers do not make sense on a job post: people apply instead.
create or replace function public.trg_mp_offer_not_on_jobs()
returns trigger
language plpgsql security definer set search_path to 'public' as $$
begin
  if exists (select 1 from public.mp_listings l join public.mp_categories c on c.id = l.category_id
             where l.id = new.listing_id and c.listing_kind = 'job') then
    raise exception 'USE_APPLY';
  end if;
  return new;
end $$;
drop trigger if exists mp_offer_not_on_jobs on public.mp_offers;
create trigger mp_offer_not_on_jobs before insert on public.mp_offers
  for each row execute function public.trg_mp_offer_not_on_jobs();

-- ---------------------------------------------------------------------------------------------------------------------
-- 4. Browse with filters. Same name and old arguments, so older app builds keep working; new optional arguments:
--    price range, details (attributes) and who posted (owner / broker / employer / individual).
--    Distance is measured to the public point, so it cannot be used to find the exact house.
-- ---------------------------------------------------------------------------------------------------------------------
drop function if exists public.mp_nearby_listings(uuid, numeric, numeric, numeric, uuid, text, text, integer, integer);
create or replace function public.mp_nearby_listings(
  p_city_id uuid, p_lat numeric default null, p_lng numeric default null, p_radius_km numeric default 10,
  p_category_id uuid default null, p_query text default '', p_sort text default 'nearest',
  p_limit integer default 20, p_offset integer default 0,
  p_min_price numeric default null, p_max_price numeric default null, p_attrs jsonb default null, p_seller_type text default null)
returns table(id uuid, title text, price numeric, price_period text, condition text, locality text, category_id uuid,
              category_name text, seller_name text, seller_verified boolean, distance_km numeric, cover_bucket text,
              cover_path text, has_video boolean, published_at timestamptz, last_confirmed_at timestamptz,
              needs_confirmation boolean, badges text[], total_count bigint, lat numeric, lng numeric, featured boolean,
              seller_rating numeric, seller_rating_count integer, seller_type text, photo_count integer, listing_kind text)
language plpgsql stable security definer set search_path to 'public' as $$
declare v_dlat numeric; v_dlng numeric; v_q text := btrim(coalesce(p_query, '')); v_me uuid := auth.uid();
        v_attrs jsonb := case when jsonb_typeof(p_attrs) = 'object' then p_attrs else '{}'::jsonb end;
begin
  if p_lat is not null and p_lng is not null then
    v_dlat := (p_radius_km + 1) / 111.0;
    v_dlng := (p_radius_km + 1) / (111.0 * greatest(cos(radians(p_lat)), 0.01));
  end if;
  return query
  with cand as (
    select l.*, c.name_en as cat_name, c.listing_kind as cat_kind, sp.seller_type as s_type,
           case when p_lat is not null and p_lng is not null
                then round(public.haversine_km(p_lat, p_lng, l.lat_public, l.lng_public), 1) end as dist
    from public.mp_listings l
    join public.mp_categories c on c.id = l.category_id
    left join public.mp_seller_profiles sp on sp.user_id = l.seller_id
    where l.status = 'live' and l.city_id = p_city_id
      and (p_lat is null or p_lng is null or
           (l.lat_public between p_lat - v_dlat and p_lat + v_dlat and l.lng_public between p_lng - v_dlng and p_lng + v_dlng))
      and (p_category_id is null or l.category_id = p_category_id or c.parent_id = p_category_id)
      and (v_q = '' or l.title ilike '%' || v_q || '%' or coalesce(l.description, '') ilike '%' || v_q || '%'
           or coalesce(l.locality, '') ilike '%' || v_q || '%')
      and (p_min_price is null or l.price >= p_min_price)
      and (p_max_price is null or l.price <= p_max_price)
      and (p_seller_type is null or btrim(p_seller_type) = '' or sp.seller_type = p_seller_type)
      and not exists (
        select 1 from jsonb_each(v_attrs) fa
        where not (
          case jsonb_typeof(fa.value)
            when 'array' then (jsonb_array_length(fa.value) = 0 or exists (
                   select 1 from jsonb_array_elements_text(fa.value) v(val) where lower(l.attributes ->> fa.key) = lower(v.val)))
            when 'null' then true
            else coalesce(lower(l.attributes ->> fa.key) = lower(fa.value #>> '{}'), false)
          end))
      and (v_me is null or not exists (select 1 from public.mp_user_blocks b where b.blocker_id = v_me and b.blocked_id = l.seller_id))
  ), f as (
    select * from cand where (p_lat is null or p_lng is null or dist <= p_radius_km)
  )
  select f.id, f.title, f.price, f.price_period, f.condition, f.locality,
         f.category_id, f.cat_name, f.seller_name, f.seller_verified, f.dist,
         cv.storage_bucket, cv.storage_path,
         exists (select 1 from public.mp_listing_media m where m.listing_id = f.id and m.kind = 'video'),
         f.published_at, f.last_confirmed_at, f.needs_confirmation,
         (select coalesce(array_agg(distinct b.badge), '{}'::text[]) from public.mp_badges b
           where b.revoked_at is null and (b.seller_id = f.seller_id or b.listing_id = f.id)),
         count(*) over (),
         f.lat_public, f.lng_public, coalesce(f.featured_until > now(), false), f.seller_rating, f.seller_rating_count,
         f.s_type,
         (select count(*)::int from public.mp_listing_media m where m.listing_id = f.id and m.kind = 'photo'),
         f.cat_kind
  from f
  left join lateral (
    select m.storage_bucket, m.storage_path from public.mp_listing_media m
    where m.listing_id = f.id and m.kind = 'photo' order by m.sort_order, m.created_at limit 1
  ) cv on true
  order by
    case when f.featured_until > now() then 0 else 1 end,
    case when p_sort = 'nearest' then f.dist end asc nulls last,
    case when p_sort = 'price_low' then f.price end asc,
    case when p_sort = 'price_high' then f.price end desc,
    f.published_at desc
  limit least(greatest(coalesce(p_limit, 20), 1), 50) offset greatest(coalesce(p_offset, 0), 0);
end $$;
revoke all on function public.mp_nearby_listings(uuid, numeric, numeric, numeric, uuid, text, text, integer, integer, numeric, numeric, jsonb, text) from public;
grant execute on function public.mp_nearby_listings(uuid, numeric, numeric, numeric, uuid, text, text, integer, integer, numeric, numeric, jsonb, text) to anon, authenticated;

-- ---------------------------------------------------------------------------------------------------------------------
-- 5. Views are counted only for signed-in people (a made-up phone id could inflate them before).
-- ---------------------------------------------------------------------------------------------------------------------
create or replace function public.mp_track_view(p_listing_id uuid, p_device text default null)
returns void
language plpgsql security definer set search_path to 'public' as $$
declare v_uid uuid := auth.uid();
begin
  if v_uid is null then return; end if;
  insert into public.mp_listing_views(listing_id, viewer_key)
  select l.id, v_uid::text from public.mp_listings l
   where l.id = p_listing_id and l.status = 'live' and l.seller_id <> v_uid
  on conflict do nothing;
end $$;

-- ---------------------------------------------------------------------------------------------------------------------
-- 6. Lighter seller onboarding. The selfie video is optional; a city can verify sellers at once (seller_auto_verify),
--    and the listing video and selfie-at-the-place are city settings (off by default). 2 photos (1 for a job) stay
--    required, and the 5 km rule, scam keywords and duplicate-photo checks are unchanged.
-- ---------------------------------------------------------------------------------------------------------------------
create or replace function public.mp_submit_seller(p_city_id uuid, p_display_name text, p_seller_type text,
                                                   p_selfie_video_path text, p_id_proof_path text, p_phone text default null)
returns text
language plpgsql security definer set search_path to 'public' as $$
declare v_uid uuid := auth.uid(); v_phone text; v_status text; s public.mp_settings; v_new text;
begin
  if v_uid is null then raise exception 'AUTH_REQUIRED'; end if;
  if not exists (select 1 from public.cities where id = p_city_id) then raise exception 'CITY_NOT_FOUND'; end if;
  if char_length(btrim(coalesce(p_display_name, ''))) < 2 then raise exception 'NAME_REQUIRED'; end if;
  if nullif(p_selfie_video_path, '') is not null and split_part(p_selfie_video_path, '/', 1) <> v_uid::text then raise exception 'BAD_PATH'; end if;
  if p_id_proof_path is not null and split_part(p_id_proof_path, '/', 1) <> v_uid::text then raise exception 'BAD_PATH'; end if;

  v_phone := coalesce(nullif((select u.phone from auth.users u where u.id = v_uid), ''),
                      nullif((select p.phone from public.profiles p where p.id = v_uid), ''),
                      nullif(p_phone, ''));
  if v_phone is null or char_length(v_phone) < 10 then raise exception 'PHONE_REQUIRED'; end if;

  select status into v_status from public.mp_seller_profiles where user_id = v_uid;
  if v_status = 'blocked' then raise exception 'SELLER_BLOCKED'; end if;

  s := public.mp_settings_for(p_city_id);
  v_new := case when v_status = 'verified' or s.seller_auto_verify then 'verified' else 'pending' end;

  insert into public.mp_seller_profiles(user_id, city_id, display_name, seller_type, selfie_video_path, id_proof_path, submitted_at, status)
  values (v_uid, p_city_id, btrim(p_display_name), coalesce(p_seller_type, 'individual'),
          nullif(p_selfie_video_path, ''), p_id_proof_path, now(), v_new)
  on conflict (user_id) do update set
      display_name = excluded.display_name,
      seller_type = excluded.seller_type,
      selfie_video_path = coalesce(excluded.selfie_video_path, public.mp_seller_profiles.selfie_video_path),
      id_proof_path = coalesce(excluded.id_proof_path, public.mp_seller_profiles.id_proof_path),
      submitted_at = now(),
      status = excluded.status;

  insert into public.mp_seller_private(user_id, phone, whatsapp)
  values (v_uid, v_phone, v_phone)
  on conflict (user_id) do update set phone = excluded.phone;

  return (select status from public.mp_seller_profiles where user_id = v_uid);
end $$;

create or replace function public.mp_publish_listing(p_listing_id uuid)
returns text
language plpgsql security definer set search_path to 'public' as $$
declare
  v_uid uuid := auth.uid();
  l public.mp_listings; sp public.mp_seller_profiles; cat public.mp_categories;
  s public.mp_settings; lp public.mp_listing_private;
  v_photos int; v_selfies int; v_active int; v_flags int := 0; v_text text; k text;
  v_manual boolean := false; v_final text;
begin
  if v_uid is null then raise exception 'AUTH_REQUIRED'; end if;
  select * into l from public.mp_listings where id = p_listing_id and seller_id = v_uid for update;
  if not found then raise exception 'LISTING_NOT_FOUND'; end if;
  if l.status not in ('draft','rejected') then raise exception 'ALREADY_PUBLISHED'; end if;

  select * into sp from public.mp_seller_profiles where user_id = v_uid;
  if sp.status <> 'verified' then raise exception 'SELLER_NOT_VERIFIED'; end if;

  s := public.mp_settings_for(l.city_id);
  if not s.marketplace_enabled then raise exception 'MARKETPLACE_OFF'; end if;

  select * into cat from public.mp_categories where id = l.category_id;
  if not cat.is_active then raise exception 'CATEGORY_OFF'; end if;
  if cat.listing_kind = 'item' and l.price < cat.min_price then raise exception 'PRICE_TOO_LOW'; end if;

  select * into lp from public.mp_listing_private where listing_id = l.id;
  if lp.posted_device_hash is not null
     and exists (select 1 from public.mp_device_blocks where device_hash = lp.posted_device_hash) then
    raise exception 'DEVICE_BLOCKED';
  end if;

  select count(*) filter (where kind = 'photo'), count(*) filter (where kind = 'selfie')
    into v_photos, v_selfies from public.mp_listing_media where listing_id = l.id;
  if v_photos < 1 then raise exception 'PHOTO_REQUIRED'; end if;
  if s.require_place_selfie and v_selfies < 1 then raise exception 'SELFIE_REQUIRED'; end if;

  select count(*) into v_active from public.mp_listings
    where seller_id = v_uid and status in ('live','pending_review');
  if v_active >= s.max_active_listings then raise exception 'LISTING_LIMIT'; end if;

  v_text := lower(coalesce(l.title, '') || ' ' || coalesce(l.description, ''));

  foreach k in array s.banned_keywords loop
    if btrim(k) <> '' and position(lower(k) in v_text) > 0 then raise exception 'BANNED_ITEM'; end if;
  end loop;

  foreach k in array s.scam_keywords loop
    if btrim(k) <> '' and position(lower(k) in v_text) > 0 then
      perform public.mp_add_flag(l.id, v_uid, 'keyword', jsonb_build_object('keyword', k));
      v_flags := v_flags + 1;
    end if;
  end loop;

  if lp.location_flag = 'mock' then
    perform public.mp_add_flag(l.id, v_uid, 'mock_location', null); v_flags := v_flags + 1;
  elsif lp.location_flag = 'far' then
    perform public.mp_add_flag(l.id, v_uid, 'far_location', jsonb_build_object('km', lp.post_distance_km)); v_flags := v_flags + 1;
  end if;

  if exists (
    select 1 from public.mp_seller_private a
    join public.mp_seller_private b on b.phone = a.phone and b.user_id <> a.user_id
    where a.user_id = v_uid) then
    perform public.mp_add_flag(l.id, v_uid, 'repeat_phone', null); v_flags := v_flags + 1;
  end if;

  if exists (
    select 1 from public.mp_listing_media m1
    join public.mp_listing_media m2 on m2.sha256 = m1.sha256 and m2.listing_id <> m1.listing_id
    join public.mp_listings l2 on l2.id = m2.listing_id and l2.seller_id <> v_uid
    where m1.listing_id = l.id and m1.kind = 'photo' and m2.kind = 'photo' and m1.sha256 is not null) then
    perform public.mp_add_flag(l.id, v_uid, 'duplicate_image', null); v_flags := v_flags + 1;
  end if;

  if cat.requires_ownership_proof and not exists (
      select 1 from public.mp_badges where seller_id = v_uid and badge = 'ownership_proof' and revoked_at is null) then
    v_manual := true;
  end if;

  if s.auto_approve_enabled and v_flags = 0 and not v_manual then
    v_final := 'live';
    update public.mp_listings set status = 'live', review_reason = null, seller_name = sp.display_name,
        seller_verified = true, published_at = now(), last_confirmed_at = now(), needs_confirmation = false,
        expires_at = now() + make_interval(days => s.listing_life_days)
      where id = l.id;
  else
    v_final := 'pending_review';
    update public.mp_listings set status = 'pending_review', review_reason = null, seller_name = sp.display_name,
        seller_verified = true where id = l.id;
  end if;
  return v_final;
end $$;

create or replace function public.trg_mp_listing_media_rules()
returns trigger
language plpgsql security definer set search_path to 'public' as $$
declare v_kind text; v_photos int; v_videos int; s public.mp_settings;
begin
  if old.status in ('draft','rejected') and new.status in ('live','pending_review') then
    if public.mp_can_moderate(new.city_id) then return new; end if;
    select listing_kind into v_kind from public.mp_categories where id = new.category_id;
    select count(*) filter (where kind = 'photo'), count(*) filter (where kind = 'video')
      into v_photos, v_videos from public.mp_listing_media where listing_id = new.id;
    if v_photos < (case when v_kind = 'job' then 1 else 2 end) then raise exception 'PHOTOS_REQUIRED'; end if;
    s := public.mp_settings_for(new.city_id);
    if s.require_listing_video and v_kind is distinct from 'job' and v_videos < 1 then raise exception 'VIDEO_REQUIRED'; end if;
    if new.status = 'live' and exists (select 1 from public.mp_scam_flags f where f.listing_id = new.id and f.status = 'open') then
      new.status := 'pending_review';
    end if;
  end if;
  return new;
end $$;

-- ---------------------------------------------------------------------------------------------------------------------
-- 7. Seller card on the post page, and the list of sellers I blocked (names are not public otherwise).
-- ---------------------------------------------------------------------------------------------------------------------
create or replace function public.mp_seller_card(p_seller_id uuid)
returns table(display_name text, seller_type text, verified boolean, member_since timestamptz, rating_avg numeric,
              rating_count integer, live_posts bigint, sold_posts bigint, badges text[])
language sql stable security definer set search_path to 'public' as $$
  select sp.display_name, sp.seller_type, sp.status = 'verified', sp.created_at, sp.rating_avg, sp.rating_count,
         (select count(*) from public.mp_listings l where l.seller_id = sp.user_id and l.status = 'live'),
         (select count(*) from public.mp_listings l where l.seller_id = sp.user_id and l.status = 'sold'),
         (select coalesce(array_agg(distinct b.badge), '{}'::text[]) from public.mp_badges b
           where b.seller_id = sp.user_id and b.revoked_at is null)
  from public.mp_seller_profiles sp
  where sp.user_id = p_seller_id and sp.status in ('verified', 'pending')
    and exists (select 1 from public.mp_listings l where l.seller_id = sp.user_id and l.status in ('live', 'sold'))
$$;

create or replace function public.mp_my_blocks()
returns table(blocked_id uuid, display_name text, created_at timestamptz)
language sql stable security definer set search_path to 'public' as $$
  select b.blocked_id, coalesce(sp.display_name, 'Seller'), b.created_at
  from public.mp_user_blocks b left join public.mp_seller_profiles sp on sp.user_id = b.blocked_id
  where b.blocker_id = auth.uid()
  order by b.created_at desc
$$;

-- ---------------------------------------------------------------------------------------------------------------------
-- 8. Expiry and "still available?" reminders. The daily sweep now tells the seller (push + in-app):
--    - when a post needs a "still available" tap, - a few days before it expires, - when it is hidden or expired.
--    mp_renew_listing puts an expired or soon-to-expire post back for another full period.
-- ---------------------------------------------------------------------------------------------------------------------
create or replace function public.mp_daily_sweep()
returns void
language plpgsql security definer set search_path to 'public' as $$
declare r record;
begin
  -- ask "still available?"
  for r in
    update public.mp_listings l set needs_confirmation = true
     where l.status = 'live' and not l.needs_confirmation
       and l.last_confirmed_at < now() - make_interval(days => coalesce(
            (select s.availability_ping_days from public.mp_settings s where s.city_id = l.city_id), 7))
    returning l.id, l.seller_id, l.title
  loop
    perform public.create_user_notification(r.seller_id, 'customer', 'Is it still available?',
      'Tap "Still available" on "' || left(r.title, 60) || '" so buyers keep seeing it.',
      jsonb_build_object('type', 'market_listing_ping', 'listing_id', r.id));
  end loop;

  -- hide posts nobody confirmed
  for r in
    update public.mp_listings l set status = 'hidden', review_reason = 'no_confirmation'
     where l.status = 'live'
       and l.last_confirmed_at < now() - make_interval(days => coalesce(
            (select s.availability_hide_days from public.mp_settings s where s.city_id = l.city_id), 14))
    returning l.id, l.seller_id, l.title
  loop
    perform public.create_user_notification(r.seller_id, 'customer', 'Your post is hidden',
      '"' || left(r.title, 60) || '" is hidden because nobody confirmed it is still available. Open Sell to post it again.',
      jsonb_build_object('type', 'market_listing_hidden', 'listing_id', r.id));
  end loop;

  -- warn a few days before the end (once: the window is one day wide and the sweep runs once a day)
  for r in
    select l.id, l.seller_id, l.title, l.expires_at from public.mp_listings l
     where l.status = 'live' and l.expires_at is not null
       and l.expires_at >= now() + make_interval(days => coalesce((select s.expiry_warn_days from public.mp_settings s where s.city_id = l.city_id), 3) - 1)
       and l.expires_at <  now() + make_interval(days => coalesce((select s.expiry_warn_days from public.mp_settings s where s.city_id = l.city_id), 3))
  loop
    perform public.create_user_notification(r.seller_id, 'customer', 'Your post ends soon',
      '"' || left(r.title, 60) || '" ends on ' || to_char(r.expires_at at time zone 'Asia/Kolkata', 'DD Mon') || '. Open Sell and tap Renew to keep it.',
      jsonb_build_object('type', 'market_listing_expiring', 'listing_id', r.id));
  end loop;

  -- expire
  for r in
    update public.mp_listings set status = 'expired'
     where status in ('live','hidden') and expires_at is not null and expires_at < now()
    returning id, seller_id, title
  loop
    perform public.create_user_notification(r.seller_id, 'customer', 'Your post has ended',
      '"' || left(r.title, 60) || '" has ended. Open Sell and tap Renew to post it again for free.',
      jsonb_build_object('type', 'market_listing_expired', 'listing_id', r.id));
  end loop;

  update public.mp_offers set status = 'expired', responded_at = now()
   where status = 'pending' and expires_at < now();
end $$;
revoke all on function public.mp_daily_sweep() from public, anon, authenticated;

create or replace function public.mp_renew_listing(p_listing_id uuid)
returns text
language plpgsql security definer set search_path to 'public' as $$
declare v_uid uuid := auth.uid(); l public.mp_listings; s public.mp_settings; sp public.mp_seller_profiles; v_active int;
begin
  if v_uid is null then raise exception 'AUTH_REQUIRED'; end if;
  select * into l from public.mp_listings where id = p_listing_id and seller_id = v_uid for update;
  if not found then raise exception 'LISTING_NOT_FOUND'; end if;
  select * into sp from public.mp_seller_profiles where user_id = v_uid;
  if sp.status <> 'verified' then raise exception 'SELLER_NOT_VERIFIED'; end if;
  s := public.mp_settings_for(l.city_id);
  if not s.marketplace_enabled then raise exception 'MARKETPLACE_OFF'; end if;
  -- moderators hid or rejected it: the seller cannot bring it back
  if l.status = 'hidden' and coalesce(l.review_reason, '') <> 'no_confirmation' then raise exception 'NOT_ALLOWED'; end if;
  if l.status not in ('live', 'expired', 'hidden') then raise exception 'NOT_ALLOWED'; end if;
  if l.status = 'live' and l.expires_at > now() + make_interval(days => s.expiry_warn_days) then raise exception 'NOT_YET'; end if;
  if l.status <> 'live' then
    select count(*) into v_active from public.mp_listings where seller_id = v_uid and status in ('live', 'pending_review');
    if v_active >= s.max_active_listings then raise exception 'LISTING_LIMIT'; end if;
  end if;
  update public.mp_listings set status = 'live', review_reason = null, needs_confirmation = false,
      last_confirmed_at = now(), expires_at = now() + make_interval(days => s.listing_life_days)
    where id = l.id;
  return 'live';
end $$;

-- ---------------------------------------------------------------------------------------------------------------------
-- 9. City Admin can change the new settings.
-- ---------------------------------------------------------------------------------------------------------------------
create or replace function public.mp_admin_update_settings(p_city_id uuid, p_patch jsonb)
returns public.mp_settings
language plpgsql security definer set search_path to 'public' as $$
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
    expiry_warn_days = coalesce((p_patch->>'expiry_warn_days')::int, expiry_warn_days),
    banner_title = case when p_patch ? 'banner_title' then nullif(btrim(left(p_patch->>'banner_title', 80)), '') else banner_title end,
    banner_subtitle = case when p_patch ? 'banner_subtitle' then nullif(btrim(left(p_patch->>'banner_subtitle', 140)), '') else banner_subtitle end,
    scam_keywords = case when p_patch ? 'scam_keywords'
        then array(select jsonb_array_elements_text(p_patch->'scam_keywords')) else scam_keywords end,
    banned_keywords = case when p_patch ? 'banned_keywords'
        then array(select jsonb_array_elements_text(p_patch->'banned_keywords')) else banned_keywords end
  where city_id = p_city_id;
  return public.mp_settings_for(p_city_id);
end $$;

-- ---------------------------------------------------------------------------------------------------------------------
-- 10. Who may call what
-- ---------------------------------------------------------------------------------------------------------------------
revoke all on function public.mp_apply_job(uuid, text, text, text, text) from public, anon;
revoke all on function public.mp_withdraw_application(uuid) from public, anon;
revoke all on function public.mp_set_application_status(uuid, text) from public, anon;
revoke all on function public.mp_job_applicants(uuid) from public, anon;
revoke all on function public.mp_job_applicant_counts() from public, anon;
revoke all on function public.mp_my_applications() from public, anon;
revoke all on function public.mp_offer_location(uuid) from public, anon;
revoke all on function public.mp_renew_listing(uuid) from public, anon;
revoke all on function public.mp_my_blocks() from public, anon;
revoke all on function public.mp_clean_phone(text) from public, anon, authenticated;
revoke all on function public.trg_mp_application_notify() from public, anon, authenticated;
revoke all on function public.trg_mp_offer_not_on_jobs() from public, anon, authenticated;
grant execute on function public.mp_apply_job(uuid, text, text, text, text) to authenticated;
grant execute on function public.mp_withdraw_application(uuid) to authenticated;
grant execute on function public.mp_set_application_status(uuid, text) to authenticated;
grant execute on function public.mp_job_applicants(uuid) to authenticated;
grant execute on function public.mp_job_applicant_counts() to authenticated;
grant execute on function public.mp_my_applications() to authenticated;
grant execute on function public.mp_offer_location(uuid) to authenticated;
grant execute on function public.mp_renew_listing(uuid) to authenticated;
grant execute on function public.mp_my_blocks() to authenticated;
revoke all on function public.mp_seller_card(uuid) from public;
grant execute on function public.mp_seller_card(uuid) to anon, authenticated;
revoke all on function public.mp_track_view(uuid, text) from public;
grant execute on function public.mp_track_view(uuid, text) to anon, authenticated;

commit;

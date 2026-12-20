-- Checks for 20261219120000_marketplace_launch.sql on a local Postgres:
--   createdb mp_test && psql -d mp_test -f supabase/tests/marketplace_local_baseline.sql \
--     -f supabase/migrations/20261219120000_marketplace_launch.sql -f supabase/tests/marketplace_launch_test.sql
-- Every check raises an error when it fails; the last line prints ALL MARKETPLACE CHECKS PASSED.
\set ON_ERROR_STOP on

-- the live database already has these triggers; the local baseline only has the functions
create trigger mp_listing_media_rules before update on public.mp_listings for each row execute function public.trg_mp_listing_media_rules();

create or replace function pg_temp.as_user(p uuid) returns void language plpgsql as $$
begin
  perform set_config('request.jwt.claim.sub', coalesce(p::text, ''), false);
  if p is null then execute 'set role anon'; else execute 'set role authenticated'; end if;
end $$;
create or replace function pg_temp.as_admin() returns void language plpgsql as $$
begin execute 'reset role'; perform set_config('request.jwt.claim.sub', '', false); end $$;
create or replace function pg_temp.expect_error(p_sql text, p_code text) returns void language plpgsql as $$
begin
  begin execute p_sql; exception when others then
    if position(p_code in sqlerrm) > 0 then return; end if;
    raise exception 'expected % but got: %', p_code, sqlerrm;
  end;
  raise exception 'expected % but the call worked: %', p_code, p_sql;
end $$;
create or replace function pg_temp.check(p_ok boolean, p_what text) returns void language plpgsql as $$
begin if p_ok is not true then raise exception 'CHECK FAILED: %', p_what; end if; end $$;
grant execute on all functions in schema pg_temp to anon, authenticated;

-- ---------------------------------------------------------------- seed
insert into public.cities values ('00000000-0000-0000-0000-0000000000c1', 'Sindhanur');
insert into auth.users values
  ('00000000-0000-0000-0000-00000000000a', '+919900000001'),  -- seller / employer
  ('00000000-0000-0000-0000-00000000000b', '+919900000002'),  -- buyer / job seeker
  ('00000000-0000-0000-0000-00000000000c', null),             -- second seller (auto verify)
  ('00000000-0000-0000-0000-00000000000d', '9900000004');      -- broker
insert into public.profiles values ('00000000-0000-0000-0000-00000000000b', 'Ravi', '9900000002'), ('00000000-0000-0000-0000-00000000000c', 'Asha', '9900000003');
insert into public.mp_settings(city_id, marketplace_enabled) values ('00000000-0000-0000-0000-0000000000c1', true);
insert into public.mp_categories(id, slug, name_en, listing_kind, is_active) values
  ('00000000-0000-0000-0000-0000000000f1', 'houses-rent', 'Houses for rent', 'property', true),
  ('00000000-0000-0000-0000-0000000000f2', 'jobs-shop', 'Shop jobs', 'job', true);

-- ---------------------------------------------------------------- 1. settings + seller onboarding
select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
select pg_temp.check(public.mp_submit_seller('00000000-0000-0000-0000-0000000000c1', 'Khaja Rentals', 'owner', null, null, null) = 'pending', 'seller without video is pending');
select pg_temp.expect_error($$select public.mp_submit_seller('00000000-0000-0000-0000-0000000000c1', 'X', 'owner', null, null, null)$$, 'NAME_REQUIRED');
select pg_temp.check((select seller_review_hours from public.mp_settings) = 24, 'app can read seller_review_hours');
select pg_temp.as_admin();
update public.mp_settings set seller_auto_verify = true;
select pg_temp.as_user('00000000-0000-0000-0000-00000000000c');
select pg_temp.check(public.mp_submit_seller('00000000-0000-0000-0000-0000000000c1', 'Asha Shop', 'employer', null, null, null) = 'verified', 'auto verify city verifies at once');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000d');
select pg_temp.check(public.mp_submit_seller('00000000-0000-0000-0000-0000000000c1', 'Broker Babu', 'broker', null, null, null) = 'verified', 'broker verified');
select pg_temp.as_admin();
update public.mp_settings set seller_auto_verify = false;
update public.mp_seller_profiles set status = 'verified' where user_id = '00000000-0000-0000-0000-00000000000a';
-- a verified seller stays verified when they edit their profile
select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
select pg_temp.check(public.mp_submit_seller('00000000-0000-0000-0000-0000000000c1', 'Khaja Rentals', 'owner', null, null, null) = 'verified', 'verified stays verified');

-- ---------------------------------------------------------------- 2. publish without video / selfie (city settings off)
select pg_temp.as_admin();
insert into public.mp_listings(id, seller_id, city_id, category_id, title, price, price_period, lat, lng, locality, attributes, status)
values ('00000000-0000-0000-0000-0000000000d1', '00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000c1', '00000000-0000-0000-0000-0000000000f1',
        '2 BHK house near bus stand', 6500, 'month', 15.771234, 76.756789, 'Gandhi Nagar', '{"bhk":"2 BHK","furnishing":"Semi furnished"}', 'draft');
insert into public.mp_listing_media(listing_id, kind, storage_bucket, storage_path, sort_order) values
  ('00000000-0000-0000-0000-0000000000d1', 'photo', 'mp-listing-media', '00000000-0000-0000-0000-00000000000a/1.jpg', 0);
select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
select pg_temp.expect_error($$select public.mp_publish_listing('00000000-0000-0000-0000-0000000000d1')$$, 'PHOTOS_REQUIRED');
select pg_temp.as_admin();
insert into public.mp_listing_media(listing_id, kind, storage_bucket, storage_path, sort_order) values
  ('00000000-0000-0000-0000-0000000000d1', 'photo', 'mp-listing-media', '00000000-0000-0000-0000-00000000000a/2.jpg', 1);
select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
select pg_temp.check(public.mp_publish_listing('00000000-0000-0000-0000-0000000000d1') = 'live', 'publish with 2 photos, no video, no selfie');
-- with the city setting on, a video is needed again
select pg_temp.as_admin();
update public.mp_settings set require_listing_video = true, require_place_selfie = true;
insert into public.mp_listings(id, seller_id, city_id, category_id, title, price, price_period, lat, lng, attributes, status)
values ('00000000-0000-0000-0000-0000000000d4', '00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000c1', '00000000-0000-0000-0000-0000000000f1',
        'Shop for rent', 9000, 'month', 15.7701, 76.7601, '{}', 'draft');
insert into public.mp_listing_media(listing_id, kind, storage_bucket, storage_path) values
  ('00000000-0000-0000-0000-0000000000d4', 'photo', 'mp-listing-media', 'a/3.jpg'), ('00000000-0000-0000-0000-0000000000d4', 'photo', 'mp-listing-media', 'a/4.jpg');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
select pg_temp.expect_error($$select public.mp_publish_listing('00000000-0000-0000-0000-0000000000d4')$$, 'SELFIE_REQUIRED');
select pg_temp.as_admin();
insert into public.mp_listing_media(listing_id, kind, storage_bucket, storage_path) values ('00000000-0000-0000-0000-0000000000d4', 'selfie', 'mp-private', 'a/s.jpg');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
select pg_temp.expect_error($$select public.mp_publish_listing('00000000-0000-0000-0000-0000000000d4')$$, 'VIDEO_REQUIRED');
select pg_temp.as_admin();
update public.mp_settings set require_listing_video = false, require_place_selfie = false;

-- more live posts: a job (employer A) and a broker house
insert into public.mp_listings(id, seller_id, city_id, category_id, title, price, price_period, lat, lng, locality, attributes, status, published_at, expires_at)
values
  ('00000000-0000-0000-0000-0000000000d2', '00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000c1', '00000000-0000-0000-0000-0000000000f2',
   'Shop helper needed', 9000, 'month', 15.7650, 76.7500, 'Main road', '{"job_type":"Full time"}', 'live', now(), now() + interval '30 days'),
  ('00000000-0000-0000-0000-0000000000d3', '00000000-0000-0000-0000-00000000000d', '00000000-0000-0000-0000-0000000000c1', '00000000-0000-0000-0000-0000000000f1',
   '1 BHK portion', 4000, 'month', 15.7800, 76.7700, 'KHB Colony', '{"bhk":"1 BHK","furnishing":"Unfurnished"}', 'live', now(), now() + interval '30 days');

-- ---------------------------------------------------------------- 3. privacy
select pg_temp.as_user(null);
select pg_temp.expect_error($$select lat from public.mp_listings limit 1$$, 'permission denied');
select pg_temp.expect_error($$select * from public.mp_listings limit 1$$, 'permission denied');
select pg_temp.check((select lat_public from public.mp_listings where id = '00000000-0000-0000-0000-0000000000d1') = 15.770, 'public latitude is snapped to the grid');
select pg_temp.check((select lng_public from public.mp_listings where id = '00000000-0000-0000-0000-0000000000d1') = 76.755, 'public longitude is snapped to the grid');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000b');
select pg_temp.expect_error($$select lng from public.mp_listings limit 1$$, 'permission denied');

-- ---------------------------------------------------------------- 4. browse with filters (anon can browse)
select pg_temp.as_user(null);
select pg_temp.check((select count(*) from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1')) = 3, 'old call shape still works');
select pg_temp.check((select count(*) from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1', p_max_price => 5000)) = 1, 'max price');
select pg_temp.check((select count(*) from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1', p_min_price => 5000, p_category_id => '00000000-0000-0000-0000-0000000000f1')) = 1, 'min price + category');
select pg_temp.check((select count(*) from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1', p_attrs => '{"bhk":["1 BHK","2 BHK"]}')) = 2, 'attribute any-of');
select pg_temp.check((select count(*) from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1', p_attrs => '{"furnishing":"unfurnished"}')) = 1, 'attribute single value, any case');
select pg_temp.check((select count(*) from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1', p_attrs => '{"bhk":[]}')) = 3, 'empty list filters nothing');
select pg_temp.check((select count(*) from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1', p_seller_type => 'broker')) = 1, 'posted by broker');
select pg_temp.check((select count(*) from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1', p_query => 'KHB')) = 1, 'search finds the locality');
select pg_temp.check((select lat from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1') where id = '00000000-0000-0000-0000-0000000000d1') = 15.770, 'browse returns the public point');
select pg_temp.check((select distance_km from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1', 15.770, 76.755, 5) where id = '00000000-0000-0000-0000-0000000000d1') = 0, 'distance is measured to the public point');
select pg_temp.check((select listing_kind from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1') where id = '00000000-0000-0000-0000-0000000000d2') = 'job', 'kind returned');
select pg_temp.check((select photo_count from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1') where id = '00000000-0000-0000-0000-0000000000d1') = 2, 'photo count returned');
select pg_temp.check((select seller_type from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1') where id = '00000000-0000-0000-0000-0000000000d3') = 'broker', 'seller type returned');
select pg_temp.check((select count(*) from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1', 15.770, 76.755, 0.5)) = 1, 'radius filter');

-- ---------------------------------------------------------------- 5. jobs
select pg_temp.as_user('00000000-0000-0000-0000-00000000000b');
select pg_temp.expect_error($$select public.mp_apply_job('00000000-0000-0000-0000-0000000000d1', 'Ravi')$$, 'NOT_A_JOB');
select pg_temp.expect_error($$select public.mp_apply_job('00000000-0000-0000-0000-0000000000d2', 'R')$$, 'NAME_REQUIRED');
select public.mp_apply_job('00000000-0000-0000-0000-0000000000d2', 'Ravi Kumar', null, '1-2 years', 'I can join Monday');
select pg_temp.check((select phone from public.mp_applications) = '9900000002', 'phone taken from the account and cleaned (+91 removed)');
select pg_temp.expect_error($$select public.mp_apply_job('00000000-0000-0000-0000-0000000000d2', 'Ravi Kumar')$$, 'ALREADY_APPLIED');
select pg_temp.expect_error($$insert into public.mp_applications(listing_id, name, phone) values ('00000000-0000-0000-0000-0000000000d2', 'Ravi', '9999999999')$$, 'permission denied');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
select pg_temp.expect_error($$select public.mp_apply_job('00000000-0000-0000-0000-0000000000d2', 'Khaja')$$, 'OWN_LISTING');
select pg_temp.check((select count(*) from public.notifications where user_id = '00000000-0000-0000-0000-00000000000a' and data->>'type' = 'market_job_applied') = 1, 'employer told about the application');
select pg_temp.check((select new_count from public.mp_job_applicant_counts() where listing_id = '00000000-0000-0000-0000-0000000000d2') = 1, 'one new applicant');
select pg_temp.check((select is_new and phone = '9900000002' from public.mp_job_applicants('00000000-0000-0000-0000-0000000000d2')), 'employer sees phone, marked new');
select pg_temp.check((select new_count from public.mp_job_applicant_counts() where listing_id = '00000000-0000-0000-0000-0000000000d2') = 0, 'seen after the list opens');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000c');
select pg_temp.expect_error($$select * from public.mp_job_applicants('00000000-0000-0000-0000-0000000000d2')$$, 'NOT_ALLOWED');
select pg_temp.check((select count(*) from public.mp_applications) = 0, 'other users cannot read applications');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000b');
select pg_temp.check((select employer_phone is null from public.mp_my_applications()), 'employer phone hidden before shortlist');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
select public.mp_set_application_status((select id from public.mp_applications limit 1), 'shortlisted');
select pg_temp.expect_error($$select public.mp_set_application_status((select id from public.mp_applications limit 1), 'withdrawn')$$, 'BAD_STATUS');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000b');
select pg_temp.check((select count(*) from public.notifications where user_id = '00000000-0000-0000-0000-00000000000b' and data->>'status' = 'shortlisted') = 1, 'seeker told about the shortlist');
select pg_temp.as_admin();
insert into public.mp_seller_private values ('00000000-0000-0000-0000-00000000000a', '9900000001', '9900000001') on conflict (user_id) do nothing;
select pg_temp.as_user('00000000-0000-0000-0000-00000000000b');
select pg_temp.check((select employer_phone like '%9900000001' from public.mp_my_applications()), 'employer phone shown after shortlist');
select public.mp_withdraw_application((select id from public.mp_applications limit 1));
select pg_temp.expect_error($$select public.mp_withdraw_application((select id from public.mp_applications limit 1))$$, 'APPLICATION_CLOSED');
select public.mp_apply_job('00000000-0000-0000-0000-0000000000d2', 'Ravi Kumar', '+91 99000 00009');
select pg_temp.check((select status = 'applied' and phone = '9900000009' from public.mp_applications), 'apply again after withdrawing');
-- no price offers on a job
select pg_temp.as_admin();
select pg_temp.expect_error($$insert into public.mp_offers(thread_id, listing_id, buyer_id, amount, made_by, expires_at)
  values (gen_random_uuid(), '00000000-0000-0000-0000-0000000000d2', '00000000-0000-0000-0000-00000000000b', 9000, 'buyer', now() + interval '1 day')$$, 'USE_APPLY');

-- ---------------------------------------------------------------- 6. views only for signed-in people
select pg_temp.as_user(null);
select public.mp_track_view('00000000-0000-0000-0000-0000000000d1', 'fake-device-1');
select public.mp_track_view('00000000-0000-0000-0000-0000000000d1', 'fake-device-2');
select pg_temp.as_admin();
select pg_temp.check((select count(*) from public.mp_listing_views) = 0, 'anonymous views are not counted');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000b');
select public.mp_track_view('00000000-0000-0000-0000-0000000000d1', null);
select public.mp_track_view('00000000-0000-0000-0000-0000000000d1', null);
select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
select public.mp_track_view('00000000-0000-0000-0000-0000000000d1', null);
select pg_temp.as_admin();
select pg_temp.check((select count(*) from public.mp_listing_views) = 1, 'one view per person per day, not the seller');

-- ---------------------------------------------------------------- 7. exact location after an accepted offer
insert into public.mp_offers(id, thread_id, listing_id, buyer_id, amount, made_by, status, expires_at)
values ('00000000-0000-0000-0000-0000000000e1', '00000000-0000-0000-0000-0000000000e1', '00000000-0000-0000-0000-0000000000d1', '00000000-0000-0000-0000-00000000000b', 6000, 'buyer', 'pending', now() + interval '1 day');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000b');
select pg_temp.expect_error($$select * from public.mp_offer_location('00000000-0000-0000-0000-0000000000e1')$$, 'OFFER_NOT_ACCEPTED');
select pg_temp.as_admin();
update public.mp_offers set status = 'accepted' where id = '00000000-0000-0000-0000-0000000000e1';
select pg_temp.as_user('00000000-0000-0000-0000-00000000000b');
select pg_temp.check((select lat = 15.771234 from public.mp_offer_location('00000000-0000-0000-0000-0000000000e1')), 'buyer gets the exact point after accept');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000c');
select pg_temp.expect_error($$select * from public.mp_offer_location('00000000-0000-0000-0000-0000000000e1')$$, 'NOT_ALLOWED');
select pg_temp.as_user(null);
select pg_temp.expect_error($$select * from public.mp_offer_location('00000000-0000-0000-0000-0000000000e1')$$, 'permission denied');

-- ---------------------------------------------------------------- 8. seller card and blocks
select pg_temp.as_user(null);
select pg_temp.check((select display_name = 'Khaja Rentals' and live_posts = 2 and verified from public.mp_seller_card('00000000-0000-0000-0000-00000000000a')), 'seller card');
select pg_temp.check((select count(*) from public.mp_seller_card('00000000-0000-0000-0000-00000000000c')) = 0, 'no card for a seller with no posts');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000b');
insert into public.mp_user_blocks(blocked_id) values ('00000000-0000-0000-0000-00000000000d');
select pg_temp.check((select display_name from public.mp_my_blocks()) = 'Broker Babu', 'my blocks shows the name');
select pg_temp.check((select count(*) from public.mp_nearby_listings('00000000-0000-0000-0000-0000000000c1')) = 2, 'blocked seller posts are hidden');

-- ---------------------------------------------------------------- 9. update policy
select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
update public.mp_listings set title = '2 BHK house near new bus stand' where id = '00000000-0000-0000-0000-0000000000d1';
select pg_temp.as_admin();
select pg_temp.check((select title from public.mp_listings where id = '00000000-0000-0000-0000-0000000000d1') = '2 BHK house near new bus stand', 'seller can edit');

-- ---------------------------------------------------------------- 10. daily sweep and renew
update public.mp_listings set last_confirmed_at = now() - interval '8 days' where id = '00000000-0000-0000-0000-0000000000d1';
update public.mp_listings set expires_at = now() + interval '2 days 12 hours' where id = '00000000-0000-0000-0000-0000000000d3';
update public.mp_listings set expires_at = now() - interval '1 hour' where id = '00000000-0000-0000-0000-0000000000d2';
select public.mp_daily_sweep();
select pg_temp.check((select count(*) from public.notifications where data->>'type' = 'market_listing_ping') = 1, 'still-available ping sent once');
select pg_temp.check((select count(*) from public.notifications where data->>'type' = 'market_listing_expiring') = 1, 'expiry warning sent');
select pg_temp.check((select count(*) from public.notifications where data->>'type' = 'market_listing_expired') = 1, 'expired message sent');
select public.mp_daily_sweep();
select pg_temp.check((select count(*) from public.notifications where data->>'type' = 'market_listing_ping') = 1, 'ping not repeated');
select pg_temp.check((select status from public.mp_listings where id = '00000000-0000-0000-0000-0000000000d2') = 'expired', 'job expired');
select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
select pg_temp.check(public.mp_renew_listing('00000000-0000-0000-0000-0000000000d2') = 'live', 'renew an expired post');
select pg_temp.expect_error($$select public.mp_renew_listing('00000000-0000-0000-0000-0000000000d2')$$, 'NOT_YET');
select pg_temp.as_admin();
select pg_temp.check((select expires_at > now() + interval '29 days' from public.mp_listings where id = '00000000-0000-0000-0000-0000000000d2'), 'renew gives a full period');
update public.mp_listings set status = 'hidden', review_reason = 'reports' where id = '00000000-0000-0000-0000-0000000000d2';
select pg_temp.as_user('00000000-0000-0000-0000-00000000000a');
select pg_temp.expect_error($$select public.mp_renew_listing('00000000-0000-0000-0000-0000000000d2')$$, 'NOT_ALLOWED');
select pg_temp.as_user(null);
select pg_temp.expect_error($$select public.mp_daily_sweep()$$, 'permission denied');

-- ---------------------------------------------------------------- 11. admin settings
select pg_temp.as_admin();
set test.moderator = 'on';
select pg_temp.check((select seller_review_hours from public.mp_admin_update_settings('00000000-0000-0000-0000-0000000000c1', '{"seller_review_hours": 6, "require_listing_video": true}')) = 6, 'admin sets review hours');
select pg_temp.check((select require_listing_video from public.mp_settings) and (select marketplace_enabled from public.mp_settings), 'patch keeps other settings');

select 'ALL MARKETPLACE CHECKS PASSED' as result;

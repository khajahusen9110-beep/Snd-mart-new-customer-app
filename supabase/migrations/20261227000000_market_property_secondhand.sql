-- Property and Second-hand as two full sections
--
-- Why: every Second-hand category (bikes, cars, mobiles, laptops, furniture, appliances) and "Buy house" /
-- "Commercial (Sale)" were switched OFF, so posting showed only Property and Jobs.
--
-- What this file does:
--   1. Second-hand gets 8 main groups that match the app and website: Bikes & Scooters, Cars & Autos,
--      Tractor & Farm, Mobiles & Tablets, Electronics, Furniture, Appliances, More items.
--      Existing categories keep their id and questions; only their name, group and order change.
--      New: Tractor & Farm (Tractors & Harvesters, Farm Machinery & Tools) and More items
--      (Bicycles, Kids & Baby, Books & Study, Sports & Fitness, Kitchen & Home, Anything else).
--   2. Switches ON all Second-hand categories and Property "Houses & Flats (Sale)" and "Commercial Spaces (Sale)".
--   3. Lowest price: vehicles stay ₹3,000; mobiles and laptops ₹1,000; furniture, appliances, cameras ₹500;
--      More items ₹100 (cycles, books, toys are cheap). City Admin can change these any time.
--   4. Rent houses get one more optional question: "Rent to" (Family / Bachelors / Anyone).
--   5. mp_nearby_listings: new optional p_listing_kind (property / item / job), so a section page gets its own
--      posts (before, it took 20 posts of all kinds and dropped the others), and it returns each post's
--      details (attributes) so cards can show "2 BHK · Owner" or "2019 · 25,000 km".
--
-- Safe to run again. Marketplace stays ON. Unlock fee and Boost are not touched (they stay OFF).
-- Listings are not touched. Kannada names: please have a Kannada speaker check them.

begin;

-- 1. categories ---------------------------------------------------------------------------------------------
-- new main groups
insert into public.mp_categories (slug, parent_id, name_en, name_kn, listing_kind, sort_order, is_active, min_price, requires_ownership_proof)
values
  ('farm',        null, 'Tractor & Farm', 'ಟ್ರ್ಯಾಕ್ಟರ್ ಮತ್ತು ಕೃಷಿ', 'item', 34, true, 500, false),
  ('other_items', null, 'More items',     'ಇತರ ವಸ್ತುಗಳು',          'item', 46, true, 100, false)
on conflict (slug) do nothing;

-- existing categories: new name, group and order (by slug, so ids and questions stay)
update public.mp_categories c set
  parent_id  = case when v.parent is null then null else (select p.id from public.mp_categories p where p.slug = v.parent) end,
  name_en    = v.name_en,
  name_kn    = v.name_kn,
  sort_order = v.ord,
  min_price  = v.min_price,
  is_active  = true
from (values
  -- slug            parent        name_en                         name_kn                                ord  min
  ('veh_two',        null,         'Bikes & Scooters',             'ಬೈಕ್ ಮತ್ತು ಸ್ಕೂಟರ್',                 30, 3000),
  ('vehicles',       null,         'Cars & Autos',                 'ಕಾರು ಮತ್ತು ಆಟೋ',                     32, 3000),
  ('veh_car',        'vehicles',   'Cars',                         'ಕಾರುಗಳು',                             1, 3000),
  ('veh_commercial', 'vehicles',   'Auto, Tempo & Pickup',         'ಆಟೋ / ಟೆಂಪೋ / ಪಿಕಪ್',                 2, 3000),
  ('mob_phone',      null,         'Mobiles & Tablets',            'ಮೊಬೈಲ್ ಮತ್ತು ಟ್ಯಾಬ್ಲೆಟ್',             36, 1000),
  ('mobiles',        null,         'Electronics',                  'ಎಲೆಕ್ಟ್ರಾನಿಕ್ಸ್',                     38,  500),
  ('mob_laptop',     'mobiles',    'Laptops & Computers',          'ಲ್ಯಾಪ್‌ಟಾಪ್ / ಕಂಪ್ಯೂಟರ್',             1, 1000),
  ('mob_camera',     'mobiles',    'Cameras, Audio & Gadgets',     'ಕ್ಯಾಮೆರಾ, ಆಡಿಯೋ ಮತ್ತು ಗ್ಯಾಜೆಟ್',      2,  500),
  ('app_furniture',  null,         'Furniture',                    'ಪೀಠೋಪಕರಣ',                           40,  500),
  ('app_heavy',      null,         'Appliances',                   'ಗೃಹೋಪಯೋಗಿ ಉಪಕರಣ',                   42,  500)
) as v(slug, parent, name_en, name_kn, ord, min_price)
where c.slug = v.slug;

-- the old "Home Appliances & Furniture" group is empty now: keep it, switched off
update public.mp_categories set is_active = false, sort_order = 99
 where slug = 'appliances'
   and not exists (select 1 from public.mp_categories k where k.parent_id = mp_categories.id)
   and not exists (select 1 from public.mp_listings l where l.category_id = mp_categories.id);

-- new sub-categories
insert into public.mp_categories (slug, parent_id, name_en, name_kn, listing_kind, sort_order, is_active, min_price, requires_ownership_proof)
select v.slug, p.id, v.name_en, v.name_kn, 'item', v.ord, true, v.min_price, false
  from (values
    ('farm_tractor', 'farm',        'Tractors & Harvesters',     'ಟ್ರ್ಯಾಕ್ಟರ್ ಮತ್ತು ಹಾರ್ವೆಸ್ಟರ್',     1, 3000),
    ('farm_tools',   'farm',        'Farm Machinery & Tools',    'ಕೃಷಿ ಯಂತ್ರ ಮತ್ತು ಉಪಕರಣ',          2,  500),
    ('other_cycle',  'other_items', 'Bicycles',                  'ಸೈಕಲ್',                            1,  100),
    ('other_kids',   'other_items', 'Kids & Baby',               'ಮಕ್ಕಳ ವಸ್ತುಗಳು',                   2,  100),
    ('other_books',  'other_items', 'Books & Study',             'ಪುಸ್ತಕ ಮತ್ತು ಓದು',                 3,  100),
    ('other_sports', 'other_items', 'Sports & Fitness',          'ಕ್ರೀಡೆ ಮತ್ತು ಫಿಟ್ನೆಸ್',             4,  100),
    ('other_home',   'other_items', 'Kitchen & Home',            'ಅಡುಗೆಮನೆ ಮತ್ತು ಮನೆ ವಸ್ತು',          5,  100),
    ('other_misc',   'other_items', 'Anything else',             'ಇನ್ನಿತರ',                           6,  100)
  ) as v(slug, parent, name_en, name_kn, ord, min_price)
  join public.mp_categories p on p.slug = v.parent
on conflict (slug) do nothing;

-- Property: buying a house or a shop opens too
update public.mp_categories set is_active = true where slug in ('property', 'sale_house', 'sale_commercial');

-- 2. questions ------------------------------------------------------------------------------------------------
create temp table _mp_new_fields (
  slug text, key text, label_en text, label_kn text, ftype text, options jsonb, req boolean, ord int, ph text
) on commit drop;

insert into _mp_new_fields values
  -- Auto, Tempo & Pickup (tractors moved to Tractor & Farm)
  ('veh_commercial','vehicle_type','Type','ಪ್ರಕಾರ','select','["Passenger auto","Goods auto","Tempo / Mini truck","Pickup","Other"]',true,1,null),
  ('veh_commercial','brand','Brand','ಬ್ರಾಂಡ್','select','["Bajaj","Piaggio (Ape)","Mahindra","Tata","Ashok Leyland","Eicher","Atul","TVS","Other"]',true,2,null),
  ('veh_commercial','model','Model','ಮಾಡೆಲ್','text',null,false,3,'Example: Ape Xtra LDX'),
  ('veh_commercial','year','Year','ವರ್ಷ','number',null,true,4,'Example: 2017'),
  ('veh_commercial','km_driven','KM driven','ಓಡಿದ ಕಿ.ಮೀ.','number',null,false,5,'Example: 40000'),
  ('veh_commercial','fuel','Fuel','ಇಂಧನ','select','["Diesel","Petrol","CNG","Electric"]',true,6,null),
  ('veh_commercial','owners','Owner','ಮಾಲೀಕರು','select','["1st owner","2nd owner","3rd owner or more"]',true,7,null),
  ('veh_commercial','rc_available','RC available','RC ಇದೆ','yesno',null,true,8,null),
  ('veh_commercial','permit','Permit','ಪರ್ಮಿಟ್','select','["Goods permit","Passenger permit","No permit","Not needed"]',false,9,null),
  ('veh_commercial','insurance','Insurance','ವಿಮೆ','select','["Valid","Expired","Not sure"]',false,10,null),
  ('veh_commercial','loan_pending','Bank loan pending','ಬ್ಯಾಂಕ್ ಸಾಲ ಬಾಕಿ ಇದೆ','yesno',null,false,11,null),

  -- Tractors & Harvesters
  ('farm_tractor','vehicle_type','Type','ಪ್ರಕಾರ','select','["Tractor","Mini tractor","Harvester","Power tiller","Trailer / Trolley","Other"]',true,1,null),
  ('farm_tractor','brand','Brand','ಬ್ರಾಂಡ್','select','["Mahindra","Swaraj","Sonalika","John Deere","New Holland","Massey Ferguson","Eicher","Farmtrac / Escorts","Powertrac","Kubota","VST","Preet","Other"]',true,2,null),
  ('farm_tractor','model','Model','ಮಾಡೆಲ್','text',null,false,3,'Example: Arjun 605'),
  ('farm_tractor','year','Year','ವರ್ಷ','number',null,true,4,'Example: 2017'),
  ('farm_tractor','hours_used','Hours used','ಬಳಸಿದ ಗಂಟೆ','number',null,false,5,'Example: 1500'),
  ('farm_tractor','hp','Horse power (HP)','ಅಶ್ವಶಕ್ತಿ (HP)','select','["Under 30 HP","30-40 HP","41-50 HP","Above 50 HP"]',false,6,null),
  ('farm_tractor','owners','Owner','ಮಾಲೀಕರು','select','["1st owner","2nd owner","3rd owner or more"]',true,7,null),
  ('farm_tractor','rc_available','RC available','RC ಇದೆ','yesno',null,true,8,null),
  ('farm_tractor','insurance','Insurance','ವಿಮೆ','select','["Valid","Expired","Not sure"]',false,9,null),
  ('farm_tractor','loan_pending','Bank loan pending','ಬ್ಯಾಂಕ್ ಸಾಲ ಬಾಕಿ ಇದೆ','yesno',null,false,10,null),

  -- Farm Machinery & Tools
  ('farm_tools','item_type','Type','ಪ್ರಕಾರ','select','["Rotavator","Cultivator","Plough","Seed drill","Sprayer","Water pump / Motor","Thresher","Pipes / Drip","Other"]',true,1,null),
  ('farm_tools','brand','Brand','ಬ್ರಾಂಡ್','text',null,false,2,'Example: Shaktiman, Kirloskar'),
  ('farm_tools','size','Size','ಗಾತ್ರ','text',null,false,3,'Example: 7 ft, 5 HP'),
  ('farm_tools','age','How old','ಎಷ್ಟು ಹಳೆಯದು','select','["Less than 1 year","1-2 years","2-5 years","5+ years"]',false,4,null),
  ('farm_tools','working','Working condition','ಕೆಲಸದ ಸ್ಥಿತಿ','select','["Working perfectly","Needs small repair","Not working (for parts)"]',true,5,null),

  -- Bicycles
  ('other_cycle','item_type','Type','ಪ್ರಕಾರ','select','["Normal cycle","Gear cycle","Kids cycle","Ladies cycle","Electric cycle"]',true,1,null),
  ('other_cycle','brand','Brand','ಬ್ರಾಂಡ್','text',null,false,2,'Example: Hero, Atlas, Hercules'),
  ('other_cycle','age','How old','ಎಷ್ಟು ಹಳೆಯದು','select','["Less than 1 year","1-2 years","2-5 years","5+ years"]',false,3,null),

  -- Kids & Baby
  ('other_kids','item_type','Type','ಪ್ರಕಾರ','select','["Pram / Stroller","Baby cot / Cradle","Toys","Walker","Car seat","School bag / Shoes","Clothes","Other"]',true,1,null),
  ('other_kids','age','How old','ಎಷ್ಟು ಹಳೆಯದು','select','["Less than 1 year","1-2 years","2-5 years","5+ years"]',false,2,null),

  -- Books & Study
  ('other_books','item_type','Type','ಪ್ರಕಾರ','select','["School books","PUC / College books","Competitive exam books","Novels / Stories","Study table / Lamp","Other"]',true,1,null),
  ('other_books','language','Language','ಭಾಷೆ','select','["Kannada","English","Hindi","Telugu","Other"]',false,2,null),

  -- Sports & Fitness
  ('other_sports','item_type','Type','ಪ್ರಕಾರ','select','["Cricket kit","Gym equipment","Treadmill / Exercise cycle","Badminton","Football / Volleyball","Carrom / Chess","Other"]',true,1,null),
  ('other_sports','age','How old','ಎಷ್ಟು ಹಳೆಯದು','select','["Less than 1 year","1-2 years","2-5 years","5+ years"]',false,2,null),

  -- Kitchen & Home
  ('other_home','item_type','Type','ಪ್ರಕಾರ','select','["Gas stove","Mixer / Grinder","Utensils","Water tank","Curtains / Decor","Plants / Pots","Other"]',true,1,null),
  ('other_home','working','Working condition','ಕೆಲಸದ ಸ್ಥಿತಿ','select','["Working perfectly","Needs small repair","Not working (for parts)"]',false,2,null),

  -- Rent houses: who the owner rents to
  ('rent_house','rent_to','Rent to','ಯಾರಿಗೆ ಬಾಡಿಗೆ','select','["Family","Bachelors (boys)","Bachelors (girls)","Anyone"]',false,5,null);

do $$
declare v_missing text;
begin
  select string_agg(distinct f.slug, ', ') into v_missing
    from _mp_new_fields f left join public.mp_categories c on c.slug = f.slug where c.id is null;
  if v_missing is not null then raise exception 'Category not found: %. Nothing was changed.', v_missing; end if;
end $$;

-- old Auto/Tempo questions that moved to Tractors (hours used) go away; no post uses that category yet
delete from public.mp_category_fields cf
 using public.mp_categories c
 where cf.category_id = c.id and c.slug = 'veh_commercial'
   and not exists (select 1 from _mp_new_fields f where f.slug = 'veh_commercial' and f.key = cf.key);

insert into public.mp_category_fields (category_id, key, label_en, label_kn, field_type, options, is_required, sort_order, placeholder_en)
select c.id, f.key, f.label_en, f.label_kn, f.ftype, f.options, f.req, f.ord, f.ph
  from _mp_new_fields f join public.mp_categories c on c.slug = f.slug
on conflict (category_id, key) do update set
  label_en = excluded.label_en, label_kn = excluded.label_kn, field_type = excluded.field_type,
  options = excluded.options, is_required = excluded.is_required, sort_order = excluded.sort_order,
  placeholder_en = excluded.placeholder_en;

-- 3. nearby posts: by section, with details ---------------------------------------------------------------
drop function if exists public.mp_nearby_listings(uuid, numeric, numeric, numeric, uuid, text, text, integer, integer, numeric, numeric, jsonb, text);
drop function if exists public.mp_nearby_listings(uuid, numeric, numeric, numeric, uuid, text, text, integer, integer, numeric, numeric, jsonb, text, text);

create function public.mp_nearby_listings(
  p_city_id uuid, p_lat numeric default null, p_lng numeric default null, p_radius_km numeric default 10,
  p_category_id uuid default null, p_query text default '', p_sort text default 'nearest',
  p_limit integer default 20, p_offset integer default 0,
  p_min_price numeric default null, p_max_price numeric default null, p_attrs jsonb default null, p_seller_type text default null,
  p_listing_kind text default null
)
returns table(id uuid, title text, price numeric, price_period text, condition text, locality text, category_id uuid,
  category_name text, seller_name text, seller_verified boolean, distance_km numeric, cover_bucket text, cover_path text,
  has_video boolean, published_at timestamptz, last_confirmed_at timestamptz, needs_confirmation boolean, badges text[],
  total_count bigint, lat numeric, lng numeric, featured boolean, seller_rating numeric, seller_rating_count integer,
  seller_type text, photo_count integer, listing_kind text, attributes jsonb)
language plpgsql stable security definer set search_path to 'public'
as $function$
declare v_dlat numeric; v_dlng numeric; v_q text := btrim(coalesce(p_query, '')); v_me uuid := auth.uid();
        v_attrs jsonb := case when jsonb_typeof(p_attrs) = 'object' then p_attrs else '{}'::jsonb end;
        v_kind text := nullif(btrim(coalesce(p_listing_kind, '')), '');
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
      and (v_kind is null or c.listing_kind = v_kind)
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
         f.cat_kind,
         coalesce(f.attributes, '{}'::jsonb)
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
end $function$;

revoke all on function public.mp_nearby_listings(uuid, numeric, numeric, numeric, uuid, text, text, integer, integer, numeric, numeric, jsonb, text, text) from public;
grant execute on function public.mp_nearby_listings(uuid, numeric, numeric, numeric, uuid, text, text, integer, integer, numeric, numeric, jsonb, text, text) to anon, authenticated, service_role;

commit;

notify pgrst, 'reload schema';

-- check: Second-hand and Property categories (all should be ON except the old empty "Home Appliances & Furniture")
select coalesce(p.name_en || ' > ', '') || c.name_en as category, c.listing_kind, c.is_active, c.min_price,
       (select count(*) from public.mp_category_fields f where f.category_id = c.id) as questions
  from public.mp_categories c left join public.mp_categories p on p.id = c.parent_id
 where c.listing_kind in ('item', 'property')
 order by coalesce(p.sort_order, c.sort_order), c.parent_id nulls first, c.sort_order;

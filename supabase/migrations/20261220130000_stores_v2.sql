-- Stores v2 (Stores review gaps): real "Verified" flag, opening time of a closed shop, shop number no longer sent to
-- customers, richer shop cards (delivery time, product strip), product data checks for the City Admin, "Notify me" for
-- out-of-stock items, "Buy again", trending searches and the "Under ₹99" shelf.
-- Everything new for customers is login-only (authenticated); internal helpers are postgres / service_role only.

-- ---------------------------------------------------------------------------------------------------------------
-- 1. "Verified" tick: only shops that a City Admin has checked
-- ---------------------------------------------------------------------------------------------------------------
alter table public.vendors add column if not exists store_verified boolean not null default false;
alter table public.vendors add column if not exists store_verified_at timestamptz;
alter table public.vendors add column if not exists store_verified_by uuid;

create or replace function public.city_admin_set_store_verified(p_vendor_id uuid, p_verified boolean)
returns jsonb language plpgsql security definer set search_path to 'public' as $$
declare v public.vendors;
begin
  select * into v from public.vendors where id = p_vendor_id;
  if v.id is null then raise exception 'Shop not found.'; end if;
  if not (public.is_city_admin_for(v.city_id) or public.is_super_admin()) then raise exception 'Not allowed'; end if;
  if coalesce(p_verified, false) and (v.store_category_id is null or v.approval_status::text <> 'approved') then
    raise exception 'Only an approved shop with a category can be marked verified.';
  end if;
  update public.vendors
     set store_verified = coalesce(p_verified, false),
         store_verified_at = case when coalesce(p_verified, false) then now() end,
         store_verified_by = case when coalesce(p_verified, false) then auth.uid() end,
         updated_at = now()
   where id = p_vendor_id;
  insert into public.audit_logs (actor_id, actor_role, action, table_name, details)
  values (auth.uid(), case when public.is_super_admin() then 'super_admin' else 'city_admin' end,
          case when coalesce(p_verified, false) then 'store_verified' else 'store_unverified' end, 'vendors',
          jsonb_build_object('vendor_id', p_vendor_id));
  return jsonb_build_object('vendor_id', p_vendor_id, 'verified', coalesce(p_verified, false));
end $$;
revoke all on function public.city_admin_set_store_verified(uuid, boolean) from public, anon;
grant execute on function public.city_admin_set_store_verified(uuid, boolean) to authenticated, service_role;

-- ---------------------------------------------------------------------------------------------------------------
-- 2. When does a closed shop open again? (shifts, else the owner's usual opening time; the city's hours and an
--    emergency close are respected). Internal helper used by the functions below.
-- ---------------------------------------------------------------------------------------------------------------
create or replace function public.store_open_info(p_vendor_id uuid)
returns jsonb language plpgsql stable security definer set search_path to 'public' as $$
declare v public.vendors; c public.cities; now_ist timestamp := (now() at time zone 'Asia/Kolkata');
        has_shifts boolean; d int; t time; cand timestamp; best timestamp; usual boolean := false;
begin
  select * into v from public.vendors where id = p_vendor_id;
  if v.id is null then return null; end if;
  select * into c from public.cities where id = v.city_id;
  if coalesce(c.emergency_closed, false) then return jsonb_build_object('state', 'city_closed'); end if;
  if public.is_vendor_open_now(v.id) then return jsonb_build_object('state', 'open'); end if;
  select exists (select 1 from public.vendor_operating_hours h where h.vendor_id = v.id and h.is_active) into has_shifts;
  if has_shifts or coalesce(v.is_open, false) then
    -- the next moment (within a week) that is inside a shift (or any time, for a shop switched on by hand)
    -- and inside the city's hours
    for d in 0..7 loop
      for t in
        select h.start_time from public.vendor_operating_hours h where h.vendor_id = v.id and h.is_active and has_shifts
        union select c.open_time where c.open_time is not null
      loop
        cand := (now_ist::date + d) + t;
        continue when cand <= now_ist;
        continue when has_shifts and not exists (
          select 1 from public.vendor_operating_hours h where h.vendor_id = v.id and h.is_active and public.is_time_in_window(t, h.start_time, h.end_time));
        continue when not public.is_time_in_window(t, c.open_time, c.close_time);
        if best is null or cand < best then best := cand; end if;
      end loop;
      exit when best is not null;
    end loop;
  elsif v.opening_time is not null then
    -- switched off by hand and no shifts: the owner's usual opening time (shown as "usually opens")
    usual := true;
    t := v.opening_time;
    if c.open_time is not null and c.close_time is not null and not public.is_time_in_window(t, c.open_time, c.close_time) then t := c.open_time; end if;
    cand := now_ist::date + t;
    if cand <= now_ist then cand := cand + interval '1 day'; end if;
    best := cand;
  end if;
  return jsonb_build_object('state', 'closed', 'opens_at', case when best is not null then best at time zone 'Asia/Kolkata' end, 'usual', usual);
end $$;
revoke all on function public.store_open_info(uuid) from public, anon, authenticated;
grant execute on function public.store_open_info(uuid) to service_role;

-- ---------------------------------------------------------------------------------------------------------------
-- 3. Shop cards: + verified, opening time, packing minutes and up to 4 products for the photo strip
-- ---------------------------------------------------------------------------------------------------------------
create or replace function public.stores_card_info(p_city_id uuid, p_stores jsonb)
returns jsonb language plpgsql stable security definer set search_path to 'public' as $$
declare r jsonb := '[]'::jsonb; x jsonb; sid uuid; d numeric; thr numeric; f jsonb; avg_r numeric; cnt int; free boolean; n30 int;
        v public.vendors; oi jsonb; tops jsonb;
begin
  select free_delivery_min_order_amount into thr from public.city_delivery_settings where city_id = p_city_id;
  for x in select * from jsonb_array_elements(coalesce(p_stores, '[]'::jsonb)) loop
    begin sid := (x->>'id')::uuid; exception when others then continue; end;
    select * into v from public.vendors where id = sid and city_id = p_city_id and is_active;
    if v.id is null then continue; end if;
    d := nullif(x->>'distance_km', '')::numeric;
    select round(avg(rating)::numeric, 1), count(*) into avg_r, cnt from public.vendor_reviews where vendor_id = sid;
    select count(*) into n30 from public.orders o where o.vendor_id = sid and o.status = 'delivered' and o.delivered_at > now() - interval '30 days';
    free := false;
    if d is not null and thr is not null and thr > 0 then
      f := public.get_checkout_fees(p_city_id, d, thr);
      free := coalesce((f->>'rules_enabled')::boolean, false) and coalesce((f->>'delivery_fee')::numeric, 1) = 0;
    end if;
    oi := public.store_open_info(sid);
    -- photo strip: products with a photo, on offer first, then featured, then the shop's own order
    select coalesce(jsonb_agg(jsonb_build_object('id', t.id, 'name', t.name, 'image_url', t.image_url, 'price', t.price)), '[]'::jsonb) into tops
      from (select p.id, p.name, p.image_url, p.price from public.products p
             where p.vendor_id = sid and p.is_active and p.is_available and p.price > 0 and p.image_url is not null
             order by (p.mrp is not null and p.mrp > p.price) desc, coalesce(p.is_featured, false) desc, p.name
             limit 4) t;
    r := r || jsonb_build_object(
      'store_id', sid, 'avg_rating', case when cnt > 0 then avg_r end, 'review_count', cnt,
      'free_delivery', free, 'free_over', case when free then thr end, 'popular', n30 >= 10, 'logo_url', v.logo_url,
      'verified', coalesce(v.store_verified, false), 'prep_minutes', v.store_prep_minutes,
      'open_state', oi->>'state', 'opens_at', oi->>'opens_at', 'opens_usual', coalesce((oi->>'usual')::boolean, false),
      'top_products', tops);
  end loop;
  return r;
end $$;
revoke all on function public.stores_card_info(uuid, jsonb) from public;
grant execute on function public.stores_card_info(uuid, jsonb) to anon, authenticated, service_role;

-- ---------------------------------------------------------------------------------------------------------------
-- 4. Shop page: the shop's phone number is no longer sent (customers do not call shops); + verified, opening time,
--    Kannada name, brand and description of each product
-- ---------------------------------------------------------------------------------------------------------------
create or replace function public.get_store_menu(p_store_id uuid)
returns jsonb language plpgsql stable security definer set search_path to 'public' as $$
declare v public.vendors; cat_name text; oi jsonb;
begin
  select * into v from public.vendors
   where id = p_store_id and is_active and approval_status = 'approved' and store_category_id is not null and vendor_type::text <> 'hotel';
  if v.id is null then return null; end if;
  if not exists (select 1 from public.city_store_settings s where s.city_id = v.city_id and s.stores_enabled)
     or not exists (select 1 from public.city_store_categories cc where cc.city_id = v.city_id and cc.category_id = v.store_category_id and cc.is_enabled) then
    return null;
  end if;
  select c.name into cat_name from public.store_categories c where c.id = v.store_category_id;
  oi := public.store_open_info(v.id);
  return jsonb_build_object(
    'store', jsonb_build_object('id', v.id, 'name', v.name, 'banner_url', v.banner_url, 'address', v.address, 'logo_url', v.logo_url,
                                'category_id', v.store_category_id, 'category_name', cat_name,
                                'is_open', oi->>'state' = 'open', 'prep_minutes', v.store_prep_minutes,
                                'is_verified', coalesce(v.store_verified, false),
                                'open_state', oi->>'state', 'opens_at', oi->>'opens_at', 'opens_usual', coalesce((oi->>'usual')::boolean, false)),
    'categories', coalesce((select jsonb_agg(jsonb_build_object('id', c.id, 'name', c.name) order by c.sort_order, c.name)
                              from public.categories c where c.vendor_id = v.id and c.is_active), '[]'::jsonb),
    'products', coalesce((select jsonb_agg(jsonb_build_object(
                    'id', p.id, 'name', p.name, 'name_kn', p.name_kn, 'brand', p.brand, 'description', p.description, 'image_url', p.image_url,
                    'price', p.price, 'mrp', p.mrp,
                    'unit', p.unit, 'unit_price', up.unit_price, 'unit_label', up.unit_label, 'category_id', p.category_id,
                    'is_available', p.is_available,
                    'is_customizable', p.is_customizable, 'custom_allow_note', p.custom_allow_note, 'custom_allow_photo', p.custom_allow_photo,
                    'custom_note_label', p.custom_note_label, 'custom_required', p.custom_required, 'custom_lead_hours', p.custom_lead_hours,
                    'min_order_qty', p.min_order_qty, 'custom_extra_charge', p.custom_extra_charge, 'needs_quote', p.needs_quote,
                    'variants', coalesce((select jsonb_agg(jsonb_build_object('id', vr.id, 'label', vr.label, 'label_kn', vr.label_kn, 'price', vr.price, 'is_available', vr.is_available) order by vr.price, vr.label)
                                           from public.product_variants vr where vr.product_id = p.id and vr.is_active), '[]'::jsonb))
                    order by p.is_available desc, p.name)
                    from public.products p left join lateral public.parse_unit_price(p.price, p.unit) up on true
                   where p.vendor_id = v.id and p.is_active and p.price > 0), '[]'::jsonb));
end $$;
revoke all on function public.get_store_menu(uuid) from public;
grant execute on function public.get_store_menu(uuid) to anon, authenticated, service_role;

-- ---------------------------------------------------------------------------------------------------------------
-- 5. City Admin store setup: + verified, and how many products of each shop miss a unit, an MRP or a photo
-- ---------------------------------------------------------------------------------------------------------------
create or replace function public.city_admin_get_store_setup(p_city_id uuid)
returns jsonb language plpgsql stable security definer set search_path to 'public' as $$
declare s public.city_store_settings;
begin
  if not (is_city_admin_for(p_city_id) or is_super_admin()) then raise exception 'Not allowed'; end if;
  select * into s from public.city_store_settings where city_id = p_city_id;
  return jsonb_build_object(
    'stores_enabled', coalesce(s.stores_enabled, false),
    'replace_grocery', coalesce(s.replace_grocery, false),
    'radius_km', coalesce(s.radius_km, 5),
    'quote_reply_hours', coalesce(s.quote_reply_hours, 12),
    'quote_valid_hours', coalesce(s.quote_valid_hours, 24),
    'delivery', jsonb_build_object(
      'express_enabled', coalesce(s.express_enabled, true), 'express_extra_fee', coalesce(s.express_extra_fee, 0),
      'scheduled_enabled', coalesce(s.scheduled_enabled, true), 'scheduled_discount', coalesce(s.scheduled_discount, 0),
      'slot_first_hour', coalesce(s.slot_first_hour, 8), 'slot_last_hour', coalesce(s.slot_last_hour, 21), 'slot_minutes', coalesce(s.slot_minutes, 120),
      'lead_minutes', coalesce(s.scheduled_lead_minutes, 120), 'max_days', coalesce(s.scheduled_max_days, 2),
      'prep_window_minutes', coalesce(s.scheduled_prep_window_minutes, 60)),
    'categories', coalesce((
      select jsonb_agg(jsonb_build_object(
               'id', c.id, 'key', c.key, 'name', c.name, 'name_kn', c.name_kn, 'template', c.template, 'is_active', c.is_active,
               'image_url', coalesce(cc.image_url, c.image_url),
               'enabled', coalesce(cc.is_enabled, false), 'commission_percent', coalesce(cc.commission_percent, 10), 'cod_limit', cc.cod_limit,
               'store_count', (select count(*) from public.vendors v where v.store_category_id = c.id and v.city_id = p_city_id))
             order by c.sort_order, c.name)
      from public.store_categories c
      left join public.city_store_categories cc on cc.category_id = c.id and cc.city_id = p_city_id), '[]'::jsonb),
    'shops', coalesce((
      select jsonb_agg(jsonb_build_object(
               'id', v.id, 'name', v.name, 'vendor_type', v.vendor_type, 'store_category_id', v.store_category_id,
               'requested_category_id', v.requested_store_category_id, 'cod_limit', v.store_cod_limit,
               'prep_minutes', v.store_prep_minutes, 'is_active', v.is_active, 'approval_status', v.approval_status,
               'has_location', (v.latitude is not null and v.longitude is not null), 'banner_url', v.banner_url, 'logo_url', v.logo_url, 'phone', v.phone,
               'verified', coalesce(v.store_verified, false), 'verified_at', v.store_verified_at,
               'product_count', pc.total, 'missing_unit', pc.no_unit, 'missing_mrp', pc.no_mrp, 'missing_photo', pc.no_photo)
             order by v.name)
      from public.vendors v
      left join lateral (
        select count(*) as total,
               count(*) filter (where nullif(btrim(coalesce(p.unit, '')), '') is null) as no_unit,
               count(*) filter (where p.mrp is null or p.mrp <= 0) as no_mrp,
               count(*) filter (where nullif(btrim(coalesce(p.image_url, '')), '') is null) as no_photo
          from public.products p where p.vendor_id = v.id and p.is_active) pc on true
      where v.city_id = p_city_id and v.vendor_type::text <> 'hotel'), '[]'::jsonb));
end $$;

-- ---------------------------------------------------------------------------------------------------------------
-- 6. "Notify me" when an out-of-stock item is back
-- ---------------------------------------------------------------------------------------------------------------
create table if not exists public.store_stock_alerts (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  product_id uuid not null references public.products(id) on delete cascade,
  created_at timestamptz not null default now(),
  notified_at timestamptz,
  unique (user_id, product_id)
);
alter table public.store_stock_alerts enable row level security;
drop policy if exists store_stock_alerts_own_read on public.store_stock_alerts;
create policy store_stock_alerts_own_read on public.store_stock_alerts for select to authenticated using (user_id = auth.uid());
create index if not exists store_stock_alerts_pending_idx on public.store_stock_alerts (product_id) where notified_at is null;

create or replace function public.store_notify_me(p_product_id uuid, p_on boolean default true)
returns jsonb language plpgsql security definer set search_path to 'public' as $$
declare pr public.products;
begin
  if auth.uid() is null then raise exception 'Please log in first.'; end if;
  if not coalesce(p_on, true) then
    delete from public.store_stock_alerts where user_id = auth.uid() and product_id = p_product_id;
    return jsonb_build_object('product_id', p_product_id, 'on', false);
  end if;
  select p.* into pr from public.products p join public.vendors v on v.id = p.vendor_id
   where p.id = p_product_id and p.is_active and v.store_category_id is not null and v.is_active;
  if pr.id is null then raise exception 'This product is not available.'; end if;
  if (select count(*) from public.store_stock_alerts where user_id = auth.uid() and notified_at is null) >= 50 then
    raise exception 'You already asked to be told about 50 items. Remove one first.';
  end if;
  insert into public.store_stock_alerts (user_id, product_id) values (auth.uid(), p_product_id)
  on conflict (user_id, product_id) do update set notified_at = null, created_at = now();
  return jsonb_build_object('product_id', p_product_id, 'on', true);
end $$;
revoke all on function public.store_notify_me(uuid, boolean) from public, anon;
grant execute on function public.store_notify_me(uuid, boolean) to authenticated, service_role;

create or replace function public.store_my_stock_alerts()
returns jsonb language sql stable security definer set search_path to 'public' as $$
  select coalesce(jsonb_agg(a.product_id), '[]'::jsonb) from public.store_stock_alerts a where a.user_id = auth.uid() and a.notified_at is null
$$;
revoke all on function public.store_my_stock_alerts() from public, anon;
grant execute on function public.store_my_stock_alerts() to authenticated, service_role;

create or replace function public.trg_store_stock_back()
returns trigger language plpgsql security definer set search_path to 'public' as $$
declare shop text;
begin
  if new.is_available and new.is_active and not coalesce(old.is_available, false) then
    select v.name into shop from public.vendors v where v.id = new.vendor_id;
    insert into public.notifications (user_id, user_type, title, body, data)
    select a.user_id, 'customer', 'Back in stock', new.name || ' is back at ' || coalesce(shop, 'the shop') || '.',
           jsonb_build_object('type', 'stock_back', 'product_id', new.id, 'store_id', new.vendor_id)
      from public.store_stock_alerts a where a.product_id = new.id and a.notified_at is null;
    update public.store_stock_alerts set notified_at = now() where product_id = new.id and notified_at is null;
  end if;
  return new;
end $$;
revoke all on function public.trg_store_stock_back() from public, anon, authenticated;
drop trigger if exists trg_store_stock_back on public.products;
create trigger trg_store_stock_back after update of is_available on public.products
  for each row when (new.is_available is distinct from old.is_available) execute function public.trg_store_stock_back();

-- ---------------------------------------------------------------------------------------------------------------
-- 7. "Buy again": items from the customer's own delivered shop orders (last 90 days) that are still on sale
-- ---------------------------------------------------------------------------------------------------------------
create or replace function public.store_buy_again(p_limit int default 12)
returns jsonb language sql stable security definer set search_path to 'public' as $$
  select coalesce(jsonb_agg(row_to_json(t)::jsonb order by t.last_at desc), '[]'::jsonb) from (
    select distinct on (p.id) p.id as product_id, p.name, p.image_url, p.price, p.mrp, p.unit, p.min_order_qty,
           (p.is_customizable or exists (select 1 from public.product_variants x where x.product_id = p.id and x.is_active)) as needs_choice,
           p.needs_quote, v.id as store_id, v.name as store_name, public.is_vendor_open_now(v.id) as is_open, o.delivered_at as last_at
      from public.orders o
      join public.order_items oi on oi.order_id = o.id
      join public.products p on p.id = oi.product_id
      join public.vendors v on v.id = p.vendor_id
     where o.customer_id = auth.uid() and o.status = 'delivered' and o.delivered_at > now() - interval '90 days'
       and v.store_category_id is not null and v.is_active and v.approval_status = 'approved'
       and p.is_active and p.is_available and p.price > 0
     order by p.id, o.delivered_at desc
  ) t where t.product_id is not null
  limit greatest(1, least(coalesce(p_limit, 12), 30))
$$;
revoke all on function public.store_buy_again(int) from public, anon;
grant execute on function public.store_buy_again(int) to authenticated, service_role;

-- ---------------------------------------------------------------------------------------------------------------
-- 8. Trending searches: what people in the city ordered most from shops in the last 30 days
-- ---------------------------------------------------------------------------------------------------------------
create or replace function public.stores_trending(p_city_id uuid, p_limit int default 8)
returns jsonb language sql stable security definer set search_path to 'public' as $$
  select coalesce(jsonb_agg(t.term order by t.n desc), '[]'::jsonb) from (
    select lower(split_part(oi.product_name, ' - ', 1)) as term, count(distinct o.id) as n
      from public.orders o
      join public.order_items oi on oi.order_id = o.id
      join public.vendors v on v.id = o.vendor_id and v.store_category_id is not null
     where o.city_id = p_city_id and o.status = 'delivered' and o.delivered_at > now() - interval '30 days'
     group by 1 having count(distinct o.id) >= 2
     order by 2 desc limit greatest(1, least(coalesce(p_limit, 8), 12))
  ) t
$$;
revoke all on function public.stores_trending(uuid, int) from public, anon;
grant execute on function public.stores_trending(uuid, int) to authenticated, service_role;

-- ---------------------------------------------------------------------------------------------------------------
-- 9. Shelves on the Stores home: "Under ₹99" and "Deals" (MRP above price), from open shops in range
-- ---------------------------------------------------------------------------------------------------------------
create or replace function public.stores_shelf(p_city_id uuid, p_kind text, p_lat numeric default null, p_lng numeric default null, p_limit int default 16)
returns jsonb language plpgsql stable security definer set search_path to 'public' as $$
declare v_on boolean; v_radius numeric;
begin
  select s.stores_enabled, s.radius_km into v_on, v_radius from public.city_store_settings s where s.city_id = p_city_id;
  if not coalesce(v_on, false) then return '[]'::jsonb; end if;
  v_radius := coalesce(v_radius, 5);
  return coalesce((
    select jsonb_agg(row_to_json(t)::jsonb) from (
      select p.id as product_id, p.name, p.image_url, p.price, p.mrp, p.unit, up.unit_price, up.unit_label, v.id as store_id, v.name as store_name,
             case when p_lat is not null and p_lng is not null and v.latitude is not null then round(public.haversine_km(v.latitude, v.longitude, p_lat, p_lng), 1) end as distance_km,
             p.min_order_qty,
             (p.is_customizable or exists (select 1 from public.product_variants x where x.product_id = p.id and x.is_active)) as needs_choice
        from public.products p
        join public.vendors v on v.id = p.vendor_id
        join public.store_categories c on c.id = v.store_category_id and c.is_active
        join public.city_store_categories cc on cc.city_id = v.city_id and cc.category_id = c.id and cc.is_enabled
        left join lateral public.parse_unit_price(p.price, p.unit) up on true
       where v.city_id = p_city_id and v.is_active and v.approval_status = 'approved'
         and p.is_active and p.is_available and p.price > 0 and not coalesce(p.needs_quote, false) and p.image_url is not null
         and public.is_vendor_open_now(v.id)
         and (p_lat is null or p_lng is null or (v.latitude is not null and public.haversine_km(v.latitude, v.longitude, p_lat, p_lng) <= v_radius))
         and case when p_kind = 'deals' then p.mrp is not null and p.mrp > p.price else p.price <= 99 end
       order by case when p_kind = 'deals' then (p.mrp - p.price) / p.mrp end desc nulls last, p.price asc, p.name
       limit greatest(1, least(coalesce(p_limit, 16), 30))
    ) t), '[]'::jsonb);
end $$;
revoke all on function public.stores_shelf(uuid, text, numeric, numeric, int) from public, anon;
grant execute on function public.stores_shelf(uuid, text, numeric, numeric, int) to authenticated, service_role;

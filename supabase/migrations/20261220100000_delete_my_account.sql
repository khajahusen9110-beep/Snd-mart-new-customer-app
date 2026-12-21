-- Customer self-service account deletion (Play Store requirement), used by the app and the website.
--
-- delete_my_account('DELETE') deletes the signed-in customer's own account:
--  * Refuses while an order or a helper booking is still in progress, and for business accounts
--    (vendor, delivery partner, city admin, agent), which are closed by Sndmart support.
--  * Always removes: cart, saved addresses, device tokens, notifications, marketplace saved
--    posts/searches/offers/applications, seller contact details, and every login session.
--  * Marketplace posts by this customer are hidden.
--  * If the customer has no order history and nothing else points at the account, the account is
--    deleted completely. Otherwise the profile is kept only so past orders and payments stay
--    correct, with the name, phone and email removed, and the old login is blocked for good, so
--    the same phone number can sign up again as a new customer.
-- Wallet cashback is not paid out; the app and website say so before the customer confirms.

create table if not exists public.account_deletions (
  id bigint generated always as identity primary key,
  user_id uuid not null,
  action text not null check (action in ('deleted', 'anonymized')),
  order_count integer not null default 0,
  source text,
  created_at timestamptz not null default now()
);
alter table public.account_deletions enable row level security;
revoke all on public.account_deletions from public, anon, authenticated;
grant select on public.account_deletions to service_role;

create or replace function public.delete_my_account(p_confirm text, p_source text default null)
returns jsonb
language plpgsql
security definer
set search_path = public, auth
as $$
declare
  v_uid uuid := auth.uid();
  v_role text;
  v_orders int;
  v_action text;
begin
  if v_uid is null then
    raise exception 'Please log in to delete your account';
  end if;
  if coalesce(upper(trim(p_confirm)), '') <> 'DELETE' then
    raise exception 'Please confirm that you want to delete your account';
  end if;

  select role into v_role from public.profiles where id = v_uid;
  if v_role is not null and v_role <> 'customer' then
    raise exception 'This is a business account. Please contact Sndmart support to close it';
  end if;
  if exists (select 1 from public.vendors where user_id = v_uid)
     or exists (select 1 from public.delivery_partners where user_id = v_uid)
     or exists (select 1 from public.city_admins where user_id = v_uid)
     or exists (select 1 from public.agents where user_id = v_uid) then
    raise exception 'This is a business account. Please contact Sndmart support to close it';
  end if;

  if exists (select 1 from public.orders
             where customer_id = v_uid and status not in ('delivered', 'cancelled', 'rejected')) then
    raise exception 'You have an order in progress. You can delete your account after it is delivered or cancelled';
  end if;
  if exists (select 1 from public.helper_bookings
             where customer_id = v_uid
               and status in ('pending_payment', 'requested', 'accepted', 'on_the_way', 'started')) then
    raise exception 'You have a helper booking in progress. You can delete your account after it is finished or cancelled';
  end if;

  select count(*) into v_orders from public.orders where customer_id = v_uid;

  -- Personal data that is always removed
  delete from public.cart_items where user_id = v_uid;
  delete from public.customer_addresses where user_id = v_uid;
  delete from public.device_tokens where user_id::text = v_uid::text;
  delete from public.notifications where user_id = v_uid;
  update public.helper_bookings set contact_phone = null where customer_id = v_uid;

  -- Marketplace
  update public.mp_listings set status = 'hidden'
   where seller_id = v_uid and status in ('draft', 'pending_review', 'live');
  delete from public.mp_listing_private where listing_id in (select id from public.mp_listings where seller_id = v_uid);
  delete from public.mp_seller_private where user_id = v_uid;
  update public.mp_seller_profiles
     set display_name = 'Deleted user', selfie_video_path = null, id_proof_path = null, updated_at = now()
   where user_id = v_uid;
  delete from public.mp_favorites where user_id = v_uid;
  delete from public.mp_saved_searches where user_id = v_uid;
  delete from public.mp_offers where buyer_id = v_uid;
  delete from public.mp_applications where applicant_id = v_uid;

  -- End every login session
  delete from auth.refresh_tokens where user_id::text = v_uid::text;
  delete from auth.sessions where user_id = v_uid;

  v_action := 'anonymized';
  if v_orders = 0 and not exists (select 1 from public.mp_seller_profiles where user_id = v_uid) then
    begin
      delete from public.user_role_memberships where user_id = v_uid;
      delete from public.profiles where id = v_uid;
      delete from auth.users where id = v_uid;
      v_action := 'deleted';
    exception when foreign_key_violation then
      v_action := 'anonymized';  -- something else still points at the account: keep it, without personal data
    end;
  end if;

  if v_action = 'anonymized' then
    update public.profiles
       set is_active = false, full_name = 'Deleted Customer', phone = null, email = null,
           current_device_session = null, updated_at = now()
     where id = v_uid;
    delete from auth.identities where user_id = v_uid;
    update auth.users
       set phone = null, phone_confirmed_at = null, email = null, email_confirmed_at = null,
           raw_user_meta_data = '{}'::jsonb, banned_until = 'infinity'::timestamptz, updated_at = now()
     where id = v_uid;
  end if;

  insert into public.account_deletions(user_id, action, order_count, source)
  values (v_uid, v_action, v_orders, left(p_source, 20));

  return jsonb_build_object('action', v_action, 'order_count', v_orders);
end;
$$;

revoke execute on function public.delete_my_account(text, text) from public, anon;
grant execute on function public.delete_my_account(text, text) to authenticated, service_role;

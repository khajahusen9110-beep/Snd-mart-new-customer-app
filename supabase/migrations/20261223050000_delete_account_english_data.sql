-- Fluento (English app): "Delete my account" also removes the learner's English data
-- (en_learners, en_calls with transcripts, en_mistakes). Same function as before plus three deletes.
-- NOT applied live yet: waits for the owner's yes. Grants are kept by CREATE OR REPLACE.
CREATE OR REPLACE FUNCTION public.delete_my_account(p_confirm text, p_source text DEFAULT NULL::text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'auth'
AS $function$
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

  delete from public.cart_items where user_id = v_uid;
  delete from public.customer_addresses where user_id = v_uid;
  delete from public.device_tokens where user_id::text = v_uid::text;
  delete from public.notifications where user_id = v_uid;
  update public.helper_bookings set contact_phone = null where customer_id = v_uid;

  -- Fluento (English app) data: call transcripts, mistakes, learner profile.
  delete from public.en_calls where user_id = v_uid;
  delete from public.en_mistakes where user_id = v_uid;
  delete from public.en_learners where user_id = v_uid;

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
      v_action := 'anonymized';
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
$function$;

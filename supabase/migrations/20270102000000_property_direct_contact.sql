-- Property posts no longer use "Make an offer": a signed-in buyer asks for the owner's WhatsApp number directly.
-- Second-hand posts keep offers.
--
-- The number, the unlock fee (when a City Admin switches it on), the exact place and the rating all hang on an
-- accepted mp_offers row. So asking for a number writes one that is accepted from the start, marked is_contact,
-- and everything after it (mp_get_contact, mp_unlock_*, mp_offer_location, mp_rate_seller) works unchanged.
--
-- The owner no longer approves each buyer, so one buyer can ask for at most 10 new numbers in 24 hours, and a block
-- in either direction still stops it.

alter table public.mp_offers add column if not exists is_contact boolean not null default false;

create or replace function public.mp_request_contact(p_listing_id uuid)
returns uuid
language plpgsql security definer set search_path to 'public' as $$
declare v_uid uuid := auth.uid(); l public.mp_listings; v_kind text; v_id uuid; v_new uuid := gen_random_uuid();
begin
  if v_uid is null then raise exception 'AUTH_REQUIRED'; end if;
  select * into l from public.mp_listings where id = p_listing_id and status = 'live';
  if not found then raise exception 'LISTING_NOT_AVAILABLE'; end if;
  if l.seller_id = v_uid then raise exception 'OWN_LISTING'; end if;
  select c.listing_kind::text into v_kind from public.mp_categories c where c.id = l.category_id;
  if v_kind is distinct from 'property' then raise exception 'NOT_PROPERTY'; end if;
  if exists (select 1 from public.mp_user_blocks b
             where (b.blocker_id = v_uid and b.blocked_id = l.seller_id) or (b.blocker_id = l.seller_id and b.blocked_id = v_uid)) then
    raise exception 'BLOCKED';
  end if;

  -- one buyer at a time, so two taps cannot make two rows or pass the daily limit
  perform pg_advisory_xact_lock(hashtext('mp_contact:' || v_uid::text));

  select id into v_id from public.mp_offers
    where listing_id = l.id and buyer_id = v_uid and status = 'accepted' order by created_at desc limit 1;
  if v_id is not null then return v_id; end if;

  if (select count(*) from public.mp_offers
      where buyer_id = v_uid and is_contact and created_at > now() - interval '24 hours') >= 10 then
    raise exception 'TOO_MANY_CONTACTS';
  end if;

  update public.mp_offers set status = 'withdrawn', responded_at = now()
    where listing_id = l.id and buyer_id = v_uid and status = 'pending';

  insert into public.mp_offers(id, thread_id, listing_id, buyer_id, amount, made_by, status, responded_at, expires_at, is_contact)
  values (v_new, v_new, l.id, v_uid, greatest(coalesce(l.price, 0), 1), 'buyer', 'accepted', now(), now() + interval '90 days', true);
  return v_new;
end $$;
revoke all on function public.mp_request_contact(uuid) from public, anon;
grant execute on function public.mp_request_contact(uuid) to authenticated;

-- The owner hears "a buyer asked for your number", not "New offer". Only the is_contact branch is new.
create or replace function public.trg_mp_offer_notify()
 returns trigger
 language plpgsql
 security definer
 set search_path to 'public'
as $function$
declare
  l public.mp_listings;
  v_maker uuid;
  v_other uuid;
  v_title text;
  v_body text;
  v_amt text;
begin
  select * into l from public.mp_listings where id = new.listing_id;
  if not found then return new; end if;

  v_maker := case when new.made_by = 'buyer' then new.buyer_id else l.seller_id end;
  v_other := case when new.made_by = 'buyer' then l.seller_id else new.buyer_id end;
  v_amt := '₹' || to_char(new.amount, 'FM99,99,99,990');

  if tg_op = 'INSERT' then
    if new.is_contact then
      v_title := 'A buyer asked for your number';
      v_body  := 'A buyer can now contact you about "' || left(l.title, 60) || '". Open My offers to see their number.';
    elsif new.depth = 0 then
      v_title := 'New offer: ' || v_amt;
      v_body  := 'Someone made an offer on "' || left(l.title, 60) || '". Open My offers to reply.';
    else
      v_title := 'Counter offer: ' || v_amt;
      v_body  := 'New counter offer on "' || left(l.title, 60) || '". Open My offers to reply.';
    end if;
    perform public.create_user_notification(v_other, 'customer', v_title, v_body,
      jsonb_build_object('type', 'market_offer', 'listing_id', new.listing_id, 'offer_id', new.id));

  elsif tg_op = 'UPDATE' and new.status is distinct from old.status then
    if new.status = 'accepted' then
      perform public.create_user_notification(v_maker, 'customer', 'Offer accepted!',
        'Your offer of ' || v_amt || ' on "' || left(l.title, 60) || '" was accepted. Open My offers to see the phone number.',
        jsonb_build_object('type', 'market_offer_accepted', 'listing_id', new.listing_id, 'offer_id', new.id));
    elsif new.status = 'rejected' then
      perform public.create_user_notification(v_maker, 'customer', 'Offer not accepted',
        'Your offer of ' || v_amt || ' on "' || left(l.title, 60) || '" was not accepted. You can make a new offer.',
        jsonb_build_object('type', 'market_offer_rejected', 'listing_id', new.listing_id, 'offer_id', new.id));
    elsif new.status = 'withdrawn' then
      perform public.create_user_notification(v_other, 'customer', 'Offer withdrawn',
        'An offer on "' || left(l.title, 60) || '" was withdrawn.',
        jsonb_build_object('type', 'market_offer_withdrawn', 'listing_id', new.listing_id, 'offer_id', new.id));
    end if;
  end if;
  return new;
exception when others then
  return new;
end;
$function$;

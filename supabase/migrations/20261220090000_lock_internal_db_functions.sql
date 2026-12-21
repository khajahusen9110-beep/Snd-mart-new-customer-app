-- Security fix: stop logged-out (anon) and logged-in (authenticated) callers from running
-- internal database functions through /rest/v1/rpc/<name>.
--
-- Found on 20 Dec 2026: these SECURITY DEFINER functions had no login or role check and could be
-- called by anyone with the public anon key (it ships in the app and the website). For example
-- cancel_order treated a caller with no session as an internal call, so anyone could cancel any
-- order that is not yet delivered and record any refund amount; reserve_inventory could empty the
-- stock of any product; create_delivery_earning could add rider earnings.
--
-- Checked before writing this:
--  * None of these names is called from the customer app, customer website, vendor app, partner
--    app, city admin, super admin, agent or veg-market repos, except the ones in GROUP B below.
--  * No policy, view or SECURITY INVOKER function in public calls a GROUP A function.
--  * Every pg_cron job runs as postgres, and the edge functions that call api_guard_check and
--    voice_campaign_claim_targets use the service role key. Both keep access.
-- Triggers and other SECURITY DEFINER functions keep working: they run as the function owner.

do $$
declare
  -- GROUP A: internal only (cron, triggers, other database functions, service role).
  internal_only text[] := array[
    'api_guard_check','apply_cod_advance','apply_group_advance','assign_nearest_delivery_partner',
    'auto_offline_stale_delivery_partners','auto_prepare_order','calculate_city_delivery_charge',
    'calculate_order_delivery_fee','calculate_order_totals','cancel_unpaid_upi_orders','check_rate_limit',
    'cleanup_long_inactive_cart_items','create_delivery_assignment','create_delivery_earning',
    'delivery_dashboard_metrics','delivery_partner_accept_assignment','delivery_partner_deliver',
    'delivery_partner_pickup','expire_stale_delivery_assignments','expire_unanswered_vendor_orders',
    'expire_wallet_lots','generate_delivery_otp','group_dispatch_retry','group_redispatch','group_try_dispatch',
    'log_order_event','notify_city_admins','notify_customer_order_event','notify_new_order_alerts',
    'notify_vendor_order_event','prepare_order_for_processing','record_delivery_location','reserve_inventory',
    'restore_inventory_for_order','rls_auto_enable',
    'select_and_log_cancelled_order_recovery_notifications','select_and_log_cart_abandoned_notifications',
    'select_and_log_category_winback_food_notifications','select_and_log_category_winback_grocery_notifications',
    'select_and_log_checkout_abandoned_notifications','select_and_log_favourite_item_offer_notifications',
    'select_and_log_high_value_loyalty_notifications','select_and_log_inactive_winback_notifications',
    'select_and_log_never_ordered_nudge_notifications','select_and_log_offer_not_redeemed_notifications',
    'select_and_log_payment_failed_recovery_notifications','set_my_customer_city_by_location',
    'split_order_by_vendor','telecaller_detect_conversions','trg_send_telegram_new_order_for',
    'update_delivery_status','veg_market_set_site_discount','vendor_dashboard_metrics',
    'voice_campaign_claim_targets'
  ];
  -- GROUP B: called by the apps only after login. Logged-out callers lose access; logged-in keep it.
  login_required text[] := array[
    'apply_agent_code','apply_referral_code','cancel_order','get_customer_delivery_options',
    'helper_create_booking_v2','safe_order_cancel','vendor_discard_website_draft',
    'vendor_remove_website_domain','vendor_reset_website_preview_link','vendor_save_website_design'
  ];
  f record;
begin
  for f in
    select p.oid::regprocedure as sig, p.proname
    from pg_proc p join pg_namespace n on n.oid = p.pronamespace
    where n.nspname = 'public' and (p.proname = any(internal_only) or p.proname = any(login_required))
  loop
    execute format('revoke execute on function %s from public, anon', f.sig);
    if f.proname = any(internal_only) then
      execute format('revoke execute on function %s from authenticated', f.sig);
    else
      execute format('grant execute on function %s to authenticated', f.sig);
    end if;
    execute format('grant execute on function %s to service_role', f.sig);
  end loop;
end $$;

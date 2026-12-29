package com.example.data.remote

import com.example.data.model.*
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface SupabaseApi {

    // --- AUTH ENDPOINTS ---

    @POST("auth/v1/otp")
    suspend fun signInWithOtp(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<ResponseBody>

    @POST("auth/v1/signup")
    suspend fun signup(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/verify")
    suspend fun verifyOtp(
        @Body body: Map<String, String>
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/token?grant_type=password")
    suspend fun loginWithPassword(
        @Body body: Map<String, String>
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/token?grant_type=id_token")
    suspend fun loginWithGoogleIdToken(
        @Body body: Map<String, String>
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/token?grant_type=refresh_token")
    suspend fun refreshSession(
        @Body body: Map<String, String>
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/logout")
    suspend fun signOut(
        @Query("scope") scope: String
    ): Response<ResponseBody>

    /** Right after login: ends this account's older sessions of the given app only. */
    @POST("rest/v1/rpc/app_session_start")
    suspend fun startAppSession(@Body body: Map<String, String>): Response<ResponseBody>

    // --- CITIES ---

    @GET("rest/v1/cities")
    suspend fun getCities(
        @Query("status") status: String = "eq.active",
        @Query("order") order: String = "name.asc"
    ): Response<List<City>>

    @GET("rest/v1/cities")
    suspend fun getCityById(
        @Query("id") idQuery: String,
        @Query("select") select: String = "*"
    ): Response<List<City>>

    // --- CITY DETECTION RPC ---

    @POST("rest/v1/rpc/find_city_for_location")
    suspend fun findCityForLocation(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<List<CityLocationResult>>

    // --- PROFILES ---

    @GET("rest/v1/profiles")
    suspend fun getProfile(
        @Query("id") idQuery: String
    ): Response<List<Profile>>

    @Headers("Prefer: resolution=merge-duplicates,return=representation")
    @POST("rest/v1/profiles")
    suspend fun createProfile(
        @Body profile: Profile
    ): Response<List<Profile>>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/profiles")
    suspend fun updateProfile(
        @Query("id") idQuery: String,
        @Body profile: Map<String, @JvmSuppressWildcards Any?>
    ): Response<List<Profile>>

    // --- CATEGORIES ---

    @GET("rest/v1/categories")
    suspend fun getCategories(
        @Query("select") select: String? = null,
        @Query("is_active") isActive: String = "eq.true",
        @Query("order") order: String = "sort_order.asc",
        @Query("vendor_type", encoded = true) vendorType: String? = null,
        @Query("vendor_id") vendorId: String? = null,
        @Query("city_id") cityId: String? = null
    ): Response<List<Category>>

    // --- VENDORS ---

    @GET("rest/v1/vendors")
    suspend fun getVendors(
        @Query("city_id") cityId: String,
        @Query("approval_status") approvalStatus: String = "eq.approved",
        @Query("vendor_type") vendorType: String? = null,
        @Query("is_active") isActive: String? = null,
        @Query("name", encoded = true) name: String? = null,
        @Query("effective_price_tier") priceTier: String? = null,
        @Query("select") select: String = "id,name,banner_url,is_active,is_featured,is_open,address,latitude,longitude,opening_time,closing_time",
        @Query("order") order: String = "is_active.desc,is_featured.desc.nullslast,name.asc",
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null
    ): Response<List<Vendor>>

    @GET("rest/v1/vendors")
    suspend fun getVendorsByIds(
        @Query("id") idInQuery: String,
        @Query("select") select: String = "id,name,banner_url"
    ): Response<List<Vendor>>

    @GET("rest/v1/vendors")
    suspend fun getVendorById(
        @Query("id") idQuery: String,
        @Query("select") select: String = "id,name,banner_url,is_active,is_featured,is_open,address,latitude,longitude,opening_time,closing_time"
    ): Response<List<Vendor>>

    @GET("rest/v1/vendor_operating_hours")
    suspend fun getVendorOperatingHours(
        @Query("vendor_id") vendorId: String,
        @Query("is_active") isActive: String? = "eq.true",
        @Query("select") select: String = "id,vendor_id,start_time,end_time,is_active"
    ): Response<List<OperatingSlot>>

    // --- PRODUCTS ---

    @GET("rest/v1/products")
    suspend fun getProducts(
        @Query("is_active") isActive: String? = null,
        @Query("category_id") categoryId: String? = null,
        @Query("vendor_id") vendorId: String? = null,
        @Query("name", encoded = true) name: String? = null,
        @Query("select") select: String? = null,
        @Query("order") order: String? = null,
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null
    ): Response<List<Product>>

    // First items of many hotels in one request (hotel cards): products.limit applies to each vendor.
    @GET("rest/v1/vendors")
    suspend fun getVendorsTopProducts(
        @Query("id") idFilter: String,
        @Query("select") select: String = "id,products(id,vendor_id,name,image_url,price,is_featured,is_available,created_at)",
        @Query("products.is_active") productsActive: String = "eq.true",
        @Query("products.order") productsOrder: String = "is_featured.desc,created_at.desc",
        @Query("products.limit") productsLimit: Int = 7
    ): Response<List<VendorTopProducts>>

    // Featured grocery products (admin-starred), for the home "Featured Products" row.
    @GET("rest/v1/products")
    suspend fun getFeaturedGroceryProducts(
        @Query("is_active") isActive: String = "eq.true",
        @Query("is_featured") isFeatured: String = "eq.true",
        @Query("vendor_id") vendorId: String = "is.null",
        @Query("select") select: String,
        @Query("order") order: String = "name.asc",
        @Query("limit") limit: Int = 40
    ): Response<List<Product>>

    @GET("rest/v1/products")
    suspend fun getProductById(
        @Query("id") idQuery: String
    ): Response<List<Product>>

    @GET("rest/v1/products")
    suspend fun getProductsByIds(
        @Query("id") idInQuery: String,
        @Query("select") select: String? = null
    ): Response<List<Product>>

    // --- PRODUCT CITY STOCK ---

    // Explicit `select` on every product_city_stock read: this table's RLS read policy is
    // public (needed for price/stock display to anonymous shoppers), so an admin-only column
    // like cost_price must never be reachable via a default `select=*` from this app.
    @GET("rest/v1/product_city_stock")
    suspend fun getProductCityStock(
        @Query("city_id") cityId: String,
        @Query("select") select: String = "product_id,city_id,price,mrp,stock_qty,is_available,is_active"
    ): Response<List<ProductCityStock>>

    @GET("rest/v1/product_city_stock")
    suspend fun getProductCityStockBatch(
        @Query("city_id") cityId: String,
        @Query("product_id") productIdsQuery: String,
        @Query("select") select: String = "product_id,price,mrp,stock_qty,is_available"
    ): Response<List<ProductCityStock>>

    @GET("rest/v1/product_city_stock")
    suspend fun getSingleProductCityStock(
        @Query("product_id") productId: String,
        @Query("city_id") cityId: String,
        @Query("select") select: String = "product_id,city_id,price,mrp,stock_qty,is_available,is_active"
    ): Response<List<ProductCityStock>>

    // --- CART ITEMS ---

    @GET("rest/v1/cart_items")
    suspend fun getCartItems(
        @Query("user_id") userId: String
    ): Response<List<CartItem>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/cart_items")
    suspend fun insertCartItem(
        @Body item: CartItem
    ): Response<List<CartItem>>

    // Moshi leaves out null fields, so cart rows can have different keys (one with a size, one
    // without); PostgREST rejects such a bulk insert with HTTP 400 unless the columns are named.
    @POST("rest/v1/cart_items")
    suspend fun insertCartItemsBulk(
        @Body items: List<CartItem>,
        @Query("columns") columns: String = "user_id,product_id,variant_id,vendor_id,city_id,quantity,custom_note,custom_photo_path,quote_id,quote_price"
    ): Response<ResponseBody>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/cart_items")
    suspend fun updateCartItemQuantity(
        @Query("id") idQuery: String,
        @Body body: Map<String, Int>
    ): Response<List<CartItem>>

    @DELETE("rest/v1/cart_items")
    suspend fun deleteCartItem(
        @Query("id") idQuery: String
    ): Response<ResponseBody>

    @DELETE("rest/v1/cart_items")
    suspend fun clearCartForUser(
        @Query("user_id") userIdQuery: String
    ): Response<ResponseBody>

    // --- ADDRESSES ---

    @GET("rest/v1/customer_addresses")
    suspend fun getAddresses(
        @Query("user_id") userId: String,
        @Query("order") order: String = "is_default.desc,id.desc"
    ): Response<List<CustomerAddress>>

    @GET("rest/v1/customer_addresses")
    suspend fun getCustomerAddresses(
        @Query("user_id") userId: String,
        @Query("order") order: String = "is_default.desc,id.desc"
    ): Response<List<CustomerAddress>>

    @GET("rest/v1/customer_addresses")
    suspend fun getAddressById(
        @Query("id") idQuery: String
    ): Response<List<CustomerAddress>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/customer_addresses")
    suspend fun insertAddress(
        @Body address: CustomerAddress
    ): Response<List<CustomerAddress>>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/customer_addresses")
    suspend fun updateAddress(
        @Query("id") idQuery: String,
        @Body body: Map<String, @JvmSuppressWildcards Any?>
    ): Response<List<CustomerAddress>>

    @DELETE("rest/v1/customer_addresses")
    suspend fun deleteAddress(
        @Query("id") idQuery: String
    ): Response<ResponseBody>

    // --- DELIVERY SETTINGS & RPC ---

    @GET("rest/v1/city_delivery_settings")
    suspend fun getCityDeliverySettings(
        @Query("city_id") cityId: String
    ): Response<List<CityDeliverySettings>>

    // City Admin home-page switches (Most Selling / Recently Viewed / food banner order).
    @GET("rest/v1/city_home_section_settings")
    suspend fun getHomeSectionSettings(
        @Query("city_id") cityIdEq: String,
        @Query("select") select: String = "show_most_selling,show_recently_viewed,food_banner_before_categories",
        @Query("limit") limit: Int = 1
    ): Response<List<HomeSectionSettings>>

    // City Admin accent colors + optional banner photos (one row per city).
    @GET("rest/v1/city_theme_settings")
    suspend fun getCityTheme(
        @Query("city_id") cityIdEq: String,
        @Query("select") select: String = "*",
        @Query("limit") limit: Int = 1
    ): Response<List<CityThemeRow>>

    @GET("rest/v1/delivery_zones")
    suspend fun getDeliveryZones(
        @Query("city_id") cityId: String,
        @Query("is_active") isActive: String = "eq.true",
        @Query("order") order: String = "created_at.asc"
    ): Response<List<DeliveryZone>>

    @POST("rest/v1/rpc/calculate_delivery_fee")
    suspend fun calculateDeliveryFee(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Double>

    // Delivery / handling / platform fee by order amount + "add Rs X more" nudges (City Admin fee rules)
    @POST("rest/v1/rpc/get_checkout_fees")
    suspend fun getCheckoutFees(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // Remote control: banners, notices and flags from the City Admin (no app update needed)
    // Own delivery: the OTP the customer gives to the shop's delivery person (null otp when not applicable)
    @POST("rest/v1/rpc/customer_own_delivery_otp")
    suspend fun customerOwnDeliveryOtp(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/get_remote_config")
    suspend fun getRemoteConfig(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // Shop price quotes
    @POST("rest/v1/rpc/store_quote_request")
    suspend fun storeQuoteRequest(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/store_quotes_mine")
    suspend fun storeQuotesMine(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/store_quote_respond")
    suspend fun storeQuoteRespond(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/store_quote_cancel")
    suspend fun storeQuoteCancel(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/get_handling_fee")
    suspend fun getHandlingFee(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Double>

    // Whether the signed-in customer may pay Cash on Delivery (blocked after repeated cancels).
    @POST("rest/v1/rpc/my_cod_status")
    suspend fun myCodStatus(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Map<String, @JvmSuppressWildcards Any>>

    // "Get offers and order updates on WhatsApp" choice (ticked by default until the customer chooses).
    @POST("rest/v1/rpc/wa_get_my_offers_choice")
    suspend fun getMyOffersChoice(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Map<String, @JvmSuppressWildcards Any>>

    @POST("rest/v1/rpc/wa_set_my_offers_choice")
    suspend fun setMyOffersChoice(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Unit>

    // Saves cooking/delivery instructions on the customer's own order (returns void).
    @POST("rest/v1/rpc/set_order_instructions")
    suspend fun setOrderInstructions(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Unit>

    // Hotel food search: exact (hotel/dish name) match first, then typo-tolerant
    // fuzzy fallback. Returns [{ "vendor_id": "..." }].
    @POST("rest/v1/rpc/search_hotel_vendor_ids")
    suspend fun searchHotelVendorIds(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<List<Map<String, String?>>>

    // Food search by dish: matching hotel ITEMS (exact first, then fuzzy).
    // Returns [{ product_id, vendor_id, vendor_name, vendor_is_open, rank }].
    @POST("rest/v1/rpc/search_hotel_dishes")
    suspend fun searchHotelDishes(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<List<Map<String, @JvmSuppressWildcards Any?>>>

    // Smart Food Search: typo-tolerant + partial-word matched (pg_trgm), exact match first,
    // Veg/Non-Veg/Budget/Rating/Offers filters, 5 sort modes. Every row is already filtered to
    // "open + available right now". Returns full dish rows directly (no second products request).
    @POST("rest/v1/rpc/search_food_items")
    suspend fun searchFoodItems(
        @Body body: Map<String, @JvmSuppressWildcards Any?>
    ): Response<List<SearchFoodItemRow>>

    // Top searched terms in this city over the last 14 days. Returns [{ query, search_count }].
    @POST("rest/v1/rpc/get_trending_food_searches")
    suspend fun getTrendingFoodSearches(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<List<TrendingSearchRow>>

    // Real top-selling items for ONE hotel (by units sold), for the hotel menu's "Recommended" tab.
    @POST("rest/v1/rpc/get_vendor_top_products")
    suspend fun getVendorTopProducts(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<List<TopGroceryRow>>

    // Logs a "committed" search (debounce settled) — used only to build Trending Searches.
    @POST("rest/v1/rpc/log_food_search")
    suspend fun logFoodSearch(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Unit>

    // Active promotional offer for a section ("food" / "grocery"). Returns [] when no offer runs.
    @POST("rest/v1/rpc/get_active_promo")
    suspend fun getActivePromo(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<List<ActivePromoRow>>

    // Most-selling grocery products for a city: product_id + units_sold, ranked.
    @POST("rest/v1/rpc/get_top_grocery_products")
    suspend fun getTopGroceryProducts(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<List<TopGroceryRow>>

    // Most-ordered hotel dishes for a city: product_id + vendor + units_sold, ranked.
    @POST("rest/v1/rpc/get_top_food_products")
    suspend fun getTopFoodProducts(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<List<TopFoodRow>>

    // Price-tier bands, hotels per tier and the most-ordered hotels, in one request.
    @POST("rest/v1/rpc/get_food_home_meta")
    suspend fun getFoodHomeMeta(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<FoodHomeMeta>

    // One dish photo per price tier, for the three budget cards on the Food home.
    @POST("rest/v1/rpc/get_tier_photos")
    suspend fun getTierPhotos(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<List<TierPhotoRow>>

    // Today's Discounts: hotel dishes with a big discount, best first, at most 3 per hotel.
    @POST("rest/v1/rpc/get_todays_discounts")
    suspend fun getTodaysDiscounts(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<List<TodayDiscountRow>>

    // Hotel dishes priced ₹99 or under across the city, for the "99 Store" row.
    @POST("rest/v1/rpc/get_budget_food_products")
    suspend fun getBudgetFoodProducts(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<List<BudgetFoodRow>>

    // This logged-in customer's own recently-viewed products (real product_view analytics
    // history, newest first). Requires auth — returns [] for a signed-out/anon call.
    @POST("rest/v1/rpc/get_recently_viewed_products")
    suspend fun getRecentlyViewedProducts(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<List<RecentlyViewedRow>>

    @POST("rest/v1/rpc/calculate_city_coupon_discount")
    suspend fun calculateCityCouponDiscount(
        @Body body: Map<String, @JvmSuppressWildcards Any?>
    ): Response<ResponseBody>

    // --- COUPONS ---

    @GET("rest/v1/coupons")
    suspend fun getCoupons(
        @Query("city_id") cityId: String,
        @Query("is_active") isActive: String = "eq.true",
        @Query("code") code: String? = null
    ): Response<List<Coupon>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/coupon_usages")
    suspend fun insertCouponUsage(
        @Body usage: CouponUsage
    ): Response<List<CouponUsage>>

    // --- ORDERS ---

    @GET("rest/v1/orders")
    suspend fun getOrders(
        @Query("customer_id") customerId: String,
        @Query("select") select: String? = null,
        @Query("order") order: String = "placed_at.desc",
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null,
        @Query("status") status: String? = null
    ): Response<List<Order>>

    @GET("rest/v1/orders")
    suspend fun getOrderById(
        @Query("id") idQuery: String,
        @Query("select") select: String? = null
    ): Response<List<Order>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/orders")
    suspend fun createOrder(
        @Body order: Order
    ): Response<List<Order>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/order_items")
    suspend fun createOrderItems(
        @Body items: List<OrderItem>
    ): Response<List<OrderItem>>

    // Customer's photo for a made-to-order product (private bucket, own folder only)
    @POST("storage/v1/object/custom-order-photos/{path}")
    suspend fun uploadCustomPhoto(
        @Path("path", encoded = true) path: String,
        @Body body: okhttp3.RequestBody
    ): Response<ResponseBody>

    // Notice hours of made-to-order products in the cart
    @GET("rest/v1/products")
    suspend fun getProductCustomLead(
        @Query("id") idsIn: String,
        @Query("select") select: String = "id,custom_lead_hours,is_customizable"
    ): Response<ResponseBody>

    @GET("rest/v1/order_items")
    suspend fun getOrderItems(
        @Query("order_id") orderId: String
    ): Response<List<OrderItem>>

    @GET("rest/v1/order_status_history")
    suspend fun getOrderStatusHistory(
        @Query("order_id") orderId: String,
        @Query("order") order: String = "created_at.asc"
    ): Response<List<OrderStatusHistory>>

    // --- SAFE CONCURRENT CHECKOUT RPC ---
    // Do NOT manually insert into orders or order_items. These atomic RPC functions
    // calculate authoritative pricing and prevent price tampering/concurrency conflicts.

    // v2 = the same checkout plus cashback coupons and paying part of the order from the wallet
    // (extra parameter p_use_wallet).
    @POST("rest/v1/rpc/checkout_grocery_order_v2")
    suspend fun checkoutGroceryOrder(
        @Body body: RequestBody
    ): Response<ResponseBody>

    @POST("rest/v1/rpc/checkout_food_order_v2")
    suspend fun checkoutFoodOrder(
        @Body body: RequestBody
    ): Response<ResponseBody>

    // A local shop (Stores) has its own checkout on the server.
    @POST("rest/v1/rpc/checkout_store_order_v2")
    suspend fun checkoutStoreOrder(
        @Body body: RequestBody
    ): Response<ResponseBody>

    // Up to 3 shops in one cart: one order per shop, one rider for all of them (cash on delivery for now)
    @POST("rest/v1/rpc/checkout_multi_order")
    suspend fun checkoutMultiOrder(
        @Body body: RequestBody
    ): Response<ResponseBody>

    @POST("rest/v1/rpc/get_cod_advance_quote")
    suspend fun getCodAdvanceQuote(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/get_delivery_eta_config")
    suspend fun getDeliveryEtaConfig(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/is_store_vendor")
    suspend fun isStoreVendor(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // --- SNDMART WALLET & CASHBACK ---

    @POST("rest/v1/rpc/preview_checkout_rewards")
    suspend fun previewCheckoutRewards(
        @Body body: RequestBody
    ): Response<ResponseBody>

    @POST("rest/v1/rpc/get_my_wallet")
    suspend fun getMyWallet(
        @Body body: RequestBody
    ): Response<ResponseBody>

    // --- REFER & EARN ---

    // v2 also returns this city's current reward amounts (City-Admin-editable).
    @POST("rest/v1/rpc/get_my_referral_stats_v2")
    suspend fun getMyReferralStats(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<List<Map<String, @JvmSuppressWildcards Any?>>>

    @POST("rest/v1/rpc/get_my_referral_code")
    suspend fun getMyReferralCode(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<ResponseBody>

    /** Deletes the signed-in customer's own account (needs p_confirm = "DELETE"). */
    @POST("rest/v1/rpc/delete_my_account")
    suspend fun deleteMyAccount(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<ResponseBody>

    @POST("rest/v1/rpc/apply_referral_code")
    suspend fun applyReferralCode(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Unit>

    // Agent program (separate from Refer & Earn) — one-time, permanent link to an agent's code.
    @POST("rest/v1/rpc/apply_agent_code")
    suspend fun applyAgentCode(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Unit>

    // Post-order scratch card reward. Response body is raw JSON (possibly the literal "null"
    // when no card was generated) — parsed manually rather than via a typed Map adapter.
    @POST("rest/v1/rpc/get_my_scratch_card")
    suspend fun getMyScratchCard(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<ResponseBody>

    @POST("rest/v1/rpc/scratch_my_card")
    suspend fun scratchMyCard(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<ResponseBody>

    // Credited-but-unscratched scratch cards from any past order, for a persistent Home
    // reminder — no args, scoped to auth.uid() server-side.
    @POST("rest/v1/rpc/get_my_pending_scratch_cards")
    suspend fun getMyPendingScratchCards(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<ResponseBody>

    @POST("rest/v1/rpc/get_my_wallet_history")
    suspend fun getMyWalletHistory(
        @Body body: RequestBody
    ): Response<ResponseBody>

    // --- PROMO BANNERS (Super Admin) ---

    @GET("rest/v1/promo_banners")
    suspend fun getPromoBanners(
        @Query("placement") placementIn: String,
        @Query("or") cityFilter: String,
        @Query("select") select: String = "id,city_id,placement,image_url,title,subtitle,cta_text,show_text,link_type,link_value,sort_order,starts_at,ends_at",
        @Query("order") order: String = "sort_order.asc",
        @Query("limit") limit: Int = 5
    ): Response<List<PromoBanner>>

    // --- LOCAL ADS (paid banners from local businesses, set per-city by City Admin) ---

    @GET("rest/v1/local_ads")
    suspend fun getLocalAds(
        @Query("city_id") cityIdEq: String,
        @Query("placement") placementIn: String,
        @Query("select") select: String = "id,city_id,advertiser_name,image_url,video_url,media_type,placement,ad_type,link_type,link_value,sort_order,starts_at,ends_at",
        @Query("order") order: String = "sort_order.asc",
        @Query("limit") limit: Int = 5
    ): Response<List<LocalAd>>

    // --- DELIVERY ASSIGNMENTS & PARTNER ---

    @GET("rest/v1/delivery_assignments")
    suspend fun getDeliveryAssignment(
        @Query("order_id") orderId: String,
        @Query("order") order: String = "created_at.desc",
        @Query("limit") limit: Int = 1,
        @Query("select") select: String? = null
    ): Response<List<DeliveryAssignment>>

    // The rider of one of MY orders without the phone number (calls go through the Sndmart masked number)
    @POST("rest/v1/rpc/get_order_rider")
    suspend fun getOrderRider(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<DeliveryPartner?>

    @GET("rest/v1/delivery_partners")
    suspend fun getDeliveryPartner(
        @Query("id") partnerId: String,
        @Query("select") select: String = "id,name,latitude,longitude,vehicle_type,vehicle_number"
    ): Response<List<DeliveryPartner>>

    // --- REVIEWS ---

    @Headers("Prefer: return=representation")
    @POST("rest/v1/vendor_reviews")
    suspend fun submitVendorReview(
        @Body review: VendorReview
    ): Response<List<VendorReview>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/delivery_partner_reviews")
    suspend fun submitDeliveryPartnerReview(
        @Body review: DeliveryPartnerReview
    ): Response<List<DeliveryPartnerReview>>

    @GET("rest/v1/vendor_reviews")
    suspend fun getMyReviews(
        @Query("customer_id") customerId: String,
        @Query("order") order: String = "created_at.desc",
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null
    ): Response<List<VendorReview>>

    @GET("rest/v1/vendor_reviews")
    suspend fun getVendorReviews(
        @Query("vendor_id") vendorId: String,
        @Query("select") select: String = "rating"
    ): Response<List<VendorReview>>

    @GET("rest/v1/delivery_partner_reviews")
    suspend fun getMyDeliveryPartnerReviews(
        @Query("customer_id") customerId: String,
        @Query("order") order: String = "created_at.desc",
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null
    ): Response<List<DeliveryPartnerReview>>

    // --- WALLET ---

    @GET("rest/v1/customer_wallet_transactions")
    suspend fun getWalletTransactions(
        @Query("customer_id") customerId: String,
        @Query("order") order: String = "created_at.desc",
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null
    ): Response<List<CustomerWalletTransaction>>

    @GET("rest/v1/customer_wallet_transactions")
    suspend fun getWalletAmountsForBalance(
        @Query("customer_id") customerId: String,
        @Query("select") select: String = "type,amount"
    ): Response<List<WalletAmountRow>>

    // --- DEVICE TOKENS ---

    @Headers("Prefer: resolution=merge-duplicates")
    @POST("rest/v1/device_tokens")
    suspend fun registerDeviceToken(
        @Body deviceToken: DeviceToken,
        // on_conflict is REQUIRED: without it the upsert merges on the row id (new each
        // time) and duplicate token rows pile up instead of updating the existing one.
        @Query("on_conflict") onConflict: String = "user_id,user_type"
    ): Response<ResponseBody>

    @Headers("Prefer: return=minimal")
    @POST("rest/v1/push_registration_errors")
    suspend fun reportPushRegistrationError(@Body body: Map<String, String>): Response<ResponseBody>

    @Headers("Prefer: return=minimal")
    @PATCH("rest/v1/device_tokens")
    suspend fun deactivateDeviceToken(
        @Query("user_id") userIdQuery: String,
        @Query("user_type") userType: String = "eq.customer",
        @Body body: Map<String, Boolean> = mapOf("active" to false)
    ): Response<ResponseBody>

    // --- NOTIFICATIONS ---

    @GET("rest/v1/notifications")
    suspend fun getCustomerNotifications(
        @Query("user_id") userIdQuery: String,
        @Query("user_type") userType: String = "eq.customer",
        @Query("order") order: String = "created_at.desc",
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int? = null
    ): Response<List<CustomerNotification>>

    @Headers("Prefer: return=minimal")
    @PATCH("rest/v1/notifications")
    suspend fun markNotificationAsRead(
        @Query("id") idQuery: String,
        @Body body: Map<String, @JvmSuppressWildcards Any?> = mapOf("is_read" to true)
    ): Response<ResponseBody>

    @Headers("Prefer: return=minimal")
    @PATCH("rest/v1/notifications")
    suspend fun markAllNotificationsAsRead(
        @Query("user_id") userIdQuery: String,
        @Query("user_type") userType: String = "eq.customer",
        @Body body: Map<String, @JvmSuppressWildcards Any?> = mapOf("is_read" to true)
    ): Response<ResponseBody>

    @Headers("Prefer: count=exact")
    @HEAD("rest/v1/notifications")
    suspend fun countUnreadNotifications(
        @Query("user_id") userId: String,
        // the same number can also be a vendor or a delivery partner: their messages do not belong here
        @Query("user_type") userType: String = "eq.customer",
        @Query("is_read") isRead: String = "eq.false"
    ): Response<Void>

    // --- APP VERSIONS & MAINTENANCE ---

    @GET("rest/v1/app_versions")
    suspend fun getAppVersionInfo(
        @Query("platform") platform: String = "eq.customer_app",
        @Query("select") select: String = "*",
        @Query("limit") limit: Int = 1
    ): Response<List<AppVersionInfo>>

    @GET("rest/v1/app_settings")
    suspend fun getAppSetting(
        @Query("key") key: String = "eq.maintenance_mode",
        @Query("select") select: String = "value",
        @Query("limit") limit: Int = 1
    ): Response<ResponseBody>

    // Search words the dictionary does not know: the AI (Gemini, on the server) explains them once and the server learns them
    @POST("functions/v1/smart-search-ai")
    suspend fun smartSearchAi(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // --- RAZORPAY PAYMENT (EDGE FUNCTIONS) ---

    @POST("functions/v1/create-razorpay-order")
    suspend fun createRazorpayOrder(
        @Body body: CreateRazorpayOrderRequest
    ): Response<ResponseBody>

    @POST("functions/v1/verify-razorpay-payment")
    suspend fun verifyRazorpayPayment(
        @Body body: VerifyRazorpayPaymentRequest
    ): Response<ResponseBody>

    @POST("functions/v1/sync-razorpay-payment")
    suspend fun syncRazorpayPayment(
        @Body body: SyncRazorpayPaymentRequest
    ): Response<ResponseBody>

    @GET("rest/v1/order_cancellations")
    suspend fun getOrderCancellation(
        @Query("order_id") orderId: String,
        @Query("select") select: String = "*",
        @Query("limit") limit: Int = 1
    ): Response<List<OrderCancellation>>

    // --- ANALYTICS (fire-and-forget; Super Admin dashboard only reads these) ---

    // A plain insert, not an upsert: with RLS SELECT on analytics_sessions restricted to
    // admins, anon/authenticated callers can't satisfy the ON CONFLICT check a
    // merge-duplicates upsert needs, so it always fails ("new row violates row-level
    // security policy") and no session row is ever created. A duplicate id (rare — one per
    // process lifetime) just fails the primary key and is caught by the caller, same as
    // before, but a first-time insert now actually succeeds.
    @Headers("Prefer: return=minimal")
    @POST("rest/v1/analytics_sessions")
    suspend fun upsertAnalyticsSession(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<ResponseBody>

    @Headers("Prefer: return=minimal")
    @PATCH("rest/v1/analytics_sessions")
    suspend fun touchAnalyticsSession(
        @Query("id") idQuery: String,
        @Body body: Map<String, String>
    ): Response<ResponseBody>

    @Headers("Prefer: return=minimal")
    @POST("rest/v1/analytics_events")
    suspend fun insertAnalyticsEvent(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<ResponseBody>

    /** Several events in ONE request; `columns` lets rows leave out keys (missing = null). */
    @Headers("Prefer: return=minimal")
    @POST("rest/v1/analytics_events")
    suspend fun insertAnalyticsEvents(
        @Query("columns") columns: String,
        @Body body: List<Map<String, @JvmSuppressWildcards Any>>
    ): Response<ResponseBody>

    // --- STORES ---

    // Stores (local shops next to Food); additive.
    @POST("rest/v1/rpc/get_city_stores_config")
    suspend fun storesGetConfig(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/stores_list")
    suspend fun storesList(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/record_order_location")
    suspend fun recordOrderLocation(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/store_rating_summary")
    suspend fun storeRatingSummary(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/my_pending_review")
    suspend fun myPendingReview(@Body body: Map<String, @JvmSuppressWildcards Any?> = emptyMap()): Response<ResponseBody>

    // the phone's position when checkout opens: the delivery distance (and fee) is measured from it
    @POST("rest/v1/rpc/record_checkout_location")
    suspend fun recordCheckoutLocation(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // The cart's fees by kind: 'food' (a hotel) or 'store' (shops, Kirana, Grocery), the shops in the cart and whether a hotel is among them
    @POST("rest/v1/rpc/get_checkout_fees_v2")
    suspend fun getCheckoutFeesV2(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/stores_card_info")
    suspend fun storesCardInfo(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // Smart search: typos, Kannada <-> English, similar items when nothing matches, closed shops flagged
    @POST("rest/v1/rpc/stores_search_v2")
    suspend fun storesSearchV2(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/search_food_items_v2")
    suspend fun searchFoodItemsV2(
        @Body body: Map<String, @JvmSuppressWildcards Any?>
    ): Response<List<SearchFoodItemRow>>

    @POST("rest/v1/rpc/stores_search")
    suspend fun storesSearch(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/get_store_menu")
    suspend fun storeGetMenu(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // Stores v2: "Notify me", "Buy again", trending searches and the home shelves (login only)
    @POST("rest/v1/rpc/store_notify_me")
    suspend fun storeNotifyMe(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/store_my_stock_alerts")
    suspend fun storeMyStockAlerts(@Body body: Map<String, @JvmSuppressWildcards Any?> = emptyMap()): Response<ResponseBody>

    @POST("rest/v1/rpc/store_buy_again")
    suspend fun storeBuyAgain(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/stores_trending")
    suspend fun storesTrending(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/stores_shelf")
    suspend fun storesShelf(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // Quick Helper
    @POST("rest/v1/rpc/helper_get_config")
    suspend fun helperGetConfig(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // same booking, plus the customer's real position and its accuracy (the nearest matching helper is chosen from it)
    @POST("rest/v1/rpc/helper_create_booking_v2")
    suspend fun helperCreate(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/helper_my_bookings")
    suspend fun helperMyBookings(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/helper_get_booking")
    suspend fun helperGetBooking(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/helper_cancel_booking")
    suspend fun helperCancel(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/helper_rate_booking")
    suspend fun helperRate(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @POST("rest/v1/rpc/helper_request_extension")
    suspend fun helperRequestExtension(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // Advance payment for a booking: create | verify | sync (the server holds the Razorpay secret)
    @POST("functions/v1/helper-payment")
    suspend fun helperPayment(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // Marketplace payments: kind unlock (buyer, to see the seller's number) or boost (seller, feature a post): create | verify | sync
    @POST("functions/v1/market-payment")
    suspend fun marketPayment(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    // The customer's reference photos for a booking (private bucket, own folder only)
    @POST("storage/v1/object/helper-task-photos/{path}")
    suspend fun uploadHelperPhoto(
        @Path("path", encoded = true) path: String,
        @Body body: okhttp3.RequestBody
    ): Response<ResponseBody>

    @POST("storage/v1/object/sign/helper-task-photos/{path}")
    suspend fun helperSignPhoto(
        @Path("path", encoded = true) path: String,
        @Body body: Map<String, @JvmSuppressWildcards Any?>
    ): Response<ResponseBody>

    // --- MARKETPLACE (generic, JSON handled in MarketRepository) ---

    @POST("rest/v1/rpc/{fn}")
    suspend fun mpRpc(@Path("fn") fn: String, @Body body: okhttp3.RequestBody): Response<ResponseBody>

    @GET("rest/v1/{table}")
    suspend fun mpGet(@Path("table") table: String, @QueryMap(encoded = true) query: Map<String, String>): Response<ResponseBody>

    // Marketplace AI helper (translate, scam check)
    @POST("functions/v1/market-ai")
    suspend fun marketAi(@Body body: Map<String, @JvmSuppressWildcards Any?>): Response<ResponseBody>

    @DELETE("rest/v1/{table}")
    suspend fun mpDelete(@Path("table") table: String, @QueryMap(encoded = true) query: Map<String, String>): Response<ResponseBody>

    @POST("rest/v1/{table}")
    suspend fun mpInsert(
        @Path("table") table: String,
        @Header("Prefer") prefer: String,
        @Body body: okhttp3.RequestBody
    ): Response<ResponseBody>
}

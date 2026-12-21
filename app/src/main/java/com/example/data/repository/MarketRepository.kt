package com.example.data.repository

import com.example.data.remote.SupabaseClient
import com.example.data.remote.SupabaseConfig
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Response
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------------------------------------------------
// Marketplace. The server (mp_* tables and functions) decides everything: who may sell, the 5 km rule, review,
// scam checks. This file only asks and shows. Marketplace is OFF in a city until the City Admin turns it on.
// ---------------------------------------------------------------------------------------------------------------

data class MarketSettings(
    val enabled: Boolean,
    val postRadiusKm: Double,
    val bannerTitle: String? = null,
    val bannerSubtitle: String? = null,
    /** The buyer pays this fee (UPI) before the seller's WhatsApp opens. Set by the City Admin; 0 / off = free. */
    val unlockFee: Double = 0.0,
    /** A seller can pay this to show a post at the top for [boostDays] days. */
    val boostEnabled: Boolean = false,
    val boostPrice: Double = 0.0,
    val boostDays: Int = 7,
    /** "Usually checked within N hours", shown while a new seller waits. */
    val reviewHours: Int = 24,
    /** Before the launch SQL the server needs these (true); after it each city decides. */
    val requireListingVideo: Boolean = true,
    val requirePlaceSelfie: Boolean = true,
    /** The seller's selfie video is optional once the launch SQL has run. */
    val sellerVideoRequired: Boolean = true,
    /** The server has the launch SQL: filters, Jobs Apply, seller card, renew, exact location after accept. */
    val launchReady: Boolean = false,
)

/** One row of the seller dashboard. */
data class MarketStat(
    val listingId: String, val title: String, val status: String, val price: Double, val featured: Boolean,
    val viewsTotal: Long, val views7d: Long, val favourites: Long, val offers: Long, val offersPending: Long,
)

data class MarketSaved(val id: String, val label: String, val cityId: String, val categoryId: String?, val query: String?, val maxPrice: Double?)

/** What the server says about the fee for one accepted offer. */
data class MarketUnlock(val required: Boolean, val amount: Double, val paid: Boolean)

class MarketPayOrder(val keyId: String, val amountPaise: Long, val currency: String, val razorpayOrderId: String)

data class MarketCategory(val id: String, val parentId: String?, val name: String, val kind: String, val minPrice: Double, val imageUrl: String? = null, val slug: String? = null)

data class MarketListing(
    val id: String,
    val title: String,
    val price: Double,
    val period: String,
    val condition: String?,
    val locality: String?,
    val categoryName: String,
    val sellerName: String?,
    val sellerVerified: Boolean,
    val distanceKm: Double?,
    val coverUrl: String?,
    val hasVideo: Boolean,
    val badges: List<String>,
    val needsConfirmation: Boolean,
    val status: String = "live",
    val lat: Double? = null,
    val lng: Double? = null,
    val featured: Boolean = false,
    val rating: Double? = null,
    val ratingCount: Int = 0,
    /** Why Sndmart hid or rejected it (only filled for the seller's own posts). */
    val reviewReason: String? = null,
    /** property / job / item (from the server, when it sends it). */
    val kind: String? = null,
    val photoCount: Int = 0,
    /** owner / broker / employer / individual */
    val sellerType: String? = null,
    val expiresAt: String? = null,
    /** The post's own (leaf) category, so Jobs can tell local work from private jobs. */
    val categoryId: String? = null,
    /** When it went live (ISO time), for "3 h ago". */
    val publishedAt: String? = null,
    /** The post's details (bhk, poster_type, year, km_driven...), when the server sends them. */
    val attrs: Map<String, String> = emptyMap(),
)

data class MarketDetail(
    val listing: MarketListing,
    val description: String?,
    val deposit: Double?,
    val sellerId: String,
    val lat: Double,
    val lng: Double,
    /** Details in the order of the category's questions. */
    val attributes: Map<String, String>,
    val photos: List<String>,
    val videoUrl: String?,
    val history: List<String>,
    val badges: List<String>,
    val lastConfirmedAt: String?,
    val sellerRating: Double? = null,
    val sellerRatingCount: Int = 0,
    /** key -> question label from the category ("km_driven" -> "KM driven"). Missing keys use attrLabel(). */
    val attrLabels: Map<String, String> = emptyMap(),
    /** property / job / item */
    val kind: String? = null,
    /** true when lat/lng are the public, rounded point (about 500 m), not the house itself. */
    val approximate: Boolean = false,
)

/** One person who applied for a job, as the employer sees them. */
data class MarketApplicant(
    val id: String, val name: String, val phone: String, val experience: String?, val note: String?,
    val status: String, val isNew: Boolean, val createdAt: String,
)

/** A job I applied for. The employer's phone shows once they shortlist or hire me. */
data class MarketApplication(
    val id: String, val listingId: String, val title: String, val employerName: String?, val salary: Double, val period: String,
    val locality: String?, val listingStatus: String, val status: String, val employerPhone: String?, val createdAt: String,
)

/** The seller card on a post: who they are and how long they have been here. */
data class MarketSellerCard(
    val name: String, val sellerType: String, val verified: Boolean, val memberSince: String?, val ratingAvg: Double?,
    val ratingCount: Int, val livePosts: Long, val soldPosts: Long, val badges: List<String>,
)

data class MarketBlocked(val id: String, val name: String)

/** A government job the Sndmart team posted. Dates are yyyy-MM-dd. */
data class GovtJob(
    val id: String, val title: String, val department: String, val scope: String, val posts: Int?, val applyFrom: String?, val lastDate: String,
    val examText: String?, val ageText: String?, val educationText: String?, val feeText: String?, val officialUrl: String, val officialHost: String,
    val checkedAt: String?,
)

data class MarketSeller(val status: String, val displayName: String, val rejectionReason: String?)

data class MarketOffer(
    val id: String,
    val listingId: String,
    val listingTitle: String,
    val amount: Double,
    val message: String?,
    val madeBy: String,
    val status: String,
    val isMine: Boolean,
    val sellerSide: Boolean,
    val createdAt: String,
)

object MarketRepository {
    private val api get() = SupabaseClient.api

    private fun readText(res: Response<okhttp3.ResponseBody>): String =
        try { (if (res.isSuccessful) res.body()?.string() else res.errorBody()?.string()).orEmpty() } catch (e: Exception) { "" }

    /** Words the server raises, turned into something a customer can understand. */
    private val ERRORS = mapOf(
        "AUTH_REQUIRED" to "Please log in first.",
        "SELLER_NOT_FOUND" to "Become a seller first.",
        "SELLER_NOT_VERIFIED" to "Your seller check is not finished yet.",
        "SELLER_BLOCKED" to "Your seller account is blocked. Contact support.",
        "MARKETPLACE_OFF" to "Marketplace is not open in your city yet.",
        "CATEGORY_OFF" to "This category is not open yet.",
        "CATEGORY_NOT_LEAF" to "Pick a more specific category.",
        "DEVICE_BLOCKED" to "This phone cannot post. Contact support.",
        "TOO_MANY_DRAFTS" to "You have too many unfinished listings. Finish or delete one.",
        "DEVICE_LOCATION_REQUIRED" to "Turn on location to post.",
        "LOCATION_TOO_FAR" to "You must be near the item to post it. Go to the item and try again.",
        "PHOTO_REQUIRED" to "Add at least one photo of the item.",
        "SELFIE_REQUIRED" to "Take a selfie with the item.",
        "LISTING_LIMIT" to "You have reached the limit of live listings.",
        "BANNED_ITEM" to "This item is not allowed on Sndmart.",
        "PRICE_TOO_LOW" to "Price is below the minimum for this category.",
        "ALREADY_PUBLISHED" to "This listing is already posted.",
        "SELFIE_VIDEO_REQUIRED" to "Record your selfie video first.",
        "BAD_AMOUNT" to "Enter a valid amount.",
        "NOT_ALLOWED" to "You are not allowed to do this.",
        "PHONE_REQUIRED" to "Enter your 10 digit phone number.",
        "OFFER_NOT_ACCEPTED" to "The offer must be accepted first.",
        "OFFER_LIMIT" to "Too many offers on this listing.",
        "PHOTOS_REQUIRED" to "Add at least 2 photos of the item (1 photo for a job).",
        "VIDEO_REQUIRED" to "Record a short video that explains the item.",
        "UNLOCK_PAYMENT_REQUIRED" to "Pay the small unlock fee to see the seller's number.",
        "UNLOCK_NOT_REQUIRED" to "No fee is needed. Open the phone number from My offers.",
        "OWN_LISTING" to "This is your own post.",
        "ALREADY_ACCEPTED" to "Your offer is already accepted. Open My offers to see the number.",
        "TOO_MANY_OFFERS" to "You already made 5 offers on this post. Wait for the seller to reply.",
        "MAX_COUNTERS" to "No more counter offers. Accept or decline this offer.",
        "OFFER_CLOSED" to "This offer is already closed.",
        "OFFER_NOT_FOUND" to "This offer is not there any more.",
        "LISTING_NOT_AVAILABLE" to "This post is not available any more.",
        "LISTING_NOT_ACTIVE" to "This post is not live, so you cannot do this now.",
        "LISTING_NOT_FOUND" to "This post is not there any more.",
        "BLOCKED" to "You cannot send an offer on this post.",
        "BOOST_NOT_AVAILABLE" to "Boost is not open in your city right now.",
        "BAD_STARS" to "Pick 1 to 5 stars.",
        "BAD_PATH" to "Upload did not finish. Please record it again.",
        "CITY_NOT_FOUND" to "Pick your city first.",
        "ORDER_MISMATCH" to "Payment did not match. If money was taken, contact Sndmart support.",
        "NOT_A_JOB" to "This post is not a job.",
        "USE_APPLY" to "This is a job. Tap Apply instead of making an offer.",
        "ALREADY_APPLIED" to "You already applied for this job.",
        "TOO_MANY_APPLICATIONS" to "You applied for many jobs today. Try again tomorrow.",
        "APPLICATION_CLOSED" to "This application is already closed.",
        "APPLICATION_NOT_FOUND" to "This application is not there any more.",
        "NAME_REQUIRED" to "Enter your name.",
        "BAD_STATUS" to "Could not change this application.",
        "NOT_YET" to "You can renew this post a few days before it ends.",
        "CONTACT_LIMIT" to "You called many posts today. Try again tomorrow.",
        "NOT_LOCAL_WORK" to "This job uses Apply. Open it and tap Apply.",
        "NOT_FOUND" to "This post is not there any more.",
    )

    private fun friendly(raw: String, fallback: String, code: Int): String {
        val msg = runCatching { JSONObject(raw).optString("message") }.getOrNull().orEmpty()
        // whole code only: BLOCKED must not catch SELLER_BLOCKED or DEVICE_BLOCKED
        ERRORS.entries.firstOrNull { Regex("""(?<![A-Z_])${it.key}(?![A-Z_])""").containsMatchIn(msg) }?.let { return it.value }
        if (msg.contains("duplicate key") || msg.contains("23505")) return "You already did this."
        return msg.takeIf { it.isNotBlank() && it.length < 140 && !msg.contains("violates") } ?: "$fallback (HTTP $code)"
    }

    private suspend fun <T> call(fallback: String, block: suspend () -> Response<okhttp3.ResponseBody>, parse: (String) -> T): Result<T> =
        try {
            val res = block()
            val raw = readText(res)
            if (res.isSuccessful) Result.success(parse(raw)) else Result.failure(Exception(friendly(raw, fallback, res.code())))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(if (e is java.io.IOException) "No internet. Try again." else e.message ?: fallback))
        }

    private suspend fun get(table: String, vararg q: Pair<String, String>) =
        call("Could not load", { api.mpGet(table, q.toMap()) }) { if (it.isBlank()) JSONArray() else JSONArray(it) }

    /** JSON with explicit nulls: the server functions need every argument present. */
    private fun toJson(v: Any?): Any = when (v) {
        null -> JSONObject.NULL
        is Map<*, *> -> JSONObject().also { j -> v.forEach { (k, x) -> j.put(k.toString(), toJson(x)) } }
        else -> v
    }

    private fun jsonBody(m: Map<String, Any?>) = (toJson(m) as JSONObject).toString().toRequestBody("application/json".toMediaTypeOrNull())

    private suspend fun rpc(fn: String, vararg a: Pair<String, Any?>) =
        call("Could not complete", { api.mpRpc(fn, jsonBody(a.toMap())) }) { it }

    private suspend fun insert(table: String, body: Map<String, Any?>) =
        call("Could not save", { api.mpInsert(table, "return=minimal", jsonBody(body)) }) { }

    private fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k).takeIf { it.isNotEmpty() }
    private fun JSONObject.dbl(k: String): Double? = if (isNull(k)) null else optDouble(k).takeIf { !it.isNaN() }

    fun publicUrl(bucket: String, path: String) = "${SupabaseConfig.BASE_URL}/storage/v1/object/public/$bucket/$path"

    // ----------------------------------------------------------------------------- settings & categories

    suspend fun settings(cityId: String): Result<MarketSettings> {
        // After the launch SQL there are more columns; then the rules for videos and selfies come from the city.
        val launch = get("mp_settings", "city_id" to "eq.$cityId", "select" to "marketplace_enabled,post_radius_km,banner_title,banner_subtitle,contact_unlock_enabled,contact_unlock_amount,boost_enabled,boost_price,boost_days,seller_review_hours,require_listing_video,require_place_selfie")
        if (launch.isSuccess) launch.getOrNull()?.optJSONObject(0)?.takeIf { it.has("seller_review_hours") }?.let { o ->
            val fee = if (o.optBoolean("contact_unlock_enabled", false)) o.optDouble("contact_unlock_amount", 0.0) else 0.0
            return Result.success(
                MarketSettings(
                    o.optBoolean("marketplace_enabled", false), o.optDouble("post_radius_km", 5.0), o.str("banner_title"), o.str("banner_subtitle"),
                    if (fee.isNaN()) 0.0 else fee, o.optBoolean("boost_enabled", false), o.optDouble("boost_price", 0.0).takeIf { !it.isNaN() } ?: 0.0, o.optInt("boost_days", 7),
                    reviewHours = o.optInt("seller_review_hours", 24), requireListingVideo = o.optBoolean("require_listing_video", false),
                    requirePlaceSelfie = o.optBoolean("require_place_selfie", false), sellerVideoRequired = false, launchReady = true,
                ),
            )
        }
        // Works even before the "home & unlock" SQL has been run (then there is no banner text and no fee).
        val full = get("mp_settings", "city_id" to "eq.$cityId", "select" to "marketplace_enabled,post_radius_km,banner_title,banner_subtitle,contact_unlock_enabled,contact_unlock_amount,boost_enabled,boost_price,boost_days")
        if (full.isSuccess) return full.map { a ->
            val o = a.optJSONObject(0)
            val fee = if (o?.optBoolean("contact_unlock_enabled", false) == true) o.optDouble("contact_unlock_amount", 0.0) else 0.0
            MarketSettings(o?.optBoolean("marketplace_enabled", false) ?: false, o?.optDouble("post_radius_km", 5.0) ?: 5.0, o?.str("banner_title"), o?.str("banner_subtitle"), if (fee.isNaN()) 0.0 else fee,
                o?.optBoolean("boost_enabled", false) ?: false, (o?.optDouble("boost_price", 0.0) ?: 0.0).takeIf { !it.isNaN() } ?: 0.0, o?.optInt("boost_days", 7) ?: 7)
        }
        // before the "growth" SQL has been run there are no boost columns
        val mid = get("mp_settings", "city_id" to "eq.$cityId", "select" to "marketplace_enabled,post_radius_km,banner_title,banner_subtitle,contact_unlock_enabled,contact_unlock_amount")
        if (mid.isSuccess) return mid.map { a ->
            val o = a.optJSONObject(0)
            val fee = if (o?.optBoolean("contact_unlock_enabled", false) == true) o.optDouble("contact_unlock_amount", 0.0) else 0.0
            MarketSettings(o?.optBoolean("marketplace_enabled", false) ?: false, o?.optDouble("post_radius_km", 5.0) ?: 5.0, o?.str("banner_title"), o?.str("banner_subtitle"), if (fee.isNaN()) 0.0 else fee)
        }
        return get("mp_settings", "city_id" to "eq.$cityId", "select" to "marketplace_enabled,post_radius_km").map { a ->
            val o = a.optJSONObject(0)
            MarketSettings(o?.optBoolean("marketplace_enabled", false) ?: false, o?.optDouble("post_radius_km", 5.0) ?: 5.0)
        }
    }

    /** category id -> number of live posts (a main category counts its sub categories). null if the server does not have it yet: then nothing is hidden. */
    suspend fun categoryCounts(cityId: String): Map<String, Long>? =
        rpc("mp_category_counts", "p_city_id" to cityId).map { raw ->
            val a = JSONArray(raw)
            (0 until a.length()).associate { i -> a.getJSONObject(i).let { it.getString("category_id") to it.optLong("n") } }
        }.getOrNull()

    suspend fun categories(): Result<List<MarketCategory>> {
        // Works even before the "category pictures" SQL has been run (then there are no pictures).
        val withImg = get("mp_categories", "select" to "id,parent_id,slug,name_en,listing_kind,min_price,sort_order,image_path", "order" to "sort_order.asc")
        val res = if (withImg.isSuccess) withImg
        else get("mp_categories", "select" to "id,parent_id,slug,name_en,listing_kind,min_price,sort_order", "order" to "sort_order.asc")
        return res.map { a ->
            (0 until a.length()).map { a.getJSONObject(it) }.map {
                MarketCategory(
                    it.getString("id"), it.str("parent_id"), it.optString("name_en"), it.optString("listing_kind"), it.optDouble("min_price", 0.0),
                    it.str("image_path")?.let { p -> SupabaseConfig.getStoragePublicUrl("mp-listing-media", p) },
                    slug = it.str("slug"),
                )
            }
        }
    }

    data class MarketField(
        val key: String, val label: String, val type: String, val options: List<String>, val required: Boolean,
        /** Example text inside the box, like "Example: Splendor Plus". */
        val placeholder: String? = null,
    )

    /** The questions of a category, in their order. Works before the "item fields" SQL has run (then there is no example text). */
    suspend fun fields(categoryId: String): Result<List<MarketField>> {
        suspend fun load(select: String) = get("mp_category_fields", "category_id" to "eq.$categoryId", "select" to select, "order" to "sort_order.asc")
        val withExample = load("key,label_en,field_type,options,is_required,placeholder_en")
        val rows = if (withExample.isSuccess) withExample else load("key,label_en,field_type,options,is_required")
        return rows.map { a ->
            (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
                MarketField(
                    o.optString("key"), o.optString("label_en"), o.optString("field_type"), parseBadges(o.optJSONArray("options")),
                    o.optBoolean("is_required"), o.str("placeholder_en"),
                )
            }
        }
    }

    // ----------------------------------------------------------------------------- browse

    private fun parseBadges(a: JSONArray?): List<String> = if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }

    suspend fun nearby(
        cityId: String, lat: Double?, lng: Double?, radiusKm: Double, categoryId: String?, query: String, sort: String, offset: Int, limit: Int = 20,
        filter: MarketFilterArgs? = null,
        /** property / item / job: only that section's posts. Older servers do not know it; then the app filters itself. */
        kind: String? = null,
    ): Result<Pair<List<MarketListing>, Long>> {
        val base = arrayOf<Pair<String, Any?>>(
            "p_city_id" to cityId, "p_lat" to lat, "p_lng" to lng, "p_radius_km" to radiusKm,
            "p_category_id" to categoryId, "p_query" to query, "p_sort" to sort, "p_limit" to limit, "p_offset" to offset,
        )
        // only send the new arguments when a filter is on: before the launch SQL the server does not know them
        val args = if (filter == null || filter.isEmpty) base else base + arrayOf<Pair<String, Any?>>(
            "p_min_price" to filter.minPrice, "p_max_price" to filter.maxPrice,
            "p_attrs" to filter.attrs.takeIf { it.isNotEmpty() }?.let { m -> JSONObject().also { j -> m.forEach { (k, v) -> j.put(k, JSONArray(v.toList())) } } },
            "p_seller_type" to filter.sellerType,
        )
        var kindOnServer = kind != null
        var res = rpc("mp_nearby_listings", *(if (kind != null) args + arrayOf<Pair<String, Any?>>("p_listing_kind" to kind) else args))
        if (res.isFailure && kind != null && res.exceptionOrNull()?.message?.contains("internet") != true) {
            kindOnServer = false
            res = rpc("mp_nearby_listings", *args)
        }
        if (res.isFailure && args.size > base.size && res.exceptionOrNull()?.message?.contains("internet") != true) return Result.failure(Exception("Filters will work after the next Sndmart update. Clear them to see all posts."))
        return res.map { raw ->
            val a = JSONArray(raw)
            var total = 0L
            val items = (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                total = o.optLong("total_count", total)
                val path = o.str("cover_path")
                MarketListing(
                    id = o.getString("id"), title = o.optString("title"), price = o.optDouble("price", 0.0),
                    period = o.optString("price_period", "once"), condition = o.str("condition"), locality = o.str("locality"),
                    categoryName = o.optString("category_name"), sellerName = o.str("seller_name"),
                    sellerVerified = o.optBoolean("seller_verified"), distanceKm = o.dbl("distance_km"),
                    coverUrl = if (path != null) publicUrl(o.optString("cover_bucket", "mp-listing-media"), path) else null,
                    hasVideo = o.optBoolean("has_video"), badges = parseBadges(o.optJSONArray("badges")),
                    needsConfirmation = o.optBoolean("needs_confirmation"),
                    lat = o.dbl("lat"), lng = o.dbl("lng"), featured = o.optBoolean("featured"),
                    rating = o.dbl("seller_rating"), ratingCount = o.optInt("seller_rating_count"),
                    kind = o.str("listing_kind"), photoCount = o.optInt("photo_count", if (path != null) 1 else 0), sellerType = o.str("seller_type"),
                    categoryId = o.str("category_id"),
                    publishedAt = o.str("published_at"),
                    attrs = o.optJSONObject("attributes")?.let { j -> j.keys().asSequence().mapNotNull { k -> j.opt(k)?.toString()?.takeIf { v -> v.isNotBlank() && v != "null" }?.let { k to it } }.toMap() } ?: emptyMap(),
                )
            }.let { all -> if (kind != null && !kindOnServer) all.filter { it.kind == null || it.kind == kind } else all }
            items to total
        }
    }

    private const val DETAIL_COLS = "id,seller_id,city_id,category_id,title,description,price,price_period,deposit,condition,locality,attributes,status,review_reason,seller_name,seller_verified,needs_confirmation,last_confirmed_at,published_at,expires_at,featured_until,seller_rating,seller_rating_count,lat_public,lng_public"
    private const val DETAIL_JOINS = "mp_categories(name_en,listing_kind),mp_listing_media(kind,storage_bucket,storage_path,sort_order),mp_listing_events(event_type,old_value,new_value,created_at)"

    suspend fun detail(listingId: String): Result<MarketDetail> {
        // After the launch SQL the exact point is hidden: ask for the public one. Before it, the old "*" works.
        val launch = get("mp_listings", "id" to "eq.$listingId", "select" to "$DETAIL_COLS,$DETAIL_JOINS")
        val rows = if (launch.isSuccess) launch else get(
            "mp_listings", "id" to "eq.$listingId",
            "select" to "*,mp_categories(name_en,listing_kind),mp_listing_media(kind,storage_bucket,storage_path,sort_order),mp_listing_events(event_type,old_value,new_value,created_at)",
        ).let { r -> if (r.isSuccess) r else get("mp_listings", "id" to "eq.$listingId", "select" to "*,mp_categories(name_en),mp_listing_media(kind,storage_bucket,storage_path,sort_order),mp_listing_events(event_type,old_value,new_value,created_at)") }
        return rows.mapCatching { a ->
            val o = a.optJSONObject(0) ?: throw Exception("This listing is not available any more.")
            val media = o.optJSONArray("mp_listing_media") ?: JSONArray()
            val mediaList = (0 until media.length()).map { media.getJSONObject(it) }
            val photos = mediaList.filter { it.optString("kind") == "photo" }.sortedBy { it.optInt("sort_order") }
                .map { publicUrl(it.optString("storage_bucket"), it.optString("storage_path")) }
            val video = mediaList.firstOrNull { it.optString("kind") == "video" }?.let { publicUrl(it.optString("storage_bucket"), it.optString("storage_path")) }
            val ev = o.optJSONArray("mp_listing_events") ?: JSONArray()
            val history = (0 until ev.length()).map { ev.getJSONObject(it) }.sortedBy { it.optString("created_at") }.mapNotNull { e ->
                val day = e.optString("created_at").take(10)
                val nv = e.optJSONObject("new_value"); val ov = e.optJSONObject("old_value")
                when (e.optString("event_type")) {
                    "posted" -> "$day: Posted at ₹${nv?.optString("price")}"
                    "price_changed" -> "$day: Price changed ₹${ov?.optString("price")} to ₹${nv?.optString("price")}"
                    "confirmed_available" -> "$day: Seller confirmed it is still available"
                    "updated" -> "$day: Seller edited the listing"
                    else -> null
                }
            }
            val raw = o.optJSONObject("attributes")?.let { j -> j.keys().asSequence().associateWith { j.optString(it) } } ?: emptyMap()
            val sellerId = o.getString("seller_id")
            // badges and the category's questions at the same time; neither may break the page
            val (badgeRows, questions) = coroutineScope {
                val b = async { get("mp_badges", "or" to "(listing_id.eq.$listingId,seller_id.eq.$sellerId)", "select" to "badge").getOrNull() }
                val q = async { o.str("category_id")?.let { fields(it).getOrNull() }.orEmpty() }
                b.await() to q.await()
            }
            val order = questions.withIndex().associate { (i, f) -> f.key to i }
            val attrs = LinkedHashMap<String, String>().apply {
                raw.entries.filter { it.value.isNotBlank() }.sortedBy { order[it.key] ?: Int.MAX_VALUE }.forEach { put(it.key, it.value) }
            }
            val attrLabels = questions.associate { it.key to it.label }.filterKeys { it in attrs }
            val badges = badgeRows?.let { r -> (0 until r.length()).map { r.getJSONObject(it).optString("badge") }.distinct() } ?: emptyList()
            val approximate = o.has("lat_public")
            val lat = if (approximate) o.dbl("lat_public") else o.dbl("lat")
            val lng = if (approximate) o.dbl("lng_public") else o.dbl("lng")
            val base = MarketListing(
                id = o.getString("id"), title = o.optString("title"), price = o.optDouble("price", 0.0),
                period = o.optString("price_period", "once"), condition = o.str("condition"), locality = o.str("locality"),
                categoryName = o.optJSONObject("mp_categories")?.optString("name_en").orEmpty(), sellerName = o.str("seller_name"),
                sellerVerified = o.optBoolean("seller_verified"), distanceKm = null, coverUrl = photos.firstOrNull(),
                hasVideo = video != null, badges = badges, needsConfirmation = o.optBoolean("needs_confirmation"),
                status = o.optString("status", "live"), lat = lat, lng = lng,
                featured = (o.str("featured_until") ?: "") > java.time.Instant.now().toString(),
                rating = o.dbl("seller_rating"), ratingCount = o.optInt("seller_rating_count"),
                kind = o.optJSONObject("mp_categories")?.str("listing_kind"), photoCount = photos.size, expiresAt = o.str("expires_at"),
            )
            MarketDetail(
                listing = base, description = o.str("description"), deposit = o.dbl("deposit"), sellerId = sellerId,
                lat = lat ?: Double.NaN, lng = lng ?: Double.NaN, attributes = attrs, photos = photos, videoUrl = video,
                history = history, badges = badges, lastConfirmedAt = o.str("last_confirmed_at"),
                sellerRating = o.dbl("seller_rating"), sellerRatingCount = o.optInt("seller_rating_count"), attrLabels = attrLabels,
                kind = base.kind, approximate = approximate,
            )
        }
    }

    // ----------------------------------------------------------------------------- offers & reports

    suspend fun makeOffer(listingId: String, amount: Double, message: String?): Result<Unit> =
        rpc("mp_make_offer", "p_listing_id" to listingId, "p_amount" to amount, "p_message" to message?.takeIf { it.isNotBlank() }).map { }

    suspend fun respondOffer(offerId: String, action: String, counter: Double? = null): Result<Unit> =
        rpc("mp_respond_offer", "p_offer_id" to offerId, "p_action" to action, "p_counter_amount" to counter).map { }

    suspend fun withdrawOffer(offerId: String): Result<Unit> = rpc("mp_withdraw_offer", "p_offer_id" to offerId).map { }

    suspend fun report(listingId: String, reason: String, note: String?): Result<Unit> =
        insert("mp_reports", mapOf("listing_id" to listingId, "reason" to reason, "note" to note?.takeIf { it.isNotBlank() }))

    /** Phone / WhatsApp of the other side, only after an offer was accepted. */
    suspend fun contact(offerId: String): Result<Pair<String?, String?>> =
        rpc("mp_get_contact", "p_offer_id" to offerId).map { raw ->
            val a = JSONArray(raw)
            val other = (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.optString("party") != "me" } ?: a.optJSONObject(0)
            other?.str("phone") to other?.str("whatsapp")
        }

    /** Does this buyer have to pay to see the number, and did they already? */
    suspend fun unlockInfo(offerId: String): Result<MarketUnlock> =
        rpc("mp_unlock_info", "p_offer_id" to offerId).map { raw ->
            val a = JSONArray(raw)
            val o = a.optJSONObject(0)
            MarketUnlock(o?.optBoolean("required") ?: false, o?.optDouble("amount", 0.0) ?: 0.0, o?.optBoolean("paid") ?: false)
        }

    private suspend fun pay(body: Map<String, Any?>, fallback: String) =
        call(fallback, { api.marketPayment(body) }) { it }

    suspend fun createBoostOrder(listingId: String): Result<MarketPayOrder> =
        pay(mapOf("action" to "create", "kind" to "boost", "listing_id" to listingId), "Could not start payment").map {
            val o = JSONObject(it)
            MarketPayOrder(o.getString("key_id"), o.getLong("amount"), o.optString("currency", "INR"), o.getString("razorpay_order_id"))
        }

    suspend fun verifyBoost(listingId: String, orderId: String, paymentId: String, signature: String): Result<Unit> =
        pay(
            mapOf("action" to "verify", "kind" to "boost", "listing_id" to listingId, "razorpay_order_id" to orderId, "razorpay_payment_id" to paymentId, "razorpay_signature" to signature),
            "Could not confirm the payment",
        ).map { }

    suspend fun syncBoost(listingId: String) { pay(mapOf("action" to "sync", "kind" to "boost", "listing_id" to listingId), "sync") }

    suspend fun createUnlockOrder(offerId: String): Result<MarketPayOrder> =
        pay(mapOf("action" to "create", "offer_id" to offerId), "Could not start payment").map {
            val o = JSONObject(it)
            MarketPayOrder(o.getString("key_id"), o.getLong("amount"), o.optString("currency", "INR"), o.getString("razorpay_order_id"))
        }

    suspend fun verifyUnlock(offerId: String, orderId: String, paymentId: String, signature: String): Result<Unit> =
        pay(
            mapOf("action" to "verify", "offer_id" to offerId, "razorpay_order_id" to orderId, "razorpay_payment_id" to paymentId, "razorpay_signature" to signature),
            "Could not confirm the payment",
        ).map { }

    /** Asks the server to check Razorpay for a payment the app never heard about. Never fails. */
    suspend fun syncUnlock(offerId: String) { pay(mapOf("action" to "sync", "offer_id" to offerId), "sync") }

    suspend fun myOffers(userId: String): Result<List<MarketOffer>> =
        get(
            "mp_offers", "select" to "id,listing_id,amount,message,made_by,status,buyer_id,created_at,mp_listings(title,seller_id)",
            "order" to "created_at.desc", "limit" to "60",
        ).map { a ->
            (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
                val l = o.optJSONObject("mp_listings")
                val sellerSide = l?.optString("seller_id") == userId
                MarketOffer(
                    id = o.getString("id"), listingId = o.getString("listing_id"), listingTitle = l?.optString("title").orEmpty(),
                    amount = o.optDouble("amount"), message = o.str("message"), madeBy = o.optString("made_by"), status = o.optString("status"),
                    isMine = (if (sellerSide) "seller" else "buyer") == o.optString("made_by"), sellerSide = sellerSide, createdAt = o.optString("created_at"),
                )
            }
        }

    // ----------------------------------------------------------------------------- seller

    suspend fun mySeller(userId: String): Result<MarketSeller?> =
        get("mp_seller_profiles", "user_id" to "eq.$userId", "select" to "status,display_name,rejection_reason").map { a ->
            a.optJSONObject(0)?.let { MarketSeller(it.optString("status"), it.optString("display_name"), it.str("rejection_reason")) }
        }

    suspend fun submitSeller(cityId: String, name: String, type: String, videoPath: String?, idPath: String?, phone: String?): Result<Unit> =
        rpc(
            "mp_submit_seller", "p_city_id" to cityId, "p_display_name" to name, "p_seller_type" to type,
            "p_selfie_video_path" to videoPath, "p_id_proof_path" to idPath, "p_phone" to phone,
        ).map { }

    suspend fun myListings(userId: String): Result<List<MarketListing>> {
        val cols = "id,title,price,price_period,locality,status,review_reason,seller_name,seller_verified,needs_confirmation"
        val media = "mp_listing_media(kind,storage_bucket,storage_path,sort_order)"
        val withEnd = get("mp_listings", "seller_id" to "eq.$userId", "select" to "$cols,expires_at,mp_categories(name_en,listing_kind),$media", "order" to "created_at.desc", "limit" to "60")
        val rows = if (withEnd.isSuccess) withEnd else get("mp_listings", "seller_id" to "eq.$userId", "select" to "$cols,mp_categories(name_en),$media", "order" to "created_at.desc", "limit" to "60")
        return rows.map { a ->
            (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
                val m = o.optJSONArray("mp_listing_media") ?: JSONArray()
                val cover = (0 until m.length()).map { m.getJSONObject(it) }.filter { it.optString("kind") == "photo" }.minByOrNull { it.optInt("sort_order") }
                MarketListing(
                    id = o.getString("id"), title = o.optString("title"), price = o.optDouble("price"), period = o.optString("price_period", "once"),
                    condition = null, locality = o.str("locality"), categoryName = o.optJSONObject("mp_categories")?.optString("name_en").orEmpty(),
                    sellerName = o.str("seller_name"), sellerVerified = o.optBoolean("seller_verified"), distanceKm = null,
                    coverUrl = cover?.let { publicUrl(it.optString("storage_bucket"), it.optString("storage_path")) }, hasVideo = false,
                    badges = emptyList(), needsConfirmation = o.optBoolean("needs_confirmation"), status = o.optString("status"),
                    reviewReason = o.str("review_reason"), kind = o.optJSONObject("mp_categories")?.str("listing_kind"), expiresAt = o.str("expires_at"),
                )
            }
        }
    }

    // ----------------------------------------------------------------------------- growth: favourites, saved searches, blocks, rating, stats, AI

    suspend fun favoriteIds(): Set<String> =
        get("mp_favorites", "select" to "listing_id", "limit" to "500").map { a -> (0 until a.length()).map { a.getJSONObject(it).optString("listing_id") }.toSet() }.getOrDefault(emptySet())

    suspend fun addFavorite(listingId: String) = insert("mp_favorites", mapOf("listing_id" to listingId))

    suspend fun removeFavorite(listingId: String) =
        call("Could not save", { api.mpDelete("mp_favorites", mapOf("listing_id" to "eq.$listingId")) }) { }

    /** My saved posts, newest saved first. Sold or hidden posts stay in the list so the person sees why they are gone. */
    suspend fun favorites(): Result<List<MarketListing>> =
        get(
            "mp_favorites",
            "select" to "created_at,mp_listings(id,title,price,price_period,locality,status,seller_name,seller_verified,needs_confirmation,featured_until,seller_rating,seller_rating_count,lat_public,lng_public,mp_categories(name_en),mp_listing_media(kind,storage_bucket,storage_path,sort_order))",
            "order" to "created_at.desc", "limit" to "100",
        ).let { r ->
            if (r.isSuccess) r else get(
                "mp_favorites",
                "select" to "created_at,mp_listings(id,title,price,price_period,locality,status,seller_name,seller_verified,needs_confirmation,featured_until,seller_rating,seller_rating_count,lat,lng,mp_categories(name_en),mp_listing_media(kind,storage_bucket,storage_path,sort_order))",
                "order" to "created_at.desc", "limit" to "100",
            )
        }.map { a ->
            (0 until a.length()).mapNotNull { a.getJSONObject(it).optJSONObject("mp_listings") }.map { parseOwnRow(it) }
        }

    suspend fun savedSearches(): Result<List<MarketSaved>> =
        get("mp_saved_searches", "select" to "id,label,city_id,category_id,query,max_price", "order" to "created_at.desc", "limit" to "20").map { a ->
            (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
                MarketSaved(o.getString("id"), o.str("label") ?: o.str("query") ?: "Saved search", o.getString("city_id"), o.str("category_id"), o.str("query"), o.dbl("max_price"))
            }
        }

    suspend fun saveSearch(cityId: String, categoryId: String?, query: String?, maxPrice: Double?, label: String?) =
        insert("mp_saved_searches", mapOf("city_id" to cityId, "category_id" to categoryId, "query" to query?.takeIf { it.isNotBlank() }, "max_price" to maxPrice, "label" to label?.takeIf { it.isNotBlank() }))

    suspend fun deleteSavedSearch(id: String) = call("Could not save", { api.mpDelete("mp_saved_searches", mapOf("id" to "eq.$id")) }) { }

    suspend fun blockSeller(sellerId: String) = insert("mp_user_blocks", mapOf("blocked_id" to sellerId))
    suspend fun unblockSeller(sellerId: String) = call("Could not save", { api.mpDelete("mp_user_blocks", mapOf("blocked_id" to "eq.$sellerId")) }) { }

    suspend fun reportSeller(sellerId: String, reason: String, note: String?) =
        insert("mp_seller_reports", mapOf("seller_id" to sellerId, "reason" to reason, "note" to note?.takeIf { it.isNotBlank() }))

    suspend fun rateSeller(offerId: String, stars: Int, comment: String?) =
        rpc("mp_rate_seller", "p_offer_id" to offerId, "p_stars" to stars, "p_comment" to comment?.takeIf { it.isNotBlank() }).map { }

    /** Counted once per person (or phone) per day by the server. Never fails the screen. */
    suspend fun trackView(listingId: String, deviceHash: String?) { rpc("mp_track_view", "p_listing_id" to listingId, "p_device" to deviceHash) }

    suspend fun sellerStats(): Result<List<MarketStat>> =
        rpc("mp_seller_stats").map { raw ->
            val a = JSONArray(raw)
            (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
                MarketStat(
                    o.getString("listing_id"), o.optString("title"), o.optString("status"), o.optDouble("price"),
                    (o.str("featured_until") ?: "") > java.time.Instant.now().toString(),
                    o.optLong("views_total"), o.optLong("views_7d"), o.optLong("favourites"), o.optLong("offers_total"), o.optLong("offers_pending"),
                )
            }
        }

    /** Kannada <-> English for a post. Returns the translated title and description. */
    suspend fun translate(title: String, description: String?, target: String): Result<Pair<String, String?>> =
        call("Could not translate", { api.marketAi(mapOf("action" to "translate", "title" to title, "description" to description, "target" to target)) }) {
            val o = JSONObject(it)
            o.optString("title", title) to o.str("description")
        }

    /** The server asks AI about a freshly posted listing; a risky one moves to the City Admin's review. Never fails the post. */
    suspend fun scamCheck(listingId: String) { call("check", { api.marketAi(mapOf("action" to "scam_check", "listing_id" to listingId)) }) { } }

    private fun parseOwnRow(o: JSONObject): MarketListing {
        val m = o.optJSONArray("mp_listing_media") ?: JSONArray()
        val cover = (0 until m.length()).map { m.getJSONObject(it) }.filter { it.optString("kind") == "photo" }.minByOrNull { it.optInt("sort_order") }
        return MarketListing(
            id = o.getString("id"), title = o.optString("title"), price = o.optDouble("price"), period = o.optString("price_period", "once"),
            condition = null, locality = o.str("locality"), categoryName = o.optJSONObject("mp_categories")?.optString("name_en").orEmpty(),
            sellerName = o.str("seller_name"), sellerVerified = o.optBoolean("seller_verified"), distanceKm = null,
            coverUrl = cover?.let { publicUrl(it.optString("storage_bucket"), it.optString("storage_path")) }, hasVideo = false,
            badges = emptyList(), needsConfirmation = o.optBoolean("needs_confirmation"), status = o.optString("status"),
            lat = o.dbl("lat_public") ?: o.dbl("lat"), lng = o.dbl("lng_public") ?: o.dbl("lng"), featured = (o.str("featured_until") ?: "") > java.time.Instant.now().toString(),
            rating = o.dbl("seller_rating"), ratingCount = o.optInt("seller_rating_count"),
        )
    }

    suspend fun markSold(id: String) = rpc("mp_mark_sold", "p_listing_id" to id).map { }
    suspend fun confirmAvailable(id: String) = rpc("mp_confirm_available", "p_listing_id" to id).map { }

    suspend fun createDraft(
        categoryId: String, title: String, description: String, price: Double, period: String, deposit: Double?, condition: String?,
        lat: Double, lng: Double, locality: String?, attributes: Map<String, String>, deviceLat: Double, deviceLng: Double,
        deviceHash: String, mockLocation: Boolean,
    ): Result<String> =
        rpc(
            "mp_create_listing_draft",
            "p_category_id" to categoryId, "p_title" to title, "p_description" to description.ifBlank { null }, "p_price" to price,
            "p_price_period" to period, "p_deposit" to deposit, "p_condition" to condition, "p_lat" to lat, "p_lng" to lng,
            "p_locality" to locality, "p_attributes" to attributes, "p_device_lat" to deviceLat, "p_device_lng" to deviceLng,
            "p_device_hash" to deviceHash, "p_mock_location" to mockLocation,
        ).map { it.trim().trim('"') }

    suspend fun addMedia(listingId: String, kind: String, bucket: String, path: String, order: Int, sha: String?, size: Long, phash: Long? = null): Result<Unit> =
        insert(
            "mp_listing_media",
            mapOf("listing_id" to listingId, "kind" to kind, "storage_bucket" to bucket, "storage_path" to path, "sort_order" to order, "sha256" to sha, "size_bytes" to size)
                .let { if (phash != null) it + ("phash" to phash) else it },
        )

    /** Returns the final status the server chose: live (checked automatically) or pending_review (the City Admin checks first). */
    suspend fun publish(listingId: String): Result<String> = rpc("mp_publish_listing", "p_listing_id" to listingId).map { it.trim().trim('"') }

    // ----------------------------------------------------------------------------- jobs, seller card, renew, location (launch SQL)

    suspend fun applyJob(listingId: String, name: String, phone: String?, experience: String?, note: String?): Result<Unit> =
        rpc(
            "mp_apply_job", "p_listing_id" to listingId, "p_name" to name.trim(), "p_phone" to phone?.takeIf { it.isNotBlank() },
            "p_experience" to experience?.takeIf { it.isNotBlank() }, "p_note" to note?.takeIf { it.isNotBlank() },
        ).map { }

    suspend fun withdrawApplication(id: String): Result<Unit> = rpc("mp_withdraw_application", "p_id" to id).map { }

    suspend fun setApplicationStatus(id: String, status: String): Result<Unit> =
        rpc("mp_set_application_status", "p_id" to id, "p_status" to status).map { }

    /** My application for one job, if I applied (its status). null when I did not, or the server is older. */
    suspend fun myApplicationStatus(listingId: String, userId: String): String? =
        get("mp_applications", "listing_id" to "eq.$listingId", "applicant_id" to "eq.$userId", "select" to "status").getOrNull()
            ?.optJSONObject(0)?.str("status")

    suspend fun jobApplicants(listingId: String): Result<List<MarketApplicant>> =
        rpc("mp_job_applicants", "p_listing_id" to listingId).map { raw ->
            val a = JSONArray(raw)
            (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
                MarketApplicant(
                    o.getString("id"), o.optString("name"), o.optString("phone"), o.str("experience"), o.str("note"),
                    o.optString("status"), o.optBoolean("is_new"), o.optString("created_at"),
                )
            }
        }

    /** listing id -> (applied, new) for my own jobs. Empty before the launch SQL. */
    suspend fun applicantCounts(): Map<String, Pair<Long, Long>> =
        rpc("mp_job_applicant_counts").map { raw ->
            val a = JSONArray(raw)
            (0 until a.length()).map { a.getJSONObject(it) }.associate { it.getString("listing_id") to (it.optLong("total") to it.optLong("new_count")) }
        }.getOrDefault(emptyMap())

    suspend fun myApplications(): Result<List<MarketApplication>> =
        rpc("mp_my_applications").map { raw ->
            val a = JSONArray(raw)
            (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
                MarketApplication(
                    o.getString("id"), o.getString("listing_id"), o.optString("title"), o.str("employer_name"), o.optDouble("salary", 0.0),
                    o.optString("price_period", "month"), o.str("locality"), o.optString("listing_status"), o.optString("status"),
                    o.str("employer_phone"), o.optString("created_at"),
                )
            }
        }

    suspend fun sellerCard(sellerId: String): MarketSellerCard? =
        rpc("mp_seller_card", "p_seller_id" to sellerId).map { raw ->
            JSONArray(raw).optJSONObject(0)?.let { o ->
                MarketSellerCard(
                    o.optString("display_name"), o.optString("seller_type", "individual"), o.optBoolean("verified"), o.str("member_since"),
                    o.dbl("rating_avg"), o.optInt("rating_count"), o.optLong("live_posts"), o.optLong("sold_posts"), parseBadges(o.optJSONArray("badges")),
                )
            }
        }.getOrNull()

    suspend fun myBlocks(): Result<List<MarketBlocked>> =
        rpc("mp_my_blocks").map { raw ->
            val a = JSONArray(raw)
            (0 until a.length()).map { a.getJSONObject(it) }.map { MarketBlocked(it.getString("blocked_id"), it.optString("display_name", "Seller")) }
        }

    /** The exact place of a post, for the two sides of an accepted offer. */
    suspend fun offerLocation(offerId: String): Result<Pair<Double, Double>> =
        rpc("mp_offer_location", "p_offer_id" to offerId).mapCatching { raw ->
            val o = JSONArray(raw).optJSONObject(0) ?: throw Exception("Location is not available.")
            o.getDouble("lat") to o.getDouble("lng")
        }

    // ----------------------------------------------------------------------------- Jobs: local work and government jobs

    /** job category id -> "local" or "private". Empty before the market sections SQL has run (then every job is private). */
    suspend fun jobTypes(): Map<String, String> =
        get("mp_categories", "select" to "id,job_type", "listing_kind" to "eq.job").map { a ->
            (0 until a.length()).map { a.getJSONObject(it) }.mapNotNull { o -> o.str("job_type")?.let { o.getString("id") to it } }.toMap()
        }.getOrNull().orEmpty()

    /** The poster's name, phone and WhatsApp for a live local-work post (the server logs it, 40 a day). */
    suspend fun localJobContact(listingId: String): Result<Triple<String?, String, String>> =
        rpc("mp_local_job_contact", "p_listing_id" to listingId).mapCatching { raw ->
            val o = JSONArray(raw).optJSONObject(0) ?: throw Exception("This post is not there any more.")
            val phone = o.str("phone") ?: throw Exception("The number is not available.")
            Triple(o.str("name"), phone, o.str("whatsapp") ?: phone)
        }.recoverCatching { e ->
            if (e.message?.let { m -> m.contains("HTTP 404") || m.contains("find the function") || m.contains("PGRST202") } == true) throw Exception("Calling from here comes with the next Sndmart update.") else throw e
        }

    /** Live government jobs for the city (the Sndmart team posts them, each with its official link). */
    suspend fun govtJobs(cityId: String, scope: String? = null): Result<List<GovtJob>> =
        rpc("mp_govt_jobs_feed", "p_city_id" to cityId, "p_scope" to scope, "p_limit" to 60).map { raw ->
            val a = JSONArray(raw)
            (0 until a.length()).map { a.getJSONObject(it) }.mapNotNull { o ->
                val url = o.str("official_url") ?: return@mapNotNull null
                GovtJob(
                    id = o.getString("id"), title = o.optString("title"), department = o.optString("department"), scope = o.optString("scope"),
                    posts = if (o.isNull("posts")) null else o.optInt("posts"), applyFrom = o.str("apply_from"), lastDate = o.optString("last_date"),
                    examText = o.str("exam_text"), ageText = o.str("age_text"), educationText = o.str("education_text"), feeText = o.str("fee_text"),
                    officialUrl = url, officialHost = o.optString("official_host"), checkedAt = o.str("checked_at"),
                )
            }
        }

    /**
     * Photos for the home section tiles, by section key (food, stores, deals, jobs, property, second_hand, helper).
     * A photo set for this city wins over the every-city one. Empty when none is set or the server does not have them yet.
     */
    suspend fun hubTileImages(cityId: String?): Map<String, String> {
        val q = if (cityId != null) arrayOf("select" to "section,image_url,city_id", "or" to "(city_id.is.null,city_id.eq.$cityId)")
        else arrayOf("select" to "section,image_url,city_id", "city_id" to "is.null")
        val rows = get("hub_tile_images", *q).getOrNull() ?: return emptyMap()
        val all = mutableMapOf<String, String>()
        val own = mutableMapOf<String, String>()
        for (i in 0 until rows.length()) {
            val o = rows.getJSONObject(i)
            val url = o.str("image_url")?.takeIf { it.startsWith("https://") } ?: continue
            if (o.isNull("city_id")) all[o.optString("section")] = url else own[o.optString("section")] = url
        }
        return all + own
    }

    suspend fun renew(listingId: String): Result<Unit> = rpc("mp_renew_listing", "p_listing_id" to listingId).map { }

    // ----------------------------------------------------------------------------- uploads

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** Uploads a file to the user's own folder in a marketplace bucket. Returns the path. */
    suspend fun upload(userId: String, bucket: String, bytes: ByteArray, mime: String, ext: String): Result<String> = withContext(Dispatchers.IO) {
        val path = "$userId/${UUID.randomUUID()}.$ext"
        try {
            // the shared client adds a JSON content-type to everything; uploads need their own, so its interceptors are left out
            val client = SupabaseClient.okHttpClient.newBuilder().apply { interceptors().clear() }
                .writeTimeout(120, TimeUnit.SECONDS).readTimeout(120, TimeUnit.SECONDS).build()
            val req = Request.Builder()
                .url("${SupabaseConfig.BASE_URL}/storage/v1/object/$bucket/$path")
                .header("apikey", SupabaseClient.getEffectiveAnonKey())
                .header("Authorization", "Bearer ${SupabaseClient.userAccessToken.orEmpty()}")
                .post(bytes.toRequestBody(mime.toMediaTypeOrNull()))
                .build()
            client.newCall(req).execute().use { r ->
                if (r.isSuccessful) Result.success(path)
                else Result.failure(Exception(if (r.code == 413) "File is too big. Record a shorter video." else "Upload failed (HTTP ${r.code})"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(if (e is java.io.IOException) "No internet. Try again." else e.message ?: "Upload failed"))
        }
    }

    suspend fun uploadFile(userId: String, bucket: String, file: File, mime: String, ext: String) =
        withContext(Dispatchers.IO) { upload(userId, bucket, file.readBytes(), mime, ext) }
}

/** What the filter sheet sends to the server. Empty = the old call (works before the launch SQL). */
data class MarketFilterArgs(
    val minPrice: Double? = null,
    val maxPrice: Double? = null,
    /** detail key -> any of these values ("bhk" -> ["1 BHK", "2 BHK"]) */
    val attrs: Map<String, Set<String>> = emptyMap(),
    /** owner / broker / employer / individual */
    val sellerType: String? = null,
) {
    val isEmpty get() = minPrice == null && maxPrice == null && attrs.values.all { it.isEmpty() } && sellerType == null
}

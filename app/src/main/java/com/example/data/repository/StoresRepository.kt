package com.example.data.repository

import com.example.data.model.*
import com.example.data.remote.SupabaseClient
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.launch
import retrofit2.Response

/** Stores calls. The server decides everything (what is on, who is in range, the order, cheapest first); this only asks. */
object StoresRepository {
    private val api get() = SupabaseClient.api
    private var cached: Triple<String, Long, StoresConfig>? = null

    private fun readText(res: Response<okhttp3.ResponseBody>): String =
        try { (if (res.isSuccessful) res.body()?.string() else res.errorBody()?.string()).orEmpty() } catch (e: Exception) { "" }

    private suspend fun <T> call(fallback: String, block: suspend () -> Response<okhttp3.ResponseBody>, parse: (String) -> T): Result<T> =
        try {
            val res = block()
            val raw = readText(res)
            if (res.isSuccessful) Result.success(parse(raw))
            else Result.failure(Exception(runCatching { JSONObject(raw).optString("message") }.getOrNull()?.takeIf { it.isNotBlank() } ?: "$fallback (HTTP ${res.code()})"))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    // ---------- Smart loading: the last shop list and shop menus seen show at once; fresh data replaces them a moment later ----------
    // (stale-while-revalidate). Kept in memory and on the phone (cache folder) for 12 hours. Prices and stock are always
    // checked again in the cart and at checkout.
    private const val SWR_FRESH_MS = 60_000L
    private const val SWR_KEEP_MS = 12 * 3_600_000L
    private val swr = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, String>>()
    @Volatile private var swrDir: java.io.File? = null
    private val bg = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    /** Called once from the Application: where the last lists are kept on the phone. */
    fun initDiskCache(context: android.content.Context) {
        swrDir = runCatching { context.cacheDir.resolve("stores_swr").apply { mkdirs() } }.getOrNull()
    }

    private fun swrFile(key: String) = swrDir?.resolve("${key.hashCode().toUInt().toString(16)}_${key.length}.json")

    private fun swrSeen(key: String): String? {
        swr[key]?.let { return it.second }
        val f = swrFile(key) ?: return null
        if (!f.exists() || System.currentTimeMillis() - f.lastModified() > SWR_KEEP_MS) return null
        val text = runCatching { f.readText() }.getOrNull() ?: return null
        swr[key] = 0L to text // known but not fresh: the next load still asks the server
        return text
    }

    private suspend fun <T> swrCall(key: String, fallback: String, force: Boolean, block: suspend () -> Response<okhttp3.ResponseBody>, parse: (String) -> T): Result<T> {
        if (!force) swr[key]?.let { (at, text) -> if (System.currentTimeMillis() - at < SWR_FRESH_MS) runCatching { parse(text) }.onSuccess { return Result.success(it) } }
        var rawText: String? = null
        val res = call(fallback, block) { text -> parse(text).also { rawText = text } }
        rawText?.let { text ->
            swr[key] = System.currentTimeMillis() to text
            swrFile(key)?.let { f -> bg.launch { runCatching { f.writeText(text) } } }
        }
        return res
    }

    private fun listKey(cityId: String, loc: StoreLoc?, categoryId: String?) =
        "list:$cityId:${categoryId.orEmpty()}:${loc?.let { "%.3f,%.3f".format(java.util.Locale.US, it.lat, it.lng) } ?: "-"}"

    /** The last shop list seen for these filters (instant first paint), or null. */
    fun peekStores(cityId: String, loc: StoreLoc?, categoryId: String?): List<StoreListItem>? =
        swrSeen(listKey(cityId, loc, categoryId))?.let { runCatching { StoreListItem.listFrom(JSONArray(it)) }.getOrNull() }

    /** The last menu seen for this shop (instant first paint), or null. */
    fun peekMenu(storeId: String): StoreMenu? =
        swrSeen("menu:$storeId")?.let { text -> runCatching { StoreMenu.from(JSONObject(text)) }.getOrNull() }

    /** Loads the menus of the first few shops in the background, so opening a shop is instant. */
    fun prefetchMenus(storeIds: List<String>) {
        storeIds.take(4).forEach { id -> bg.launch { runCatching { getMenu(id) } } }
    }

    /** OFF on any problem, so a hiccup can never show a half-working Stores. */
    suspend fun getConfig(cityId: String?, force: Boolean = false): StoresConfig {
        if (cityId.isNullOrBlank()) return StoresConfig.OFF
        cached?.let { (id, at, v) -> if (!force && id == cityId && System.currentTimeMillis() - at < 60_000) return v }
        val v = call("Stores", { api.storesGetConfig(mapOf("p_city_id" to cityId)) }) { StoresConfig.from(JSONObject(it)) }.getOrNull() ?: return StoresConfig.OFF
        cached = Triple(cityId, System.currentTimeMillis(), v)
        return v
    }

    private fun locArgs(loc: StoreLoc?): Map<String, Any> = if (loc == null) emptyMap() else mapOf("p_lat" to loc.lat, "p_lng" to loc.lng)

    suspend fun listStores(cityId: String, loc: StoreLoc?, categoryId: String?, force: Boolean = false): Result<List<StoreListItem>> =
        swrCall(listKey(cityId, loc, categoryId), "Could not load the shops", force, {
            api.storesList(buildMap { put("p_city_id", cityId); putAll(locArgs(loc)); if (categoryId != null) put("p_category_id", categoryId) })
        }) { StoreListItem.listFrom(JSONArray(it)) }

    /** Rating and free-delivery note for the shops on the screen; empty on any problem (the card then shows less, never wrong). */
    suspend fun cardInfo(cityId: String, stores: List<StoreListItem>): Map<String, StoreCardInfo> {
        if (stores.isEmpty()) return emptyMap()
        val body = mapOf<String, Any?>(
            "p_city_id" to cityId,
            "p_stores" to stores.map { mapOf("id" to it.storeId, "distance_km" to it.distanceKm) }
        )
        return call("Could not load shop details", { api.storesCardInfo(body) }) { StoreCardInfo.mapFrom(JSONArray(it)) }.getOrDefault(emptyMap())
    }

    suspend fun ratingSummary(storeId: String): StoreRatingSummary? =
        call("Could not load ratings", { api.storeRatingSummary(mapOf("p_vendor_id" to storeId)) }) { StoreRatingSummary.from(JSONObject(it)) }.getOrNull()

    /** The latest delivered order the customer has not rated yet (3 days, after a 20 minute wait); null when none. */
    suspend fun pendingReview(): PendingReview? =
        call("Could not check reviews", { api.myPendingReview() }) { raw -> raw.trim().takeIf { it.startsWith("{") }?.let { PendingReview.from(JSONObject(it)) } }.getOrNull()

    private val aiTried = mutableSetOf<String>()

    /** Asks the AI about a word the dictionary does not know; true when it was newly learned (then search again). One try per word. */
    suspend fun learnSearchWord(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.length < 3 || q.length > 40 || !aiTried.add(q)) return false
        return try {
            val res = api.smartSearchAi(mapOf("q" to q))
            res.isSuccessful && runCatching { JSONObject(res.body()?.string().orEmpty()).optBoolean("learned", false) }.getOrDefault(false)
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { false }
    }

    suspend fun search(cityId: String, loc: StoreLoc?, query: String, sort: String, categoryId: String? = null): Result<List<StoreProductHit>> {
        val first = searchOnce(cityId, loc, query, sort, categoryId)
        val list = first.getOrNull() ?: return first
        // nothing understood (empty, or only look-alike items with no translation): let the AI learn the word, then search again once
        if (query.trim().length >= 3 && (list.isEmpty() || (list.first().isAlternative && list.first().hint == null)) && learnSearchWord(query)) {
            val again = searchOnce(cityId, loc, query, sort, categoryId)
            if (again.isSuccess) return again
        }
        return first
    }

    private suspend fun searchOnce(cityId: String, loc: StoreLoc?, query: String, sort: String, categoryId: String? = null): Result<List<StoreProductHit>> =
        call("Search failed", {
            val body = buildMap<String, Any?> {
                put("p_city_id", cityId); putAll(locArgs(loc)); put("p_query", query); put("p_sort", sort); put("p_limit", 40); put("p_offset", 0)
                if (categoryId != null) put("p_category_id", categoryId)
            }
            // smart search first; the old search stays as the fallback
            val smart = try { api.storesSearchV2(body) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { null }
            if (smart != null && smart.isSuccessful) smart else api.storesSearch(body)
        }) { StoreProductHit.listFrom(JSONArray(it)) }

    suspend fun getMenu(storeId: String, force: Boolean = false): Result<StoreMenu> =
        swrCall("menu:$storeId", "Could not load this shop", force, { api.storeGetMenu(mapOf("p_store_id" to storeId)) }) {
            if (it.isBlank() || it.trim() == "null") throw Exception("This shop is not available")
            StoreMenu.from(JSONObject(it))
        }

    /** Raw JSON of the remote control data (banners, flags) for the customer app in this city; null on any problem. */
    suspend fun getRemoteConfigRaw(cityId: String?, versionCode: Int): String? = try {
        val res = api.getRemoteConfig(mapOf("p_app" to "customer", "p_city_id" to cityId, "p_version_code" to versionCode))
        if (res.isSuccessful) res.body()?.string() else null
    } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { null }

    /** The fees of a cart (City Admin fee rules) and the "add Rs X more" nudges. null on any problem: the old flat fees then apply. */
    suspend fun getCheckoutFees(cityId: String, distanceKm: Double?, amount: Double, kind: String = "store", shops: Int = 1, hasFood: Boolean = false): CheckoutFees? =
        call("Fees", { api.getCheckoutFeesV2(mapOf("p_city_id" to cityId, "p_distance_km" to (distanceKm ?: 0.0), "p_amount" to amount.coerceAtLeast(0.0), "p_kind" to kind, "p_shops" to shops, "p_has_food" to hasFood)) }) { CheckoutFees.from(JSONObject(it)) }.getOrNull()

    suspend fun requestQuote(vendorId: String, productId: String, variantId: String?, quantity: Int, note: String?, photoPath: String?): Result<Unit> =
        call("Could not send the request", { api.storeQuoteRequest(mapOf("p_vendor_id" to vendorId, "p_product_id" to productId, "p_variant_id" to variantId, "p_quantity" to quantity, "p_note" to note, "p_photo_path" to photoPath)) }) { }

    suspend fun myQuotes(): Result<List<StoreQuote>> =
        call("Could not load your quotes", { api.storeQuotesMine(emptyMap()) }) { StoreQuote.listFrom(JSONArray(it)) }

    suspend fun answerQuote(id: String, accept: Boolean): Result<Unit> =
        call("Could not answer", { api.storeQuoteRespond(mapOf("p_quote_id" to id, "p_accept" to accept)) }) { }

    suspend fun cancelQuote(id: String): Result<Unit> =
        call("Could not cancel", { api.storeQuoteCancel(mapOf("p_quote_id" to id)) }) { }

    /** Longest notice (hours) that a made-to-order product in this cart needs. 0 on any problem or when none. */
    suspend fun cartLeadHours(productIds: List<String>): Int {
        if (productIds.isEmpty()) return 0
        return call("Notice hours", { api.getProductCustomLead("in.(${productIds.joinToString(",")})") }) { raw ->
            val a = JSONArray(raw)
            (0 until a.length()).map { a.getJSONObject(it) }.filter { it.optBoolean("is_customizable", false) }.maxOfOrNull { it.optInt("custom_lead_hours", 0) } ?: 0
        }.getOrNull() ?: 0
    }

    private val storeVendors = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    /** Is this vendor a store (a local shop) rather than a hotel? On any problem: no, so hotels keep their own checkout. */
    suspend fun isStoreVendor(vendorId: String?): Boolean {
        if (vendorId.isNullOrBlank()) return false
        storeVendors[vendorId]?.let { return it }
        val v = call("Stores", { api.isStoreVendor(mapOf("p_vendor_id" to vendorId)) }) { it.trim() == "true" }.getOrNull() ?: return false
        storeVendors[vendorId] = v
        return v
    }

    fun rememberStore(vendorId: String) { storeVendors[vendorId] = true }

    // ---------- Stores v2 ----------
    /** Product ids the customer asked to hear about when back in stock; empty on any problem. */
    suspend fun myStockAlerts(): Set<String> =
        call("Alerts", { api.storeMyStockAlerts() }) { raw -> JSONArray(raw).let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } }.getOrDefault(emptySet())

    suspend fun setStockAlert(productId: String, on: Boolean): Result<Unit> =
        call("Could not save", { api.storeNotifyMe(mapOf("p_product_id" to productId, "p_on" to on)) }) { }

    /** Items from the customer's own delivered shop orders that are still on sale; empty on any problem. */
    suspend fun buyAgain(): List<StoreQuickItem> =
        call("Buy again", { api.storeBuyAgain(mapOf("p_limit" to 12)) }) { StoreQuickItem.listFrom(JSONArray(it)) }.getOrDefault(emptyList())

    /** What people in the city order most from shops; empty on any problem. */
    suspend fun trending(cityId: String): List<String> =
        call("Trending", { api.storesTrending(mapOf("p_city_id" to cityId, "p_limit" to 8)) }) { raw -> JSONArray(raw).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrDefault(emptyList())

    /** "under_99" or "deals" from open shops in range; empty on any problem. */
    suspend fun shelf(cityId: String, kind: String, loc: StoreLoc?): List<StoreQuickItem> =
        call("Shelf", { api.storesShelf(buildMap { put("p_city_id", cityId); put("p_kind", kind); put("p_limit", 16); putAll(locArgs(loc)) }) }) { StoreQuickItem.listFrom(JSONArray(it)) }.getOrDefault(emptyList())

    /** The default saved address with a map pin, or any address with one; null = the list is not ranked by distance. */
    suspend fun customerLocation(repository: SndmartRepository): StoreLoc? {
        val uid = repository.sessionManager.getUserId()
        if (uid.isNullOrBlank()) return null
        val list = repository.getAddresses(uid).getOrNull().orEmpty()
        val a = list.firstOrNull { it.isDefault && it.lat != null && it.lng != null } ?: list.firstOrNull { it.lat != null && it.lng != null }
        return if (a?.lat != null && a.lng != null) StoreLoc(a.lat, a.lng) else null
    }
}

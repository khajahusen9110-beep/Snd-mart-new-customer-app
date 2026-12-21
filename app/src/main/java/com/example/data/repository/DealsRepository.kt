package com.example.data.repository

import android.content.Context
import com.example.data.model.*
import com.example.data.remote.SupabaseClient
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID

// Online Deals. Everything comes from the aff_* server functions; nothing is cached because deals end every day.

object DealsRepository {
    private val api get() = SupabaseClient.api

    private fun body(vararg a: Pair<String, Any?>) =
        JSONObject().apply { a.forEach { (k, v) -> put(k, v ?: JSONObject.NULL) } }.toString().toRequestBody("application/json".toMediaTypeOrNull())

    private suspend fun rpc(fn: String, vararg a: Pair<String, Any?>): Result<String> = try {
        val res = api.mpRpc(fn, body(*a))
        val raw = (if (res.isSuccessful) res.body()?.string() else res.errorBody()?.string()).orEmpty()
        if (res.isSuccessful) Result.success(raw)
        else Result.failure(Exception(if (raw.contains("DEAL_NOT_AVAILABLE")) "This deal has ended." else "Could not load deals (HTTP ${res.code()})"))
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(Exception(if (e is java.io.IOException) "No internet. Try again." else e.message ?: "Could not load deals"))
    }

    @Volatile private var enabledCache: Pair<Long, Boolean>? = null

    /** Is the Deals section switched on? Checked at most every 10 minutes (it only changes when the team flips it). */
    suspend fun enabled(): Boolean {
        enabledCache?.let { (at, on) -> if (System.currentTimeMillis() - at < 10 * 60_000) return on }
        val on = home(perShelf = 1).getOrNull()?.enabled == true
        enabledCache = System.currentTimeMillis() to on
        return on
    }

    suspend fun home(perShelf: Int = 10): Result<DealsHome> =
        rpc("aff_public_home", "p_per_shelf" to perShelf).mapCatching { raw ->
            if (raw.isBlank() || raw == "null") DealsJson.home(JSONObject()) else DealsJson.home(JSONObject(raw))
        }

    suspend fun deals(
        category: String? = null, storeId: String? = null, query: String? = null, sort: DealSort = DealSort.TOP,
        couponsOnly: Boolean = false, minDiscount: Int = 0, limit: Int = 30, offset: Int = 0,
    ): Result<DealsPage> = rpc(
        "aff_public_deals",
        "p_category" to category, "p_store" to storeId, "p_q" to query?.trim()?.takeIf { it.isNotEmpty() }, "p_sort" to sort.key,
        "p_coupons_only" to couponsOnly, "p_min_discount" to minDiscount, "p_limit" to limit, "p_offset" to offset,
    ).mapCatching { raw -> DealsJson.page(JSONObject(raw.ifBlank { "{}" })) }

    suspend fun deal(id: String): Result<DealDetail> = rpc("aff_public_deal", "p_id" to id).mapCatching { raw ->
        if (raw.isBlank() || raw == "null") throw Exception("This deal has ended.")
        DealsJson.detail(JSONObject(raw))
    }

    /** The tap on "Buy": the server saves the click and returns the store link that carries our click id. */
    suspend fun click(context: Context, dealId: String): Result<String> =
        rpc("aff_click", "p_deal_id" to dealId, "p_platform" to "app", "p_device_id" to deviceId(context)).mapCatching { raw ->
            JSONObject(raw).optString("url").takeIf { it.startsWith("https://") } ?: throw Exception("Could not open the store. Try again.")
        }

    /** A random id for this phone (not the Android id), so one phone's runaway taps are not counted many times. */
    private fun deviceId(context: Context): String {
        val p = context.getSharedPreferences("deals_prefs", Context.MODE_PRIVATE)
        return p.getString("device_id", null) ?: UUID.randomUUID().toString().also { p.edit().putString("device_id", it).apply() }
    }
}

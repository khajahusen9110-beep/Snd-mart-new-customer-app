package com.example.data.analytics

import android.os.Build
import android.util.Log
import com.example.data.remote.SupabaseClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Lightweight, fire-and-forget session + event tracking for the Super Admin analytics
 * dashboard — mirrors new-web-customer/src/lib/analytics.ts so both platforms feed the same
 * analytics_sessions/analytics_events tables with the same event_name vocabulary. Every call
 * here swallows its own errors; tracking must never crash the app or delay a real user action
 * (cart, checkout, order placement). No PII beyond the authenticated user id is ever sent.
 */
object Analytics {
    private const val TAG = "Analytics"
    // Load on the server: heartbeat every 3 min (was 1 min), a page view refreshes "last seen" at
    // most once a minute, and small events go out together in one request.
    private const val HEARTBEAT_MS = 180_000L
    private const val TOUCH_MIN_GAP_MS = 60_000L
    private const val FLUSH_AFTER_MS = 20_000L
    private const val FLUSH_AT_COUNT = 15
    private const val EVENT_COLUMNS = "session_id,user_id,event_name,page,metadata"
    /** Events that matter for money / funnel numbers go out at once (with anything queued before them). */
    private val SEND_NOW = setOf(
        "order_placed", "payment_failed", "payment_method_selected", "checkout_started",
        "registration_success", "login_success", "app_error"
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var sessionId: String? = null
    private var userId: String? = null
    private var started = false
    private var heartbeatJob: Job? = null
    @Volatile private var lastTouchMs = 0L
    private val pending = java.util.concurrent.ConcurrentLinkedQueue<Map<String, Any>>()
    private var flushJob: Job? = null

    private fun nowIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(java.util.Date())
    }

    /** Call once near app bootstrap (MainActivity), after the Supabase client is ready. */
    fun init(userId: String?) {
        this.userId = userId
        if (started) return
        started = true
        val id = UUID.randomUUID().toString()
        sessionId = id

        scope.launch {
            try {
                if (!SupabaseClient.isKeyConfigured()) return@launch
                val body = buildMap<String, Any> {
                    put("id", id)
                    this@Analytics.userId?.let { put("user_id", it) }
                    put("is_authenticated", this@Analytics.userId != null)
                    put("platform", "android")
                    put("device_type", "mobile")
                    put("os", "Android ${Build.VERSION.RELEASE}")
                    put("browser", "AndroidApp")
                    put("entry_page", "Home")
                    put("last_seen_at", nowIso())
                }
                SupabaseClient.api.upsertAnalyticsSession(body)
            } catch (e: Exception) {
                Log.w(TAG, "session init failed: ${e.message}")
            }
        }
        resumeHeartbeat()
    }

    /** Call when the user id becomes known/changes (login/logout) after [init] already ran. */
    fun setUserId(userId: String?) {
        this.userId = userId
    }

    /** Resume the periodic heartbeat — call from ON_RESUME. Safe to call repeatedly. */
    fun resumeHeartbeat() {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob = scope.launch {
            while (isActive) {
                heartbeatOnce()
                delay(HEARTBEAT_MS)
            }
        }
    }

    /** Pause the periodic heartbeat while the app is backgrounded — call from ON_PAUSE/ON_STOP. */
    fun pauseHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        flush() // app going to background: don't keep queued events waiting
    }

    private fun heartbeatOnce() {
        val id = sessionId ?: return
        val now = System.currentTimeMillis()
        if (now - lastTouchMs < TOUCH_MIN_GAP_MS) return
        lastTouchMs = now
        scope.launch {
            try {
                if (!SupabaseClient.isKeyConfigured()) return@launch
                SupabaseClient.api.touchAnalyticsSession("eq.$id", mapOf("last_seen_at" to nowIso()))
            } catch (e: Exception) {
                Log.w(TAG, "heartbeat failed: ${e.message}")
            }
        }
    }

    /** Call on every screen/route change. */
    fun trackPageView(page: String) {
        trackEvent("page_view", page = page)
        // A page view is also a sign of life — refresh last_seen_at without waiting for the
        // next heartbeat tick, so "Live Active Users" reacts promptly to real navigation.
        heartbeatOnce()
    }

    /**
     * Generic event tracker: product_view, add_to_cart, category_select, search,
     * checkout_started, payment_method_selected, order_placed, login_success,
     * registration_success, ... Fire-and-forget — never call this from a path that awaits
     * its result; cart/checkout/order placement must never wait on analytics.
     */
    fun trackEvent(eventName: String, metadata: Map<String, Any?>? = null, page: String? = null) {
        val id = sessionId ?: return
        val body = buildMap<String, Any> {
            put("session_id", id)
            this@Analytics.userId?.let { put("user_id", it) }
            put("event_name", eventName)
            page?.let { put("page", it) }
            val clean = metadata?.filterValues { it != null }
            if (!clean.isNullOrEmpty()) {
                @Suppress("UNCHECKED_CAST")
                put("metadata", clean as Map<String, Any>)
            }
        }
        pending.add(body)
        if (eventName in SEND_NOW || pending.size >= FLUSH_AT_COUNT) flush() else scheduleFlush()
    }

    @Synchronized
    private fun scheduleFlush() {
        if (flushJob?.isActive == true) return
        flushJob = scope.launch {
            delay(FLUSH_AFTER_MS)
            flush()
        }
    }

    /** Send everything queued in one request. */
    private fun flush() {
        val batch = mutableListOf<Map<String, Any>>()
        while (true) batch.add(pending.poll() ?: break)
        if (batch.isEmpty()) return
        scope.launch {
            try {
                if (!SupabaseClient.isKeyConfigured()) return@launch
                if (batch.size == 1) {
                    SupabaseClient.api.insertAnalyticsEvent(batch[0])
                } else {
                    SupabaseClient.api.insertAnalyticsEvents(EVENT_COLUMNS, batch)
                }
            } catch (e: Exception) {
                Log.w(TAG, "analytics flush (${batch.size}) failed: ${e.message}")
            }
        }
    }
}

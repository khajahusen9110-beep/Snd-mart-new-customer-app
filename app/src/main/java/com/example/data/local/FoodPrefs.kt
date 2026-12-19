package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Food section choices kept on this device: Veg mode (shared by the food home and every
 * restaurant menu) and the customer's favourite restaurants (heart on a restaurant card).
 * Exposed as StateFlows so every open screen updates the moment one of them changes.
 */
object FoodPrefs {
    private const val PREFS_NAME = "sndmart_food_prefs"
    private const val KEY_VEG_MODE = "veg_mode"
    private const val KEY_FAVOURITES = "favourite_hotels"

    private val _vegMode = MutableStateFlow(false)
    val vegMode: StateFlow<Boolean> = _vegMode.asStateFlow()

    private val _favourites = MutableStateFlow<Set<String>>(emptySet())
    val favourites: StateFlow<Set<String>> = _favourites.asStateFlow()

    @Volatile private var loaded = false

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Reads the saved values once per process; cheap to call from every screen. */
    fun load(context: Context) {
        if (loaded) return
        val p = prefs(context)
        _vegMode.value = p.getBoolean(KEY_VEG_MODE, false)
        _favourites.value = p.getStringSet(KEY_FAVOURITES, emptySet())?.toSet() ?: emptySet()
        loaded = true
    }

    fun setVegMode(context: Context, enabled: Boolean) {
        _vegMode.value = enabled
        prefs(context).edit().putBoolean(KEY_VEG_MODE, enabled).apply()
    }

    fun toggleFavourite(context: Context, vendorId: String) {
        val next = _favourites.value.toMutableSet().apply {
            if (!add(vendorId)) remove(vendorId)
        }.toSet()
        _favourites.value = next
        prefs(context).edit().putStringSet(KEY_FAVOURITES, next).apply()
    }
}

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
    private const val KEY_SOUNDS = "sounds_on"

    private val _vegMode = MutableStateFlow(false)
    val vegMode: StateFlow<Boolean> = _vegMode.asStateFlow()

    private val _favourites = MutableStateFlow<Set<String>>(emptySet())
    val favourites: StateFlow<Set<String>> = _favourites.asStateFlow()

    private val _soundsOn = MutableStateFlow(true)
    /** Offer / discount / add-to-cart sounds (they still stay quiet when the phone is on silent). */
    val soundsOn: StateFlow<Boolean> = _soundsOn.asStateFlow()

    @Volatile private var loaded = false

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Reads the saved values once per process; cheap to call from every screen. */
    fun load(context: Context) {
        if (loaded) return
        val p = prefs(context)
        _vegMode.value = p.getBoolean(KEY_VEG_MODE, false)
        _favourites.value = p.getStringSet(KEY_FAVOURITES, emptySet())?.toSet() ?: emptySet()
        _soundsOn.value = p.getBoolean(KEY_SOUNDS, true)
        com.example.util.FoodSounds.init(context)
        com.example.util.FoodSounds.enabled = _soundsOn.value
        loaded = true
    }

    fun setVegMode(context: Context, enabled: Boolean) {
        _vegMode.value = enabled
        prefs(context).edit().putBoolean(KEY_VEG_MODE, enabled).apply()
    }

    fun setSoundsOn(context: Context, on: Boolean) {
        _soundsOn.value = on
        com.example.util.FoodSounds.enabled = on
        prefs(context).edit().putBoolean(KEY_SOUNDS, on).apply()
    }

    fun toggleFavourite(context: Context, vendorId: String) {
        val next = _favourites.value.toMutableSet().apply {
            if (!add(vendorId)) remove(vendorId)
        }.toSet()
        _favourites.value = next
        prefs(context).edit().putStringSet(KEY_FAVOURITES, next).apply()
    }
}

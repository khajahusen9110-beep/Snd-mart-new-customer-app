package com.example.data.local

import android.content.Context
import com.example.data.model.addRecentSearch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stores choices kept on this device: favourite shops (heart on a shop card, "My shops" row) and recent searches.
 * Sounds use the same switch as Food (FoodPrefs.soundsOn), so one toggle covers the whole app.
 */
object StorePrefs {
    private const val PREFS_NAME = "sndmart_store_prefs"
    private const val KEY_FAVOURITES = "favourite_shops"
    private const val KEY_RECENT = "recent_searches"

    private val _favourites = MutableStateFlow<Set<String>>(emptySet())
    val favourites: StateFlow<Set<String>> = _favourites.asStateFlow()

    private val _recent = MutableStateFlow<List<String>>(emptyList())
    val recent: StateFlow<List<String>> = _recent.asStateFlow()

    @Volatile private var loaded = false

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context) {
        if (loaded) return
        val p = prefs(context)
        _favourites.value = p.getStringSet(KEY_FAVOURITES, emptySet())?.toSet() ?: emptySet()
        _recent.value = p.getString(KEY_RECENT, "").orEmpty().split('\n').filter { it.isNotBlank() }
        FoodPrefs.load(context)
        loaded = true
    }

    /** Returns true when the shop is now a favourite. */
    fun toggleFavourite(context: Context, storeId: String): Boolean {
        val next = _favourites.value.toMutableSet()
        val added = next.add(storeId)
        if (!added) next.remove(storeId)
        _favourites.value = next
        prefs(context).edit().putStringSet(KEY_FAVOURITES, next).apply()
        return added
    }

    fun addRecent(context: Context, term: String) {
        val next = addRecentSearch(_recent.value, term)
        if (next == _recent.value) return
        _recent.value = next
        prefs(context).edit().putString(KEY_RECENT, next.joinToString("\n")).apply()
    }

    fun clearRecent(context: Context) {
        _recent.value = emptyList()
        prefs(context).edit().remove(KEY_RECENT).apply()
    }
}

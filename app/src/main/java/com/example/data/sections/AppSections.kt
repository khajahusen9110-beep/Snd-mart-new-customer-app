package com.example.data.sections

import com.example.data.repository.CitySections
import com.example.data.repository.MarketRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The sections the customer's city shows, for every screen (home, bottom bar, search, login, account).
 * Starts with Food and Stores hidden, so nobody sees food for a moment before the switches load; the app
 * loads the real switches for the chosen city (MainActivity). Any error also means hidden.
 */
object AppSections {
    private val _state = MutableStateFlow(CitySections())
    val state: StateFlow<CitySections> = _state.asStateFlow()

    suspend fun refresh(cityId: String?) {
        _state.value = MarketRepository.citySections(cityId)
    }

    /** Tests and screenshots. */
    fun set(value: CitySections) { _state.value = value }
}

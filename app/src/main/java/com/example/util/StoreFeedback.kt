package com.example.util

/**
 * Vibration + sound for the Stores screens, the same feel as Food: a light tick on taps, a firmer click and a soft pop
 * when something goes into the cart, a ding-ding when free delivery is unlocked. Sounds stay quiet when the phone is on
 * silent / vibrate or when the customer has turned sounds off (one switch for Food and Stores). Controls that call these
 * put Modifier.noTapFeedback() on themselves, so the global tap tick does not play on top.
 */
object StoreFeedback {
    fun add() { AppFeedback.add(); FoodSounds.pop() }
    fun remove() { AppFeedback.remove() }
    fun unlock() { AppFeedback.success(); FoodSounds.unlock() }
    fun favourite(on: Boolean) { if (on) { AppFeedback.add(); FoodSounds.pop() } else AppFeedback.tap() }
    fun saved() { AppFeedback.success() }
    fun error() { AppFeedback.error() }
}

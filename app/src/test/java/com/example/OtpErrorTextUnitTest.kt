package com.example

import com.example.ui.screens.friendlyOtpError
import org.junit.Assert.assertEquals
import org.junit.Test

class OtpErrorTextUnitTest {
    @Test
    fun hookFailure_becomesPlainWords() {
        assertEquals(
            "Could not send the OTP just now. Please wait 30 seconds and try again.",
            friendlyOtpError("Service currently unavailable due to hook", "fallback")
        )
    }

    @Test
    fun serverMessage_isKept() {
        assertEquals("Too many OTP requests. Please try again later.", friendlyOtpError("Too many OTP requests. Please try again later.", "fallback"))
    }

    @Test
    fun empty_usesFallback() {
        assertEquals("fallback", friendlyOtpError(null, "fallback"))
        assertEquals("fallback", friendlyOtpError("  ", "fallback"))
    }
}

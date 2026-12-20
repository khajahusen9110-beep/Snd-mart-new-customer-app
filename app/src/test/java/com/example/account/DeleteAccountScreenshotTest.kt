package com.example.account

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.ui.screens.DeleteAccountDialog
import com.example.ui.theme.SndmartTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screenshots of Profile > Delete my account (only written with -Proborazzi.test.record=true). */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class DeleteAccountScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shoot(file: String, understood: Boolean, deleting: Boolean = false, error: String? = null) {
        rule.setContent {
            SndmartTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize())
                    DeleteAccountDialog(
                        understood = understood,
                        isDeleting = deleting,
                        error = error,
                        onUnderstoodChange = {},
                        onDismiss = {},
                        onConfirm = {}
                    )
                }
            }
        }
        rule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/account/$file.png")
    }

    @Test fun dialog_first_open() = shoot("delete_1_dialog", understood = false)

    @Test fun dialog_ticked() = shoot("delete_2_ticked", understood = true)

    @Test fun dialog_order_in_progress() = shoot(
        "delete_3_order_in_progress",
        understood = true,
        error = "You have an order in progress. You can delete your account after it is delivered or cancelled"
    )
}

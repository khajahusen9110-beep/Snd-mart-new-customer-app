package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.NaturalBadgeRed
import com.example.ui.theme.TextSecondary

/**
 * Confirmation for deleting the customer's own account (Profile > Delete my account).
 * Stateless so it can be screenshot-tested; ProfileScreen holds the state and calls the server.
 */
@Composable
fun DeleteAccountDialog(
    understood: Boolean,
    isDeleting: Boolean,
    error: String?,
    onUnderstoodChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        modifier = com.example.ui.components.globalTapFeedbackModifier,
        onDismissRequest = { if (!isDeleting) onDismiss() },
        title = { Text("Delete your account?", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("This removes your name, phone number, saved addresses, cart and notifications from Sndmart, and logs you out on every device.")
                Text("Past orders stay in our records without your name, because we need them for payments and taxes.", color = TextSecondary, fontSize = 13.sp)
                Text("Any wallet cashback is lost. Your marketplace posts are hidden.", color = TextSecondary, fontSize = 13.sp)
                Text("You can't delete your account while an order is on its way.", color = TextSecondary, fontSize = 13.sp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isDeleting) { onUnderstoodChange(!understood) }
                        .testTag("delete_account_understood")
                ) {
                    Checkbox(checked = understood, onCheckedChange = onUnderstoodChange, enabled = !isDeleting)
                    Text("I understand this can't be undone", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                error?.let { Text(it, color = NaturalBadgeRed, fontSize = 13.sp) }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = understood && !isDeleting,
                colors = ButtonDefaults.buttonColors(containerColor = NaturalBadgeRed),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.testTag("delete_account_confirm")
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Deleting...")
                } else {
                    Text("Delete account")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) { Text("Cancel") }
        }
    )
}

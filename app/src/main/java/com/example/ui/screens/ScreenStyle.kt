package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NaturalPrimary
import com.example.ui.theme.OutlineBorder

// Shared look of the smaller screens: white cards without a line on the cream page, big round corners,
// round text boxes with a green focus ring.

internal val AppCardShape = RoundedCornerShape(24.dp)
internal val AppCardBorder = BorderStroke(0.dp, Color.Transparent)

@Composable
internal fun appCardColors() = CardDefaults.cardColors(containerColor = Color.White)

@Composable
internal fun appCardElevation() = CardDefaults.cardElevation(defaultElevation = 0.dp)

/** Text-field colors: 14dp-style outline, primary focus border, white fill. */
@Composable
internal fun appFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NaturalPrimary,
    unfocusedBorderColor = OutlineBorder,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White
)

internal val AppFieldShape = RoundedCornerShape(18.dp)

package com.example.english.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.english.feedback.LocalEnFeedback
import com.example.english.feedback.Moment
import com.example.english.theme.En
import com.example.english.theme.EnMotion

/** Press feedback used everywhere: a springy 4% shrink + the matching sound and haptic. */
@Composable
fun Modifier.pressable(moment: Moment = Moment.Tap, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.96f else 1f, EnMotion.press(), label = "press")
    val feedback = LocalEnFeedback.current
    val view = LocalView.current
    return this
        .scale(s)
        .clickable(interactionSource = source, indication = null, enabled = enabled) {
            feedback.play(moment, view)
            onClick()
        }
}

enum class EnButtonStyle { Primary, Reward, Soft, Ghost, OnDark }

@Composable
fun EnButton(
    text: String,
    modifier: Modifier = Modifier,
    style: EnButtonStyle = EnButtonStyle.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    moment: Moment = Moment.Tap,
    height: Dp = 58.dp,
    onClick: () -> Unit
) {
    val (bg, fg) = when (style) {
        EnButtonStyle.Primary -> Brush.horizontalGradient(listOf(En.Indigo, Color(0xFF5B4BE0))) to Color.White
        EnButtonStyle.Reward -> Brush.horizontalGradient(listOf(En.Marigold, Color(0xFFFFC94D))) to En.Ink
        EnButtonStyle.Soft -> Brush.horizontalGradient(listOf(En.IndigoSoft, En.IndigoSoft)) to En.IndigoDeep
        EnButtonStyle.Ghost -> Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)) to En.Indigo
        EnButtonStyle.OnDark -> Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.14f))) to Color.White
    }
    val shape = RoundedCornerShape(height / 2)
    val glow = when (style) { EnButtonStyle.Primary -> En.Indigo; EnButtonStyle.Reward -> En.MarigoldDeep; else -> Color.Transparent }
    Box(
        modifier
            .height(height)
            .then(if (enabled && glow != Color.Transparent) Modifier.shadow(14.dp, shape, ambientColor = glow, spotColor = glow) else Modifier)
            .clip(shape)
            .background(if (enabled) bg else Brush.horizontalGradient(listOf(En.Line, En.Line)))
            .then(if (style == EnButtonStyle.Ghost) Modifier.border(1.5.dp, En.IndigoSoft, shape) else Modifier)
            .pressable(moment, enabled, onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = if (enabled) fg else En.InkMuted, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, color = if (enabled) fg else En.InkMuted)
        }
    }
}

@Composable
fun EnCard(
    modifier: Modifier = Modifier,
    color: Color = En.Card,
    border: Color? = En.Line,
    padding: Dp = 18.dp,
    radius: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier
            .clip(shape)
            .background(color)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .then(if (onClick != null) Modifier.pressable(Moment.Tap, true, onClick) else Modifier)
            .padding(padding)
    ) { content() }
}

/** A choice tile: big tap target, clear selected state with a check ring. */
@Composable
fun ChoiceTile(selected: Boolean, modifier: Modifier = Modifier, accent: Color = En.Indigo, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val sc by animateFloatAsState(if (selected) 1.02f else 1f, EnMotion.pop(), label = "sel")
    Row(
        modifier
            .scale(sc)
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.08f) else En.Card)
            .border(if (selected) 2.dp else 1.dp, if (selected) accent else En.Line, shape)
            .pressable(Moment.Select, true, onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .background(if (selected) accent else Color.Transparent)
                .border(2.dp, if (selected) accent else En.Line, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White))
        }
    }
}

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, color: Color = En.IndigoSoft, textColor: Color = En.IndigoDeep, icon: ImageVector? = null) {
    Row(
        modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { Icon(icon, null, tint = textColor, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(5.dp)) }
        Text(text, style = MaterialTheme.typography.labelMedium, color = textColor)
    }
}

/** Thin segmented progress used at the top of onboarding and tests. */
@Composable
fun TopProgress(step: Int, total: Int, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Box(Modifier.size(40.dp).clip(CircleShape).pressable(Moment.Tap, true, onBack), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = En.InkSoft)
            }
            Spacer(Modifier.width(8.dp))
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(total) { i ->
                val p by animateFloatAsState(if (i < step) 1f else 0f, label = "seg")
                Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(En.Line)) {
                    Box(Modifier.fillMaxWidth(p).height(6.dp).clip(RoundedCornerShape(3.dp)).background(En.Indigo))
                }
            }
        }
        Spacer(Modifier.width(16.dp))
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier, center: Boolean = false) {
    Column(modifier, horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
        Text(title, style = MaterialTheme.typography.headlineLarge, color = En.Ink, textAlign = if (center) TextAlign.Center else TextAlign.Start)
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = En.InkSoft, textAlign = if (center) TextAlign.Center else TextAlign.Start)
        }
    }
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = En.Ink, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(action, style = MaterialTheme.typography.labelMedium, color = En.Indigo, modifier = Modifier.pressable(Moment.Tap, true, onAction).padding(4.dp))
        }
    }
}

@Composable
fun IconBadge(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Surface(modifier.size(size), shape = RoundedCornerShape(size / 3), color = tint.copy(alpha = 0.12f), border = BorderStroke(0.dp, Color.Transparent)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.52f)) }
    }
}

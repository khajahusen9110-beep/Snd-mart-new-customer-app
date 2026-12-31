package com.example.ui.screens.market

import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.components.RoundIconButton
import com.example.ui.theme.MyzaarFont
import coil.request.ImageRequest

// =====================================================================================================================
// Sndmart Marketplace design system
//
// The app's "Hara Bazaar" look: market green, orange highlights, a cream page, white cards with big round corners.
// One type scale, three corner sizes. No glow, no glass, no gradients on surfaces.
// Every Marketplace screen uses only what is in this file, so the screens look like one product.
// =====================================================================================================================

internal object Mk {
    // Same colours as the rest of the app (ui/theme/Color.kt).

    // text
    val Ink = Color(0xFF17241C)  // TextPrimary
    val Ink2 = Color(0xFF45554B) // TextSecondary
    val Ink3 = Color(0xFF66736A) // small text (5:1 on white)

    // surfaces
    val Canvas = Color(0xFFF7F3E8)     // BackgroundLight
    val Surface = Color(0xFFFFFFFF)    // SurfaceLight
    val Sunken = Color(0xFFF0EADB)     // SurfaceVariantLight
    val Line = Color(0xFFF0EADB)       // OutlineSoft
    val LineStrong = Color(0xFFDBD3C1) // OutlineBorder

    // brand: market green, orange for highlights
    val Brand = Color(0xFF177A48)     // NaturalPrimary
    val BrandDeep = Color(0xFF0E4F30) // text and icons on the light green
    val BrandSoft = Color(0xFFE3F1E6) // NaturalPrimaryContainer
    val Orange = Color(0xFFF57C20)    // BrandOrange
    val OrangeSoft = Color(0xFFFFE3CC)

    // meaning
    val Success = Color(0xFF16723F)
    val SuccessSoft = Color(0xFFDDEFE0)
    val Gold = Color(0xFF8A5200)
    val GoldSoft = Color(0xFFFBE9B7)
    val Amber = Color(0xFFF0931B)     // AmberAccent (icons, stars)
    val Warn = Color(0xFF8A4B00)
    val WarnSoft = Color(0xFFFFE9CF)
    val Danger = Color(0xFFB3261E)    // ErrorRed
    val DangerSoft = Color(0xFFFCE6E1)
    val Info = Color(0xFF1B6670)
    val InfoSoft = Color(0xFFE1EFF0)
    val Heart = Color(0xFFD9480F)     // saved, NEW
    val Star = Color(0xFFF0931B)
    val Scrim = Color(0x8C0A1A11)
}

internal object MkType {
    val Display = TextStyle(fontFamily = MyzaarFont, fontSize = 27.sp, lineHeight = 33.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp)
    val H1 = TextStyle(fontFamily = MyzaarFont, fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp)
    val H2 = TextStyle(fontFamily = MyzaarFont, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.1).sp)
    val Title = TextStyle(fontFamily = MyzaarFont, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold)
    val Body = TextStyle(fontFamily = MyzaarFont, fontSize = 15.sp, lineHeight = 22.sp)
    val BodySm = TextStyle(fontFamily = MyzaarFont, fontSize = 13.sp, lineHeight = 18.sp)
    val Label = TextStyle(fontFamily = MyzaarFont, fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold)
    val Caption = TextStyle(fontFamily = MyzaarFont, fontSize = 12.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium)
    val Micro = TextStyle(fontFamily = MyzaarFont, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp)
    val Price = TextStyle(fontFamily = MyzaarFont, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum", letterSpacing = (-0.2).sp)
    val PriceLg = TextStyle(fontFamily = MyzaarFont, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum", letterSpacing = (-0.4).sp)
}

internal object MkShape {
    val Sm = RoundedCornerShape(12.dp)
    val Md = RoundedCornerShape(18.dp)
    val Lg = RoundedCornerShape(24.dp)
    val Sheet = RoundedCornerShape(28.dp)
    val Pill = RoundedCornerShape(50)
}

internal val MkGutter = 16.dp
/** Cards have no line around them: white on the cream page is enough. */
internal val MkHairline = BorderStroke(0.dp, Color.Transparent)

/** Material parts (checkbox, radio, switch, progress, text cursor, dialogs) follow the Marketplace colours. */
@Composable
internal fun MarketTheme(content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    val scheme = base.copy(
        primary = Mk.Brand, onPrimary = Color.White,
        primaryContainer = Mk.BrandSoft, onPrimaryContainer = Mk.BrandDeep,
        secondary = Mk.Ink, onSecondary = Color.White,
        secondaryContainer = Mk.BrandSoft, onSecondaryContainer = Mk.BrandDeep,
        background = Mk.Canvas, onBackground = Mk.Ink,
        surface = Mk.Surface, onSurface = Mk.Ink, onSurfaceVariant = Mk.Ink2,
        surfaceVariant = Mk.Sunken, outline = Mk.LineStrong, outlineVariant = Mk.Line,
        surfaceContainerLowest = Mk.Surface, surfaceContainerLow = Mk.Surface, surfaceContainer = Mk.Surface,
        surfaceContainerHigh = Mk.Surface, surfaceContainerHighest = Mk.Sunken,
        error = Mk.Danger, onError = Color.White,
    )
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
}

// ------------------------------------------------------------------------------------------------ motion + haptics

/** false when the person switched animations off in phone settings (accessibility, battery saver). */
@Composable
internal fun rememberMotionOn(): Boolean {
    val ctx = LocalContext.current
    return remember {
        runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f) > 0f
    }
}

/** Small, quick, never bouncy. */
internal fun <T> mkTween(motion: Boolean, ms: Int = 220): FiniteAnimationSpec<T> =
    if (motion) tween(ms, easing = FastOutSlowInEasing) else snap()

/** Light phone vibration for meaningful moments only. Follows the phone's own vibration setting. */
internal class MkHaptics(private val view: View) {
    fun tick() { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    fun confirm() {
        view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
    }
    fun toggle(on: Boolean) {
        if (Build.VERSION.SDK_INT >= 34) view.performHapticFeedback(if (on) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF)
        else tick()
    }
}

@Composable
internal fun rememberHaptics(): MkHaptics {
    val v = LocalView.current
    return remember(v) { MkHaptics(v) }
}

/** The thing shrinks a little while the finger is on it, so every tap feels answered. */
internal fun Modifier.pressScale(source: MutableInteractionSource, to: Float = 0.97f): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val motion = rememberMotionOn()
    val s by animateFloatAsState(if (pressed && motion) to else 1f, spring(stiffness = Spring.StiffnessMediumLow), label = "press")
    graphicsLayer { scaleX = s; scaleY = s }
}

// ------------------------------------------------------------------------------------------------ buttons

@Composable
internal fun MkPrimaryButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, loading: Boolean = false, icon: ImageVector? = null,
) {
    val src = remember { MutableInteractionSource() }
    Button(
        onClick = onClick, enabled = enabled && !loading, interactionSource = src, shape = MkShape.Pill,
        colors = ButtonDefaults.buttonColors(containerColor = Mk.Brand, contentColor = Color.White, disabledContainerColor = Mk.Sunken, disabledContentColor = Mk.Ink3),
        contentPadding = PaddingValues(horizontal = 20.dp),
        modifier = modifier.heightIn(min = 52.dp).pressScale(src),
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(20.dp), color = Mk.Ink3, strokeWidth = 2.dp)
        else {
            if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
            Text(text, style = MkType.Label.copy(fontSize = 15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun MkSecondaryButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, icon: ImageVector? = null, tint: Color = Mk.Ink, compact: Boolean = false,
) {
    val src = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick, enabled = enabled, interactionSource = src, shape = MkShape.Pill,
        border = BorderStroke(1.dp, if (enabled) Mk.LineStrong else Mk.Line),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Mk.Surface, contentColor = tint, disabledContentColor = Mk.Ink3),
        contentPadding = PaddingValues(horizontal = if (compact) 12.dp else 16.dp),
        modifier = modifier.heightIn(min = if (compact) 40.dp else 48.dp).pressScale(src),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, style = MkType.Label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun MkTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Mk.Brand, icon: ImageVector? = null, enabled: Boolean = true) {
    TextButton(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 40.dp), shape = MkShape.Md, colors = ButtonDefaults.textButtonColors(contentColor = color)) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, style = MkType.Label)
    }
}

/** Round icon button that sits on top of a photo. */
@Composable
internal fun MkPhotoIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Mk.Ink, solid: Boolean = true) {
    val src = remember { MutableInteractionSource() }
    Box(
        modifier.size(40.dp).pressScale(src, 0.9f).clip(CircleShape)
            .background(if (solid) Color.White.copy(alpha = 0.94f) else Color.Transparent)
            .clickable(interactionSource = src, indication = LocalIndication.current, role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = tint, modifier = Modifier.size(22.dp)) }
}

// ------------------------------------------------------------------------------------------------ surfaces

@Composable
internal fun MkCard(modifier: Modifier = Modifier, padding: Dp = 16.dp, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val src = remember { MutableInteractionSource() }
    if (onClick != null) Surface(
        onClick = onClick, interactionSource = src, shape = MkShape.Lg, color = Mk.Surface, border = MkHairline,
        modifier = modifier.fillMaxWidth().pressScale(src, 0.985f),
    ) { Column(Modifier.padding(padding), content = content) }
    else Surface(shape = MkShape.Lg, color = Mk.Surface, border = MkHairline, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(padding), content = content)
    }
}

@Composable
internal fun MkSectionHeader(title: String, modifier: Modifier = Modifier, sub: String? = null, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MkType.H2, color = Mk.Ink)
            if (sub != null) Text(sub, style = MkType.Caption, color = Mk.Ink3)
        }
        if (action != null) MkTextButton(action, onAction)
    }
}

@Composable
internal fun MkDivider(modifier: Modifier = Modifier) = HorizontalDivider(modifier, thickness = 1.dp, color = Mk.Line)

/** Sticky bar at the bottom of a screen for the main action. */
@Composable
internal fun MkBottomBar(content: @Composable ColumnScope.() -> Unit) {
    Surface(color = Mk.Surface, shadowElevation = 12.dp, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = MkGutter, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MkTopBar(
    title: String, onBack: (() -> Unit)?, subtitle: String? = null,
    scroll: TopAppBarScrollBehavior? = null, actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = {
            Column {
                Text(title, style = MkType.H1, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, style = MkType.Caption, color = Mk.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        navigationIcon = { if (onBack != null) RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, Modifier.padding(start = 12.dp, end = 8.dp), size = 42.dp) },
        actions = actions,
        scrollBehavior = scroll,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Mk.Canvas, scrolledContainerColor = Mk.Canvas),
    )
}

// ------------------------------------------------------------------------------------------------ chips + tags

/** A choice the person can tap. Selected = the brand green, the same as the category chips on the app home. */
@Composable
internal fun MkPill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val motion = rememberMotionOn()
    val bg by animateColorAsState(if (selected) Mk.Brand else Mk.Surface, mkTween(motion, 160), label = "pill")
    val fg by animateColorAsState(if (selected) Color.White else Mk.Ink, mkTween(motion, 160), label = "pillText")
    val src = remember { MutableInteractionSource() }
    Row(
        modifier.heightIn(min = 40.dp).pressScale(src, 0.95f).clip(MkShape.Pill).background(bg)
                        .clickable(interactionSource = src, indication = LocalIndication.current, role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, style = MkType.Label.copy(fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1)
    }
}

internal enum class Tone(val fg: Color, val bg: Color) {
    Neutral(Mk.Ink2, Mk.Sunken), Brand(Mk.BrandDeep, Mk.BrandSoft), Success(Mk.Success, Mk.SuccessSoft), Gold(Mk.Gold, Mk.GoldSoft),
    Warn(Mk.Warn, Mk.WarnSoft), Danger(Mk.Danger, Mk.DangerSoft), Info(Mk.Info, Mk.InfoSoft),
    Dark(Color.White, Color(0xB3000000)),
}

/** Small status label (Live, Featured, Waiting...). Not tappable. */
@Composable
internal fun MkTag(text: String, tone: Tone, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(
        modifier.clip(MkShape.Pill).background(tone.bg).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = tone.fg, modifier = Modifier.size(12.dp)); Spacer(Modifier.width(4.dp)) }
        Text(text, style = MkType.Micro, color = tone.fg, maxLines = 1)
    }
}

// ------------------------------------------------------------------------------------------------ messages

/** One line of information with an optional action. Replaces the old red/green boxes. */
@Composable
internal fun MkNotice(text: String, tone: Tone = Tone.Danger, modifier: Modifier = Modifier, icon: ImageVector? = null, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().clip(MkShape.Md).background(tone.bg).padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon ?: when (tone) { Tone.Danger -> Icons.Outlined.ErrorOutline; Tone.Warn -> Icons.Outlined.WarningAmber; Tone.Brand, Tone.Success -> Icons.Outlined.CheckCircle; else -> Icons.Outlined.Info },
            null, tint = tone.fg, modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(text, style = MkType.BodySm, color = tone.fg, modifier = Modifier.weight(1f).padding(end = 8.dp))
        if (action != null) MkTextButton(action, onAction, color = tone.fg)
    }
}

/** Old name kept so every screen keeps working: error = red, otherwise a calm green note. */
@Composable
internal fun Notice(text: String, error: Boolean = true) = MkNotice(text, if (error) Tone.Danger else Tone.Success)

@Composable
internal fun MkEmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(96.dp).clip(CircleShape).background(Color(0xFFD6EBCF)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Mk.BrandDeep, modifier = Modifier.size(42.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MkType.H2, color = Mk.Ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, style = MkType.BodySm, color = Mk.Ink2, textAlign = TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(16.dp)); MkSecondaryButton(action, onAction) }
    }
}

/** Grey shape that gently shimmers while something loads (still when animations are off). */
@Composable
internal fun Modifier.skeleton(shape: androidx.compose.ui.graphics.Shape = MkShape.Sm): Modifier {
    val motion = rememberMotionOn()
    val x = if (motion) {
        val t = rememberInfiniteTransition(label = "sk")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "sk").value
    } else 0.5f
    return this.clip(shape).background(
        Brush.linearGradient(
            listOf(Mk.Sunken, Color(0xFFFAF7EE), Mk.Sunken),
            start = Offset(x * 1600f - 600f, 0f), end = Offset(x * 1600f, 0f),
        ),
    )
}

@Composable
internal fun ListingSkeleton(modifier: Modifier = Modifier) {
    Surface(shape = MkShape.Lg, color = Mk.Surface, border = MkHairline, modifier = modifier.fillMaxWidth()) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).skeleton(RoundedCornerShape(0.dp)))
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.width(110.dp).height(20.dp).skeleton())
                Box(Modifier.fillMaxWidth(0.8f).height(16.dp).skeleton())
                Box(Modifier.fillMaxWidth(0.5f).height(14.dp).skeleton())
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ fields

/** Text box with its label above it (easier to read than a label inside the box). */
@Composable
internal fun MkField(
    value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    placeholder: String? = null, number: Boolean = false, phone: Boolean = false, singleLine: Boolean = true, minLines: Int = 1,
    prefix: String? = null, error: String? = null, helper: String? = null, maxChars: Int? = null, required: Boolean = false,
    imeSearch: Boolean = false, onSearch: () -> Unit = {},
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MkType.Label, color = Mk.Ink, modifier = Modifier.weight(1f, fill = false))
            if (required) Text("  Required", style = MkType.Micro, color = Mk.Ink3)
        }
        OutlinedTextField(
            value = value, onValueChange = onValueChange, singleLine = singleLine, minLines = minLines,
            placeholder = placeholder?.let { { Text(it, style = MkType.Body, color = Mk.Ink3) } },
            prefix = prefix?.let { { Text(it, style = MkType.Body, color = Mk.Ink2) } },
            isError = error != null, shape = MkShape.Md, textStyle = MkType.Body.copy(color = Mk.Ink),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (phone) KeyboardType.Phone else if (number) KeyboardType.Number else KeyboardType.Text,
                imeAction = if (imeSearch) androidx.compose.ui.text.input.ImeAction.Search else androidx.compose.ui.text.input.ImeAction.Default,
            ),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Mk.Brand, unfocusedBorderColor = Mk.LineStrong, errorBorderColor = Mk.Danger,
                focusedContainerColor = Mk.Surface, unfocusedContainerColor = Mk.Surface, errorContainerColor = Mk.Surface,
                cursorColor = Mk.Brand,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        val note = error ?: helper
        if (note != null || maxChars != null) Row {
            Text(note.orEmpty(), style = MkType.Caption, color = if (error != null) Mk.Danger else Mk.Ink3, modifier = Modifier.weight(1f))
            if (maxChars != null) Text("${value.length}/$maxChars", style = MkType.Caption, color = Mk.Ink3)
        }
    }
}

// ------------------------------------------------------------------------------------------------ small parts

/** "₹6,500 /month" with the number big and the period small. */
@Composable
internal fun PriceText(price: Double, period: String, modifier: Modifier = Modifier, style: TextStyle = MkType.Price, color: Color = Mk.Ink) {
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Text(rupees(price), style = style, color = color, maxLines = 1)
        val p = when (period) { "month" -> " /month"; "day" -> " /day"; else -> null }
        if (p != null) Text(p, style = MkType.BodySm, color = Mk.Ink2, modifier = Modifier.padding(bottom = 2.dp))
    }
}

/** Photo from the internet with a calm placeholder (category icon) while it loads or if it is missing. */
@Composable
internal fun ListingImage(url: String?, contentDescription: String?, placeholder: ImageVector, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Box(modifier, contentAlignment = Alignment.Center) {
        CategoryArt(placeholder, Modifier.matchParentSize(), iconSize = 26.dp)
        if (url != null) AsyncImage(
            model = remember(url) { ImageRequest.Builder(ctx).data(url).crossfade(true).build() },
            contentDescription = contentDescription, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize(),
        )
    }
}

/** First letters of the name in a circle. */
@Composable
internal fun MkAvatar(name: String?, size: Dp = 44.dp) {
    val initials = name.orEmpty().trim().split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "S" }
    Box(Modifier.size(size).clip(CircleShape).background(Mk.BrandSoft), contentAlignment = Alignment.Center) {
        Text(initials, style = MkType.Title.copy(fontSize = (size.value * 0.36f).sp), color = Mk.BrandDeep)
    }
}

/** Seller name with the green tick (only when Sndmart really verified them) and the buyers' rating. */
@Composable
internal fun SellerLine(name: String?, verified: Boolean, rating: Double?, ratingCount: Int, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(name ?: "Seller", style = MkType.Caption, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (verified) { Spacer(Modifier.width(3.dp)); Icon(Icons.Rounded.Verified, "Verified seller", tint = Mk.Success, modifier = Modifier.size(14.dp)) }
        ratingText(rating, ratingCount)?.let {
            Text("  ·  ", style = MkType.Caption, color = Mk.Ink3)
            Text(it, style = MkType.Caption, color = Mk.Star, maxLines = 1)
        }
    }
}

/** Heart that pops a little when you save something. */
@Composable
internal fun HeartButton(on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, light: Boolean = false) {
    val haptics = rememberHaptics()
    val motion = rememberMotionOn()
    val pop = remember { Animatable(1f) }
    LaunchedEffect(on) {
        if (on && motion) { pop.animateTo(1.25f, tween(110)); pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)) }
    }
    val src = remember { MutableInteractionSource() }
    Box(
        modifier.size(48.dp).clickable(
            interactionSource = src, indication = null, role = Role.Checkbox,
            onClickLabel = if (on) "Remove from saved" else "Save",
        ) { haptics.toggle(!on); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(36.dp).pressScale(src, 0.88f).graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .clip(CircleShape).background(if (light) Color.White.copy(alpha = 0.94f) else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (on) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (on) "Saved" else "Not saved", tint = if (on) Mk.Heart else Mk.Ink, modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** A calm icon for each kind of post, used where there is no photo. */
internal fun categoryIcon(name: String?, kind: String? = null): ImageVector {
    val n = name.orEmpty().lowercase()
    return when {
        "job" in n || kind == "job" || "staff" in n || "helper" in n || "driver" in n -> Icons.Outlined.WorkOutline
        "tractor" in n || "farm" in n || "harvest" in n -> Icons.Outlined.Agriculture
        "cycle" in n && "motor" !in n -> Icons.Outlined.PedalBike
        "book" in n || "study" in n -> Icons.AutoMirrored.Outlined.MenuBook
        "kids" in n || "baby" in n -> Icons.Outlined.ChildCare
        "sport" in n || "fitness" in n -> Icons.Outlined.SportsCricket
        "kitchen" in n -> Icons.Outlined.Kitchen
        "plot" in n || "land" in n -> Icons.Outlined.Landscape
        "pg" in n || "hostel" in n || "room" in n -> Icons.Outlined.Bed
        "shop" in n || "commercial" in n || "office" in n -> Icons.Outlined.Storefront
        "house" in n || "propert" in n || ("home" in n && "appliance" !in n) || "bhk" in n -> Icons.Outlined.Home
        "bike" in n || "two-wheel" in n || "scooter" in n -> Icons.Outlined.TwoWheeler
        "car" in n || "vehicle" in n -> Icons.Outlined.DirectionsCar
        "mobile" in n || "phone" in n || "tablet" in n -> Icons.Outlined.PhoneAndroid
        "laptop" in n || "tech" in n || "camera" in n || "electronic" in n || "gadget" in n -> Icons.Outlined.Laptop
        "furniture" in n || "sofa" in n -> Icons.Outlined.Chair
        "appliance" in n || "fridge" in n -> Icons.Outlined.Kitchen
        kind == "property" -> Icons.Outlined.Home
        else -> Icons.Outlined.Sell
    }
}

/** "2026-12-16T10:00:00Z" -> "16 Dec". Empty if it cannot be read. */
internal fun shortDate(iso: String?): String {
    if (iso.isNullOrBlank() || iso.length < 10) return ""
    return runCatching {
        val inF = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
        val outF = java.text.SimpleDateFormat("d MMM", java.util.Locale("en", "IN")).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
        outF.format(inF.parse(iso.substring(0, 10))!!)
    }.getOrDefault("")
}

/** A readable name for a post detail key: "bhk" -> "BHK", "km_driven" -> "Km driven", "area_sqft" -> "Area (sq ft)". */
internal fun attrLabel(key: String): String {
    val known = mapOf("poster_type" to "Posted by", "area_sqft" to "Area (sq ft)", "age_years" to "Age (years)")
    known[key]?.let { return it }
    val short = setOf("bhk", "rc", "ac", "tv", "id", "pg", "gb", "led", "km", "ram", "ssd", "hdd", "cctv", "dslr", "emi")
    return key.split('_').filter { it.isNotBlank() }.joinToString(" ") { w -> if (w in short) w.uppercase() else w }
        .replaceFirstChar { it.uppercase() }
}

/** A detail value for people: 25000 km -> "25,000". A year (2019) and small numbers stay as they are. */
internal fun attrValue(key: String, value: String): String {
    val v = value.trim()
    if ("year" in key || v.length < 4 || !v.all(Char::isDigit)) return v
    return v.toLongOrNull()?.let { "%,d".format(java.util.Locale("en", "IN"), it) } ?: v
}

/** The model year a seller types must be a real one: 1950 to next year. null when it is fine or still empty. */
internal fun yearProblem(key: String, value: String?): String? {
    if (key != "year" || value.isNullOrBlank()) return null
    val y = value.toIntOrNull()
    val max = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) + 1
    return if (y == null || y < 1950 || y > max) "Enter a year from 1950 to $max" else null
}

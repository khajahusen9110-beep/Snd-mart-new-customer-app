package com.example.ui.screens.hub

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.repository.MarketListing
import com.example.data.repository.MarketRepository
import com.example.data.repository.SndmartRepository
import com.example.data.repository.StoresRepository
import com.example.ui.screens.market.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.util.Locale

// One search for the whole app: dishes, shop products and Market posts, grouped by section.
// Each section is asked at the same time; a section that fails or has nothing is just left out.

/** One row of the results. */
data class HubHit(val section: HubSection, val id: String, val title: String, val sub: String, val price: String?, val image: String?, val emoji: String, val extra: String? = null)

private enum class Group(val label: String, val emoji: String) { Food("Food", "🍛"), Stores("Stores", "🛒"), Market("Homes & items", "🧭") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubSearchScreen(
    repository: SndmartRepository,
    storesOn: Boolean,
    /** City Admin's Food switch: off = no dishes in the results and nothing about food in the texts. */
    foodOn: Boolean = true,
    onBack: () -> Unit,
    onOpenHotel: (id: String, name: String) -> Unit,
    onOpenStore: (id: String) -> Unit,
    onOpenListing: (id: String) -> Unit,
) = MarketTheme {
    val city by repository.sessionManager.selectedCity.collectAsState()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<Map<Group, List<HubHit>>>(emptyMap()) }
    var loading by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf<Group?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val text = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (r.resultCode == Activity.RESULT_OK && !text.isNullOrBlank()) query = text
    }

    LaunchedEffect(query, city?.id) {
        val q = query.trim()
        val cityId = city?.id
        if (q.length < 2 || cityId == null) { results = emptyMap(); loading = false; return@LaunchedEffect }
        delay(350) // wait until the person stops typing
        loading = true
        results = coroutineScope {
            val food = async {
                if (!foodOn) emptyList() else repository.searchHotelDishes(cityId, q).getOrNull().orEmpty().take(20).map { p ->
                    HubHit(HubSection.Food, p.baseProduct.vendorId ?: "", p.baseProduct.name, listOfNotNull(p.soldVendorName, if (p.hotelOpen) null else "closed now").joinToString(" · "),
                        rupees(p.effectivePrice), p.baseProduct.imageUrl, "🍛", extra = p.soldVendorName)
                }.filter { it.id.isNotBlank() }
            }
            val stores = async {
                if (!storesOn) emptyList() else StoresRepository.search(cityId, StoresRepository.customerLocation(repository), q, "cheapest").getOrNull().orEmpty().take(20).map { h ->
                    HubHit(HubSection.Stores, h.storeId, h.name, listOfNotNull(h.storeName, h.distanceKm?.let { distanceText(it) }).joinToString(" · "), rupees(h.price), h.imageUrl, "🛒")
                }
            }
            val market = async {
                val fix = LastFix.value
                MarketRepository.nearby(cityId, fix?.lat, fix?.lng, 30.0, null, q, if (fix != null) "nearest" else "newest", 0, 20).getOrNull()?.first.orEmpty().map { l -> marketHit(l) }
            }
            mapOf(Group.Food to food.await(), Group.Stores to stores.await(), Group.Market to market.await()).filterValues { it.isNotEmpty() }
        }
        if (filter != null && filter !in results) filter = null
        loading = false
    }

    fun open(h: HubHit) = when (h.section) {
        HubSection.Food -> onOpenHotel(h.id, h.extra ?: "Hotel")
        HubSection.Stores -> onOpenStore(h.id)
        HubSection.Property, HubSection.SecondHand -> onOpenListing(h.id)
        else -> Unit
    }

    Scaffold(containerColor = Mk.Canvas, topBar = {
        Column {
        com.example.ui.components.SheetTopBar("What are you looking for?", onBack)
        // the search box lies on the page, just under the round top of the sheet
        Row(Modifier.fillMaxWidth().background(Mk.Canvas).padding(horizontal = MkGutter).padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text(searchHint(foodOn, storesOn), style = MkType.Body, color = Mk.Ink3) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear", tint = Mk.Ink2) }
                    else IconButton(onClick = {
                        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        try { listen.launch(i) } catch (_: ActivityNotFoundException) { }
                    }) { Icon(Icons.Rounded.Mic, "Speak", tint = Mk.Brand) }
                },
                shape = MkShape.Md,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { }),
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Mk.Surface, unfocusedContainerColor = Mk.Surface, unfocusedBorderColor = Mk.LineStrong, focusedBorderColor = Mk.Brand),
                modifier = Modifier.weight(1f).focusRequester(focus).testTag("hub_search_box"),
            )
        }
        }
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            if (results.isNotEmpty()) item("chips") {
                LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    item("all") { MkPill("All ${results.values.sumOf { it.size }}", filter == null, { filter = null }) }
                    items(results.keys.toList(), key = { it.name }) { g -> MkPill("${g.label} ${results[g]?.size ?: 0}", filter == g, { filter = g }) }
                }
            }
            when {
                query.trim().length < 2 -> item("hint") {
                    Column(Modifier.padding(MkGutter)) {
                        Text("Try", style = MkType.Caption, color = Mk.Ink3)
                        Spacer(Modifier.height(8.dp))
                        searchTries(foodOn, storesOn).chunked(5).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { w -> MkPill(w, false, { query = w }) } }
                        }
                    }
                }
                loading && results.isEmpty() -> items(4, key = { "sk$it" }) { Box(Modifier.padding(horizontal = MkGutter, vertical = 6.dp).fillMaxWidth().height(64.dp).clip(MkShape.Md).background(Mk.Sunken)) }
                results.isEmpty() -> item("none") {
                    MkEmptyState(Icons.Outlined.SearchOff, "Nothing found for \"${query.trim()}\"", if (foodOn || storesOn) "Try another word, or open a section from the home." else "Try another word, like 2 BHK, plot or bike.", Modifier.padding(MkGutter))
                }
                else -> results.filterKeys { filter == null || it == filter }.forEach { (g, hits) ->
                    item("h_${g.name}") {
                        Row(Modifier.padding(start = MkGutter, end = MkGutter, top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(g.label, style = MkType.Title, color = Mk.Ink, modifier = Modifier.weight(1f))
                            if (filter == null && hits.size > 3) TextButton(onClick = { filter = g }) { Text("See ${hits.size}", style = MkType.Label, color = Mk.Brand) }
                        }
                    }
                    item("g_${g.name}") {
                        MkCard(Modifier.padding(horizontal = MkGutter), padding = 0.dp) {
                            (if (filter == null) hits.take(3) else hits).forEachIndexed { i, h ->
                                if (i > 0) MkDivider()
                                HitRow(h) { open(h) }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun marketHit(l: MarketListing): HubHit {
    val (section, emoji) = when (l.kind) {
        "property" -> HubSection.Property to "🏠"
        else -> HubSection.SecondHand to "♻️"
    }
    return HubHit(section, l.id, l.title, listOfNotNull(l.categoryName.takeIf { it.isNotBlank() }, l.locality, l.distanceKm?.let { distanceText(it) }).joinToString(" · "),
        rupees(l.price, l.period), l.coverUrl, emoji)
}

@Composable
private fun HitRow(h: HubHit, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(MkShape.Md).background(Mk.Sunken), contentAlignment = Alignment.Center) {
            if (h.image.isNullOrBlank()) com.example.ui.components.Art(artOf(h.emoji), 32.dp)
            else AsyncImage(h.image, h.title, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(h.title, style = MkType.Label, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (h.sub.isNotBlank()) Text(h.sub, style = MkType.Caption, color = Mk.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        h.price?.let { Text(it, style = MkType.Label, color = Mk.Ink, modifier = Modifier.padding(start = 8.dp)) }
    }
}

/** The drawing for a result without a photo. */
private fun artOf(mark: String): Int = when (mark) {
    "🍛" -> com.example.R.drawable.art_biryani
    "🛒" -> com.example.R.drawable.art_basket
    "🏠" -> com.example.R.drawable.art_home
    "♻️" -> com.example.R.drawable.art_used
    else -> com.example.R.drawable.art_search
}

/** The grey text in the search box: only the sections this city shows. */
internal fun searchHint(foodOn: Boolean, storesOn: Boolean): String = when {
    foodOn && storesOn -> "Search food, shops, homes"
    foodOn -> "Search food, homes, bikes"
    storesOn -> "Search shops, homes, bikes"
    else -> "Search homes, plots, bikes, mobiles"
}

/** A few words to tap when the box is empty. */
internal fun searchTries(foodOn: Boolean, storesOn: Boolean): List<String> =
    listOfNotNull("Biryani".takeIf { foodOn }, "Milk".takeIf { storesOn }, "2 BHK", "Bike") +
        if (foodOn || storesOn) emptyList() else listOf("Plot", "Mobile", "Shop for rent")

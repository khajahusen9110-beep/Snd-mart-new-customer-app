package com.example.ui.screens.deals

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.data.repository.DealsRepository
import com.example.util.AppFeedback
import com.example.util.FoodSounds
import kotlinx.coroutines.launch

// =====================================================================================================================
// Online Deals screens. Each screen is a stateful wrapper (loads from DealsRepository) around a plain content
// composable, so the screenshot tests can draw the same screens with sample data.
// =====================================================================================================================

/** Opens the store through our click link; the phone's browser or the store's own app takes it from there. */
internal fun openStore(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        android.widget.Toast.makeText(context, "No browser found to open the store.", android.widget.Toast.LENGTH_SHORT).show()
    }
}

internal fun copyCoupon(context: Context, code: String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("Coupon", code))
    AppFeedback.add()
    FoodSounds.pop()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DealsTopBar(title: String, sub: String?, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = {
            Column {
                Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = Dl.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sub != null) Text(sub, fontSize = 11.sp, color = Dl.Muted, maxLines = 1)
            }
        },
        navigationIcon = { com.example.ui.components.RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = { AppFeedback.tap(); onBack() }, modifier = Modifier.padding(start = 12.dp, end = 6.dp), size = 42.dp) },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Dl.Page)
    )
}

@Composable
private fun DealsSearchField(value: String, onChange: (String) -> Unit, onSearch: (String) -> Unit, modifier: Modifier = Modifier, hint: String = "Search deals, brands or stores") {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true, shape = RoundedCornerShape(28.dp),
        placeholder = { Text(hint, color = Dl.Muted, maxLines = 1) },
        leadingIcon = { Icon(Icons.Filled.Search, null, tint = Dl.Ink) },
        trailingIcon = { if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Filled.Clear, "Clear", tint = Dl.Muted) } },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { if (value.isNotBlank()) onSearch(value.trim()) }),
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White, focusedBorderColor = Dl.Brand, unfocusedBorderColor = Dl.Line),
        modifier = modifier.fillMaxWidth().testTag("deals_search")
    )
}

@Composable
private fun CenterMessage(title: String, text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(26.dp)).background(Dl.BrandSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.LocalOffer, null, tint = Dl.Brand, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Dl.Ink, textAlign = TextAlign.Center)
        Text(text, fontSize = 13.sp, color = Dl.Muted, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(12.dp))
            Button(onClick = onAction, colors = ButtonDefaults.buttonColors(containerColor = Dl.Brand)) { Text(action) }
        }
    }
}

// ------------------------------------------------------------------------------------------------ Deals home

@Composable
fun DealsHomeScreen(
    onBack: () -> Unit,
    onOpenDeal: (String) -> Unit,
    onOpenList: (DealsListArgs) -> Unit,
) {
    var home by remember { mutableStateOf<DealsHome?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) {
        error = null
        DealsRepository.home().onSuccess { home = it }.onFailure { error = it.message }
    }
    Scaffold(containerColor = Dl.Page, topBar = { DealsTopBar("Online Deals", "Best offers from top stores, checked by Myzaar", onBack) }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            val h = home
            when {
                h != null && h.enabled -> DealsHomeContent(h, onOpenDeal = { AppFeedback.tap(); onOpenDeal(it.id) }, onOpenList = { AppFeedback.tap(); onOpenList(it) })
                h != null -> CenterMessage("Deals are coming soon", "Online store offers will show here soon.")
                error != null -> CenterMessage("Could not load deals", error!!, "Try again") { reload++ }
                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Dl.Brand) }
            }
        }
    }
}

@Composable
fun DealsHomeContent(
    home: DealsHome,
    onOpenDeal: (DealCard) -> Unit,
    onOpenList: (DealsListArgs) -> Unit,
    modifier: Modifier = Modifier,
) {
    var q by remember { mutableStateOf("") }
    LazyColumn(modifier.fillMaxSize().testTag("deals_home"), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                DealsSearchField(q, { q = it }, { onOpenList(DealsListArgs(null, null, it, "\"$it\"")) })
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Verified, null, tint = Dl.Green, modifier = Modifier.size(16.dp))
                    Text("${home.total} live deals · prices from the store's own site", fontSize = 12.sp, color = Dl.Ink2)
                }
            }
        }
        if (home.featured.isNotEmpty()) item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(home.featured, key = { "f" + it.id }) { d -> FeaturedCard(d, colorFor(d.categoryId, home.categories), onOpenDeal) }
            }
        }
        if (home.categories.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHead("Shop by category", action = null)
                CategoryGrid(home.categories) { onOpenList(DealsListArgs(it.id, null, null, it.name)) }
            }
        }
        if (home.stores.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHead("Top stores", "Tap a store to see all its offers", action = null)
                StoreRow(home.stores) { onOpenList(DealsListArgs(null, it.id, null, it.name)) }
            }
        }
        if (home.endingSoon.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHead("Ending soon", "Grab these before they go", action = "See all") { onOpenList(DealsListArgs(null, null, null, "Ending soon", ending = true)) }
                DealShelfRow(home.endingSoon, home.categories, onOpenDeal)
            }
        }
        items(home.shelves, key = { "s" + it.categoryId }) { shelf ->
            val count = home.categories.firstOrNull { it.id == shelf.categoryId }?.count
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHead(shelf.name, count?.let { "$it deals" }) { onOpenList(DealsListArgs(shelf.categoryId, null, null, shelf.name)) }
                DealShelfRow(shelf.deals, home.categories, onOpenDeal)
            }
        }
        item { DisclosureNote(home.disclosure, Modifier.padding(horizontal = 16.dp)) }
    }
}

// ------------------------------------------------------------------------------------------------ list (category / store / search)

data class DealsListArgs(val category: String?, val storeId: String?, val query: String?, val title: String, val ending: Boolean = false)

@Composable
fun DealsListScreen(args: DealsListArgs, onBack: () -> Unit, onOpenDeal: (String) -> Unit) {
    var sort by remember { mutableStateOf(if (args.ending) DealSort.ENDING else DealSort.TOP) }
    var couponsOnly by remember { mutableStateOf(false) }
    var minDiscount by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf(args.query.orEmpty()) }
    var submitted by remember { mutableStateOf(args.query) }
    var deals by remember { mutableStateOf<List<DealCard>>(emptyList()) }
    var total by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var categories by remember { mutableStateOf<List<DealCategory>>(emptyList()) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { DealsRepository.home(perShelf = 1).onSuccess { categories = it.categories } }
    LaunchedEffect(sort, couponsOnly, minDiscount, submitted) {
        loading = true; error = null
        DealsRepository.deals(args.category, args.storeId, submitted, sort, couponsOnly, minDiscount, 30, 0)
            .onSuccess { deals = it.deals; total = it.total }.onFailure { error = it.message }
        loading = false
    }
    val loadMore: () -> Unit = {
        if (!loading && deals.size < total) scope.launch {
            loading = true
            DealsRepository.deals(args.category, args.storeId, submitted, sort, couponsOnly, minDiscount, 30, deals.size)
                .onSuccess { p -> deals = (deals + p.deals).distinctBy { it.id } }
            loading = false
        }
    }

    Scaffold(containerColor = Dl.Page, topBar = { DealsTopBar(args.title, if (total > 0) "$total deals" else null, onBack) }) { pad ->
        DealsListContent(
            deals = deals, total = total, categories = categories, loading = loading, error = error,
            query = query, onQuery = { query = it }, onSearch = { submitted = it.ifBlank { null } },
            sort = sort, onSort = { AppFeedback.tap(); sort = it },
            couponsOnly = couponsOnly, onCouponsOnly = { AppFeedback.tap(); couponsOnly = it },
            minDiscount = minDiscount, onMinDiscount = { AppFeedback.tap(); minDiscount = it },
            onOpenDeal = { AppFeedback.tap(); onOpenDeal(it.id) }, onLoadMore = loadMore,
            modifier = Modifier.padding(pad)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DealsListContent(
    deals: List<DealCard>, total: Int, categories: List<DealCategory>, loading: Boolean, error: String?,
    query: String, onQuery: (String) -> Unit, onSearch: (String) -> Unit,
    sort: DealSort, onSort: (DealSort) -> Unit,
    couponsOnly: Boolean, onCouponsOnly: (Boolean) -> Unit,
    minDiscount: Int, onMinDiscount: (Int) -> Unit,
    onOpenDeal: (DealCard) -> Unit, onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var sortOpen by remember { mutableStateOf(false) }
    val grid = rememberLazyGridState()
    val nearEnd by remember { derivedStateOf { (grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= grid.layoutInfo.totalItemsCount - 4 } }
    LaunchedEffect(nearEnd, deals.size) { if (nearEnd && deals.isNotEmpty()) onLoadMore() }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2), state = grid, modifier = modifier.fillMaxSize().testTag("deals_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(2) }) { DealsSearchField(query, onQuery, onSearch, hint = "Search in these deals") }
        item(span = { GridItemSpan(2) }) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChipPill("Sort: ${sort.label}", sort != DealSort.TOP, { sortOpen = true }, Icons.Filled.SwapVert) }
                item { FilterChipPill("Coupons", couponsOnly, { onCouponsOnly(!couponsOnly) }, Icons.Filled.ConfirmationNumber) }
                item { FilterChipPill("30% off +", minDiscount == 30, { onMinDiscount(if (minDiscount == 30) 0 else 30) }) }
                item { FilterChipPill("50% off +", minDiscount == 50, { onMinDiscount(if (minDiscount == 50) 0 else 50) }) }
                item { FilterChipPill("70% off +", minDiscount == 70, { onMinDiscount(if (minDiscount == 70) 0 else 70) }) }
            }
        }
        when {
            error != null && deals.isEmpty() -> item(span = { GridItemSpan(2) }) { CenterMessage("Could not load deals", error) }
            !loading && deals.isEmpty() -> item(span = { GridItemSpan(2) }) {
                CenterMessage("No deals match", if (couponsOnly || minDiscount > 0) "Try removing a filter." else "New deals arrive every hour. Check back soon.")
            }
            else -> items(deals, key = { it.id }) { d -> DealGridCard(d, colorFor(d.categoryId, categories), onOpenDeal) }
        }
        if (loading) item(span = { GridItemSpan(2) }) {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Dl.Brand, modifier = Modifier.size(28.dp)) }
        }
    }

    if (sortOpen) ModalBottomSheet(onDismissRequest = { sortOpen = false }, containerColor = com.example.ui.theme.BackgroundLight) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text("Sort deals", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            DealSort.entries.forEach { s ->
                Row(
                    Modifier.fillMaxWidth().clickable { onSort(s); sortOpen = false }.padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.label, fontSize = 15.sp, fontWeight = if (s == sort) FontWeight.Bold else FontWeight.Normal, color = Dl.Ink, modifier = Modifier.weight(1f))
                    if (s == sort) Icon(Icons.Filled.Check, null, tint = Dl.Brand)
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ one deal

@Composable
fun DealDetailScreen(dealId: String, onBack: () -> Unit, onOpenDeal: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<DealDetail?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var opening by remember { mutableStateOf(false) }
    LaunchedEffect(dealId) { DealsRepository.deal(dealId).onSuccess { detail = it }.onFailure { error = it.message } }

    Scaffold(containerColor = Dl.Page, topBar = { DealsTopBar(detail?.card?.storeName ?: "Deal", null, onBack) }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            val d = detail
            when {
                d != null -> DealDetailContent(
                    d, opening = opening,
                    onCopy = { copyCoupon(context, it) },
                    onBuy = {
                        AppFeedback.tap()
                        opening = true
                        d.card.couponCode?.let { copyCoupon(context, it) }
                        scope.launch {
                            DealsRepository.click(context, d.card.id)
                                .onSuccess { openStore(context, it) }
                                .onFailure { AppFeedback.error(); android.widget.Toast.makeText(context, it.message, android.widget.Toast.LENGTH_SHORT).show() }
                            opening = false
                        }
                    },
                    onOpenDeal = { AppFeedback.tap(); onOpenDeal(it.id) }
                )
                error != null -> CenterMessage("This deal is not available", error!!, "Go back", onBack)
                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Dl.Brand) }
            }
        }
    }
}

@Composable
fun DealDetailContent(
    detail: DealDetail, opening: Boolean, onCopy: (String) -> Unit, onBuy: () -> Unit, onOpenDeal: (DealCard) -> Unit,
    modifier: Modifier = Modifier, categories: List<DealCategory> = emptyList(),
) {
    val d = detail.card
    var copied by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }
    val color = colorFor(d.categoryId, categories)
    Column(modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).testTag("deal_detail")) {
            Box(Modifier.padding(horizontal = 16.dp)) {
                DealArt(d, color, Modifier.fillMaxWidth().height(210.dp), headlineSize = 38)
                if (d.imageUrl != null) OffBadge(d.percentOff, Modifier.align(Alignment.BottomStart).padding(10.dp), big = true)
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StoreLogo(d.storeName, d.storeLogo, 28.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(d.storeName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Dl.Ink2, modifier = Modifier.weight(1f))
                    EndsChip(d.endsOn)
                }
                Text(d.title, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = Dl.Ink, lineHeight = 25.sp)
                if (d.dealPrice != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    PriceLine(d, big = true)
                    Spacer(Modifier.width(10.dp))
                    OffBadge(d.percentOff, big = true)
                }

                if (d.couponCode != null) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Dl.GreenSoft).dashedBorder(Dl.Green, 14.dp).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Use this code at checkout", fontSize = 11.sp, color = Dl.Green)
                            Text(d.couponCode, fontSize = 20.sp, fontWeight = FontWeight.Black, color = Dl.Green, letterSpacing = 1.5.sp)
                        }
                        Button(
                            onClick = { onCopy(d.couponCode); copied = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Dl.Green), shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("copy_coupon")
                        ) {
                            Icon(if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (copied) "Copied" else "Copy", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // how it works, in three short steps
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("How to get this deal", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = Dl.Ink)
                    Step(1, "Tap the button below. ${d.storeName} opens in your browser or app.")
                    Step(2, if (d.couponCode != null) "Add the item and paste the code at checkout." else "Add the item. The offer price shows on the store.")
                    Step(3, "Pay on ${d.storeName}. Delivery and returns are by ${d.storeName}.")
                }

                if (!detail.description.isNullOrBlank() && detail.description != d.title) {
                    Text(detail.description, fontSize = 13.sp, color = Dl.Ink2, lineHeight = 18.sp)
                }
                if (!detail.terms.isNullOrBlank()) {
                    Text(
                        if (showTerms) "Hide offer terms" else "Offer terms", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Dl.Brand,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { showTerms = !showTerms }.padding(vertical = 4.dp)
                    )
                    if (showTerms) Text(detail.terms, fontSize = 12.sp, color = Dl.Muted, lineHeight = 17.sp)
                }
                DisclosureNote(detail.disclosure)
            }
            if (detail.similar.isNotEmpty()) {
                SectionHead("More like this", action = null)
                Spacer(Modifier.height(10.dp))
                DealShelfRow(detail.similar, categories, onOpenDeal)
                Spacer(Modifier.height(16.dp))
            }
        }
        Surface(shadowElevation = 12.dp, color = Color.White) {
            Button(
                onClick = onBuy, enabled = !opening, shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = Dl.Brand),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).height(52.dp).testTag("buy_on_store")
            ) {
                if (opening) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                else {
                    Text(if (d.couponCode != null) "Copy code & go to ${d.storeName}" else "Get deal on ${d.storeName}", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(20.dp).clip(RoundedCornerShape(50)).background(Dl.BrandSoft), contentAlignment = Alignment.Center) {
            Text("$n", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Dl.Brand)
        }
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 12.sp, color = Dl.Ink2, lineHeight = 17.sp, modifier = Modifier.padding(top = 1.dp))
    }
}

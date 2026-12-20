package com.example.ui.screens.market

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.repository.MarketCategory
import com.example.data.repository.MarketFilterArgs
import com.example.data.repository.MarketRepository

// Filter sheet for the Marketplace list: type, price, the category's own details (BHK, furnishing, shift...),
// who posted it, distance and order. Built from the category's questions, so a new category gets filters for free.

/** Everything the person picked in the sheet. */
internal data class MarketFilter(
    val minPrice: Double? = null,
    val maxPrice: Double? = null,
    val attrs: Map<String, Set<String>> = emptyMap(),
    val sellerType: String? = null,
    val radiusKm: Double = DEFAULT_RADIUS_KM,
    val sort: String = "auto",
) {
    /** How many things are switched on (shown on the Filters button). */
    val activeCount: Int
        get() = listOf(minPrice != null || maxPrice != null, sellerType != null, radiusKm != DEFAULT_RADIUS_KM, sort != "auto").count { it } +
            attrs.values.count { it.isNotEmpty() }

    fun toArgs(): MarketFilterArgs =
        MarketFilterArgs(minPrice, maxPrice, attrs.filterValues { it.isNotEmpty() }, sellerType)

    /** The order the server understands. "auto" = nearest when we know where you are, else newest. */
    fun serverSort(haveLocation: Boolean): String = when (sort) {
        "auto" -> if (haveLocation) "nearest" else "newest"
        else -> sort
    }

    companion object { const val DEFAULT_RADIUS_KM = 25.0 }
}

/** Price steps that make sense for rent, salary or a sale. */
internal fun pricePresets(kind: String?, isSale: Boolean): List<Pair<String, Pair<Double?, Double?>>> = when {
    kind == "job" -> listOf("Up to ₹10,000" to (null to 10_000.0), "₹10,000 - 15,000" to (10_000.0 to 15_000.0), "₹15,000 - 25,000" to (15_000.0 to 25_000.0), "₹25,000+" to (25_000.0 to null))
    isSale -> listOf("Up to ₹5 lakh" to (null to 500_000.0), "₹5 - 15 lakh" to (500_000.0 to 1_500_000.0), "₹15 - 40 lakh" to (1_500_000.0 to 4_000_000.0), "₹40 lakh+" to (4_000_000.0 to null))
    kind == "item" -> listOf("Up to ₹5,000" to (null to 5_000.0), "₹5,000 - 20,000" to (5_000.0 to 20_000.0), "₹20,000 - 50,000" to (20_000.0 to 50_000.0), "₹50,000+" to (50_000.0 to null))
    else -> listOf("Up to ₹3,000" to (null to 3_000.0), "₹3,000 - 6,000" to (3_000.0 to 6_000.0), "₹6,000 - 10,000" to (6_000.0 to 10_000.0), "₹10,000+" to (10_000.0 to null))
}

/** Only short pick-one questions make good filters (BHK, furnishing, shift). Free text, numbers and the employer name do not. */
internal fun filterableFields(fields: List<MarketRepository.MarketField>): List<MarketRepository.MarketField> =
    fields.filter { (it.type == "select" && it.options.size in 2..10) || it.type == "yesno" }
        .filterNot { it.key == "employer_name" }

internal val SELLER_TYPES = listOf("owner" to "Owner", "broker" to "Broker", "employer" to "Employer", "individual" to "Person")
internal val DISTANCES = listOf(1.0, 3.0, 5.0, 10.0, 25.0)
internal val SORTS = listOf("auto" to "Best match", "newest" to "Newest", "price_low" to "Lowest price", "price_high" to "Highest price")

/** "Filters" pill with the number of active filters. */
@Composable
internal fun FilterPill(count: Int, onClick: () -> Unit) {
    MkPill(if (count > 0) "Filters · $count" else "Filters", count > 0, onClick, icon = Icons.Outlined.Tune)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FilterSheet(
    start: MarketFilter,
    /** The main category the person tapped (Property, Jobs...), and its sub types. */
    parent: MarketCategory?,
    subTypes: List<MarketCategory>,
    /** The sub type picked in the sheet (null = all of the main category). */
    startSubType: String?,
    haveLocation: Boolean,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    onDismiss: () -> Unit,
    onApply: (MarketFilter, String?) -> Unit,
) {
    var f by remember { mutableStateOf(start) }
    var sub by remember { mutableStateOf(startSubType) }
    var minText by remember { mutableStateOf(start.minPrice?.toLong()?.toString().orEmpty()) }
    var maxText by remember { mutableStateOf(start.maxPrice?.toLong()?.toString().orEmpty()) }
    var fields by remember { mutableStateOf<List<MarketRepository.MarketField>>(emptyList()) }
    LaunchedEffect(sub) {
        fields = emptyList()
        sub?.let { id -> MarketRepository.fields(id).onSuccess { fields = filterableFields(it) } }
    }
    val kind = parent?.kind
    val subCat = subTypes.firstOrNull { it.id == sub }
    val isSale = subCat != null && Regex("""\b(sale|plots?|land)\b""", RegexOption.IGNORE_CASE).containsMatchIn(subCat.name)
    val hasPosterField = fields.any { it.key == "poster_type" }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Mk.Surface, shape = MkShape.Sheet) {
        Column(Modifier.fillMaxWidth().heightIn(max = 640.dp)) {
            Row(Modifier.padding(horizontal = MkGutter), verticalAlignment = Alignment.CenterVertically) {
                Text("Filters", style = MkType.H1, color = Mk.Ink, modifier = Modifier.weight(1f))
                MkTextButton("Clear all", {
                    f = MarketFilter(); sub = null; minText = ""; maxText = ""
                })
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = MkGutter, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                if (subTypes.isNotEmpty()) FilterGroup("Type") {
                    MkPill("All", sub == null, { sub = null; f = f.copy(attrs = emptyMap()) })
                    subTypes.forEach { c -> MkPill(c.name, sub == c.id, { sub = c.id; f = f.copy(attrs = emptyMap()) }) }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (kind == "job") "Salary" else if (kind == "property" && !isSale) "Rent" else "Price", style = MkType.Title, color = Mk.Ink)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        pricePresets(kind, isSale).forEach { (label, range) ->
                            val on = f.minPrice == range.first && f.maxPrice == range.second
                            MkPill(label, on, {
                                f = if (on) f.copy(minPrice = null, maxPrice = null) else f.copy(minPrice = range.first, maxPrice = range.second)
                                minText = f.minPrice?.toLong()?.toString().orEmpty(); maxText = f.maxPrice?.toLong()?.toString().orEmpty()
                            })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MkField(minText, { t -> minText = t.filter(Char::isDigit).take(9); f = f.copy(minPrice = minText.toDoubleOrNull()) }, "Min", Modifier.weight(1f), number = true, prefix = "₹ ")
                        MkField(maxText, { t -> maxText = t.filter(Char::isDigit).take(9); f = f.copy(maxPrice = maxText.toDoubleOrNull()) }, "Max", Modifier.weight(1f), number = true, prefix = "₹ ")
                    }
                }

                fields.forEach { field ->
                    val options = if (field.type == "yesno") listOf("Yes", "No") else field.options
                    val picked = f.attrs[field.key].orEmpty()
                    FilterGroup(if (field.key == "poster_type") "Posted by" else field.label) {
                        options.forEach { o ->
                            MkPill(o, o in picked, {
                                val next = if (o in picked) picked - o else picked + o
                                f = f.copy(attrs = f.attrs + (field.key to next))
                            })
                        }
                    }
                }

                if (kind != "job" && !hasPosterField) FilterGroup("Posted by") {
                    SELLER_TYPES.filter { it.first != "employer" }.forEach { (k, label) ->
                        MkPill(label, f.sellerType == k, { f = f.copy(sellerType = if (f.sellerType == k) null else k) })
                    }
                }

                FilterGroup(if (haveLocation) "Distance" else "Distance (turn on location to use it)") {
                    DISTANCES.forEach { km ->
                        MkPill(if (km >= 25.0) "Whole city" else "Within ${km.toInt()} km", f.radiusKm == km, { f = f.copy(radiusKm = km) })
                    }
                }

                FilterGroup("Sort by") {
                    SORTS.forEach { (k, label) -> MkPill(label, f.sort == k, { f = f.copy(sort = k) }) }
                }
            }
            MkDivider()
            Row(Modifier.padding(MkGutter).navigationBarsPadding(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MkSecondaryButton("Cancel", onDismiss, Modifier.weight(1f))
                MkPrimaryButton("Show posts", { onApply(f, sub) }, Modifier.weight(1.6f))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGroup(title: String, chips: @Composable FlowRowScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MkType.Title, color = Mk.Ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = chips)
    }
}

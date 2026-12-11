package com.fitvault.app.ui.screens.studio

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.PackingPlanEntity
import com.fitvault.app.domain.model.TripBuySuggestion
import com.fitvault.app.domain.model.TripDayPlan
import com.fitvault.app.ui.components.BrutalButton
import com.fitvault.app.ui.components.BrutalCard
import com.fitvault.app.ui.components.BrutalEmptyState
import com.fitvault.app.ui.components.BrutalLoadingCard
import com.fitvault.app.ui.components.BrutalStatusBadge
import com.fitvault.app.ui.components.BrutalTagChip
import com.fitvault.app.ui.components.BrutalTextField
import com.fitvault.app.ui.components.BrutalTopBar
import com.fitvault.app.ui.theme.BrutalColors
import com.fitvault.app.util.StoreLinkHelper
import java.io.File

private val TRIP_OCCASIONS = listOf(
    "Sightseeing",
    "Casual Dinner",
    "College Trip",
    "Beach",
    "Nightlife / Party",
    "Business / Formal",
    "Outdoor / Hike"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripPackingScreen(
    viewModel: TripPackingViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val data by viewModel.data.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Packing & Schedule, 1 = Buy Suggestions

    val allSuggestions = remember(data.plans) {
        data.plans.map { plan -> plan to viewModel.decodeBuySuggestions(plan.buySuggestionsJson) }
            .filter { it.second.isNotEmpty() }
    }
    val totalSuggestionCount = allSuggestions.sumOf { it.second.size }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrutalColors.Cream)
    ) {
        BrutalTopBar(
            title = "TRIP PACKER",
            subtitle = "Capsule List + Weather Buy Suggestions",
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BrutalColors.Black)
                }
            }
        )

        // Top 2-Tab Switcher inside Trip Planner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BrutalColors.Cream)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BrutalTagChip(
                label = "Packing & Days",
                selected = selectedTab == 0,
                selectedColor = BrutalColors.Lime,
                onClick = { selectedTab = 0 },
                modifier = Modifier.weight(1f)
            )
            BrutalTagChip(
                label = if (totalSuggestionCount > 0) "Buy Suggestions ($totalSuggestionCount)" else "Buy Suggestions",
                selected = selectedTab == 1,
                selectedColor = BrutalColors.Yellow,
                onClick = { selectedTab = 1 },
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.error != null) {
                item {
                    BrutalCard(containerColor = BrutalColors.Coral) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                state.error.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = viewModel::dismissError) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = BrutalColors.Black)
                            }
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                item {
                    BrutalCard(containerColor = BrutalColors.White) {
                        BrutalTextField(
                            value = state.destination,
                            onValueChange = viewModel::updateDestination,
                            label = "Destination City",
                            placeholder = "e.g., Goa, Manali, Mumbai, London"
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("TRIP DURATION", style = MaterialTheme.typography.labelMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(BrutalColors.SoftGrey, RoundedCornerShape(4.dp))
                                        .border(2.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                                        .clickable { viewModel.updateDays(state.days - 1) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Less", tint = BrutalColors.Black)
                                }
                                Text(
                                    text = "${state.days} DAYS",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(BrutalColors.Lime, RoundedCornerShape(4.dp))
                                        .border(2.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                                        .clickable { viewModel.updateDays(state.days + 1) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "More", tint = BrutalColors.Black)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        BrutalTextField(
                            value = state.weatherOverride,
                            onValueChange = viewModel::updateWeatherOverride,
                            label = "Weather Override (Leave blank to auto-fetch Open-Meteo)",
                            placeholder = "Auto-fetch forecast for destination"
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Text("TRIP OCCASIONS", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TRIP_OCCASIONS.forEach { occ ->
                                BrutalTagChip(
                                    label = occ,
                                    selected = state.selectedOccasions.contains(occ),
                                    selectedColor = BrutalColors.Yellow,
                                    onClick = { viewModel.toggleOccasion(occ) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        if (state.isGenerating) {
                            BrutalLoadingCard(
                                title = "Building Capsule & Buy Suggestions...",
                                subtitle = "Fetching destination weather, packing capsule & weather gear to buy",
                                accentColor = BrutalColors.Lime
                            )
                        } else {
                            BrutalButton(
                                text = "Build Capsule + Buy Suggestions",
                                icon = Icons.Default.Luggage,
                                containerColor = BrutalColors.Lime,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = viewModel::generatePlan
                            )
                        }
                    }
                }

                if (data.plans.isEmpty() && !state.isGenerating) {
                    item {
                        BrutalEmptyState(
                            title = "Pack Smarter, Carry Less",
                            body = "Enter your destination and trip length above. FitVault fetches local destination weather, picks the smallest capsule from your closet, and fills the Buy Suggestions tab with missing weather gear.",
                            accentColor = BrutalColors.Yellow
                        )
                    }
                } else {
                    items(data.plans, key = { it.id }) { plan ->
                        val buyCount = viewModel.decodeBuySuggestions(plan.buySuggestionsJson).size
                        PackingPlanCard(
                            plan = plan,
                            itemsById = data.itemsById,
                            schedule = viewModel.decodeSchedule(plan.dayScheduleJson),
                            buySuggestionsCount = buyCount,
                            onOpenBuySuggestions = { selectedTab = 1 },
                            onTogglePacked = { itemId -> viewModel.togglePackedItem(plan.id, itemId) },
                            onMarkClean = { itemId -> viewModel.markItemClean(itemId) },
                            onDelete = { viewModel.deletePlan(plan.id) }
                        )
                    }
                }
            } else {
                // Buy Suggestions Tab
                if (allSuggestions.isEmpty()) {
                    item {
                        BrutalEmptyState(
                            title = "No Trip Buy Suggestions Yet",
                            body = "Generate a trip capsule in the Packing & Days tab first. FitVault will suggest missing weather-specific clothes & accessories to buy for that trip.",
                            actionText = "Go to Packing & Days",
                            onAction = { selectedTab = 0 },
                            accentColor = BrutalColors.Yellow
                        )
                    }
                } else {
                    items(allSuggestions, key = { it.first.id }) { (plan, suggestions) ->
                        TripBuySuggestionsCard(
                            plan = plan,
                            suggestions = suggestions,
                            preferredStores = data.preferredStores,
                            onOpenStore = { store, query ->
                                StoreLinkHelper.openStoreSearch(
                                    context = context,
                                    storeName = store,
                                    searchQuery = query,
                                    styleGender = data.styleGender
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PackingPlanCard(
    plan: PackingPlanEntity,
    itemsById: Map<String, ClothingItemEntity>,
    schedule: List<TripDayPlan>,
    buySuggestionsCount: Int,
    onOpenBuySuggestions: () -> Unit,
    onTogglePacked: (String) -> Unit,
    onMarkClean: (String) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val packedCount = plan.checkedItemIds.count { plan.packingItemIds.contains(it) }
    var copiedChecklist by remember(plan.id) { mutableStateOf(false) }

    BrutalCard(containerColor = BrutalColors.White) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${plan.destination.uppercase()} (${plan.days} DAYS)",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = plan.weatherSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrutalColors.MutedText
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete plan", tint = BrutalColors.Black)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BrutalStatusBadge(
                text = "PACKED $packedCount / ${plan.packingItemIds.size} ITEMS",
                backgroundColor = if (packedCount == plan.packingItemIds.size && plan.packingItemIds.isNotEmpty()) {
                    BrutalColors.Lime
                } else {
                    BrutalColors.Yellow
                }
            )
            BrutalButton(
                text = if (copiedChecklist) "Copied ✓" else "Copy List",
                icon = Icons.Default.ContentCopy,
                compact = true,
                containerColor = if (copiedChecklist) BrutalColors.Lime else BrutalColors.White,
                onClick = {
                    val sb = StringBuilder()
                    sb.appendLine("FITVAULT PACKING LIST — ${plan.destination} (${plan.days} Days)")
                    if (plan.weatherSummary.isNotBlank()) sb.appendLine("Weather: ${plan.weatherSummary}")
                    sb.appendLine()
                    plan.packingItemIds.forEach { id ->
                        val item = itemsById[id]
                        val mark = if (plan.checkedItemIds.contains(id)) "[x]" else "[ ]"
                        val prep = if (item != null && item.availabilityStatus != "CLEAN") {
                            " [${item.availabilityStatus.replace('_', ' ')}]"
                        } else ""
                        sb.appendLine("$mark ${item?.name ?: "Wardrobe Item"}$prep")
                    }
                    if (schedule.isNotEmpty()) {
                        sb.appendLine()
                        sb.appendLine("DAY-BY-DAY PLAN:")
                        schedule.forEach { day ->
                            val names = day.itemIds.mapNotNull { itemsById[it]?.name }
                            sb.appendLine("Day ${day.dayNumber} (${day.occasion}): ${day.outfitTitle} -> ${names.joinToString(" + ")}")
                        }
                    }
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("FitVault Packing Checklist", sb.toString().trim()))
                    copiedChecklist = true
                }
            )
            if (buySuggestionsCount > 0) {
                BrutalButton(
                    text = "See $buySuggestionsCount To Buy →",
                    compact = true,
                    containerColor = BrutalColors.Lilac,
                    onClick = onOpenBuySuggestions
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("PACKING CHECKLIST", style = MaterialTheme.typography.labelMedium)
        Spacer(modifier = Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            plan.packingItemIds.forEach { itemId ->
                val item = itemsById[itemId]
                val checked = plan.checkedItemIds.contains(itemId)
                val needsPrep = item != null && item.availabilityStatus != "CLEAN"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (checked) BrutalColors.Lime else BrutalColors.Cream,
                            RoundedCornerShape(4.dp)
                        )
                        .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                        .clickable { onTogglePacked(itemId) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onTogglePacked(itemId) }
                    )
                    if (item != null) {
                        val path = listOf(item.cutoutImagePath, item.originalImagePath)
                            .firstOrNull { File(it).exists() }
                        if (path != null) {
                            AsyncImage(
                                model = File(path),
                                contentDescription = item.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item?.name ?: "Wardrobe Item", style = MaterialTheme.typography.titleSmall)
                        if (item != null) {
                            Text(
                                "${item.category} • ${item.primaryColor}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BrutalColors.MutedText
                            )
                        }
                        if (needsPrep && item != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                BrutalStatusBadge(
                                    text = if (item.availabilityStatus == "IN_LAUNDRY") {
                                        "WASH FIRST"
                                    } else if (item.availabilityStatus == "NEEDS_IRONING") {
                                        "IRON FIRST"
                                    } else {
                                        item.availabilityStatus.replace('_', ' ')
                                    },
                                    backgroundColor = if (item.availabilityStatus == "IN_LAUNDRY") {
                                        BrutalColors.Coral
                                    } else {
                                        BrutalColors.Yellow
                                    }
                                )
                                BrutalTagChip(
                                    label = "Mark Clean ✓",
                                    selected = false,
                                    onClick = { onMarkClean(itemId) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (schedule.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text("DAY-BY-DAY OUTFIT SCHEDULE", style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                schedule.forEach { day ->
                    val names = day.itemIds.mapNotNull { itemsById[it]?.name }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BrutalColors.SoftGrey, RoundedCornerShape(4.dp))
                            .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                            .padding(8.dp)
                    ) {
                        Column {
                            Text(
                                text = "DAY ${day.dayNumber}: ${day.outfitTitle.uppercase()} (${day.occasion})",
                                style = MaterialTheme.typography.titleSmall
                            )
                            if (names.isNotEmpty()) {
                                Text(names.joinToString(" + "), style = MaterialTheme.typography.bodyMedium)
                            }
                            if (day.stylingTip.isNotBlank()) {
                                Text(
                                    day.stylingTip,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BrutalColors.MutedText
                                )
                            }
                        }
                    }
                }
            }
        }

        if (plan.packingTips.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text("CAPSULE TIP", style = MaterialTheme.typography.labelMedium)
            Text(plan.packingTips, style = MaterialTheme.typography.bodyMedium, color = BrutalColors.MutedText)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TripBuySuggestionsCard(
    plan: PackingPlanEntity,
    suggestions: List<TripBuySuggestion>,
    preferredStores: List<String>,
    onOpenStore: (String, String) -> Unit
) {
    BrutalCard(containerColor = BrutalColors.White) {
        Text(
            text = "${plan.destination.uppercase()} • WEATHER SHOPPING",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = plan.weatherSummary,
            style = MaterialTheme.typography.bodyMedium,
            color = BrutalColors.MutedText
        )
        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            suggestions.forEachIndexed { idx, item ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BrutalColors.Cream, RoundedCornerShape(6.dp))
                        .border(2.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
                        .padding(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BrutalStatusBadge("#${idx + 1} ${item.category}", BrutalColors.Yellow)
                            if (item.estimatedPriceRange.isNotBlank()) {
                                BrutalStatusBadge(item.estimatedPriceRange, BrutalColors.Lilac)
                            }
                        }
                        Text(item.itemTitle.uppercase(), style = MaterialTheme.typography.titleMedium)
                        Text(item.whyNeededForWeather, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "FIT & COLOR: ${item.colorAndFitAdvice}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BrutalColors.MutedText
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            preferredStores.forEach { store ->
                                BrutalButton(
                                    text = store,
                                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                                    compact = true,
                                    containerColor = BrutalColors.Blue,
                                    contentColor = BrutalColors.White,
                                    onClick = { onOpenStore(store, item.searchQuery) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

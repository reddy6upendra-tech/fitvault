package com.fitvault.app.ui.screens.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalLaundryService
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.fitvault.app.AppConfig
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.pro.ProManager
import com.fitvault.app.ui.components.BrutalButton
import com.fitvault.app.ui.components.BrutalCard
import com.fitvault.app.ui.components.BrutalSectionHeader
import com.fitvault.app.ui.components.BrutalStatusBadge
import com.fitvault.app.ui.components.BrutalTagChip
import com.fitvault.app.ui.components.BrutalTextField
import com.fitvault.app.ui.components.BrutalTopBar
import com.fitvault.app.ui.components.CrinkleProSheet
import com.fitvault.app.ui.components.LookbookMagazineSpreadCard
import com.fitvault.app.ui.theme.BrutalColors
import com.fitvault.app.util.DateUtils
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

@Composable
fun CalendarLogScreen(
    viewModel: CalendarLogViewModel,
    proManager: ProManager
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val pendingLaundry by viewModel.pendingLaundryBanner.collectAsStateWithLifecycle()
    val proState by proManager.proState.collectAsStateWithLifecycle()
    val weeklyPlan by viewModel.weeklyPlan.collectAsStateWithLifecycle()
    val isGeneratingWeek by viewModel.isGeneratingWeek.collectAsStateWithLifecycle()
    var showLogDialog by remember { mutableStateOf(false) }
    var activeSubTab by remember { mutableStateOf("DAILY") } // DAILY, WEEKLY, INSIGHTS
    var showProSheet by remember { mutableStateOf(false) }
    var proHighlight by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrutalColors.Cream)
    ) {
        BrutalTopBar(
            title = "WEAR LOG",
            subtitle = "Daily Outfit Calendar",
            actions = {
                BrutalButton(
                    text = "Log Day",
                    icon = Icons.Default.Add,
                    compact = true,
                    containerColor = BrutalColors.Lime,
                    onClick = { showLogDialog = true }
                )
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "DAILY" to "Daily Log",
                        "WEEKLY" to "Weekly Plan ★",
                        "INSIGHTS" to "Insights ★"
                    ).forEach { (key, label) ->
                        BrutalTagChip(
                            label = label,
                            selected = activeSubTab == key,
                            selectedColor = BrutalColors.Yellow,
                            onClick = { activeSubTab = key }
                        )
                    }
                }
            }

            if (activeSubTab == "WEEKLY") {
                item {
                    val days = (0..6).map { offset ->
                        val date = LocalDate.now().plusDays(offset.toLong())
                        val dayName = date.dayOfWeek.getDisplayName(TextStyle.SHORT, java.util.Locale.getDefault()).uppercase()
                        Triple(date.toEpochDay(), dayName, date)
                    }
                    val outfits = data.outfitsById.values.toList()
                    val effectivePlan = if (weeklyPlan.isNotEmpty()) {
                        weeklyPlan
                    } else {
                        days.mapIndexed { idx, (epochDay, dayName, date) ->
                            com.fitvault.app.ui.screens.calendar.PlannedDayFit(
                                epochDay = epochDay,
                                dayLabel = dayName,
                                dayOfMonth = date.dayOfMonth,
                                monthValue = date.monthValue,
                                outfit = outfits.getOrNull(idx % outfits.size.coerceAtLeast(1))
                            )
                        }
                    }
                    BrutalCard(containerColor = BrutalColors.White) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("WEEKLY OUTFIT PLANNER", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "7-day cooldown-aware rotation from your clean wardrobe.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrutalColors.MutedText
                                )
                            }
                            BrutalStatusBadge(
                                text = if (proState.isPro) "PRO" else "PREVIEW",
                                backgroundColor = if (proState.isPro) BrutalColors.Lime else BrutalColors.Yellow
                            )
                        }
                        if (proState.isPro) {
                            Spacer(modifier = Modifier.height(10.dp))
                            BrutalButton(
                                text = if (isGeneratingWeek) "Generating Week..." else "Generate Fresh 7-Day Rotation",
                                compact = true,
                                enabled = !isGeneratingWeek,
                                containerColor = BrutalColors.Lime,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { viewModel.generateWeeklyPlan() }
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        val visibleDays = if (proState.isPro) effectivePlan else effectivePlan.take(2)
                        visibleDays.forEach { dayFit ->
                            val planned = dayFit.outfit
                            val plannedNames = planned?.itemIds?.mapNotNull { data.itemsById[it]?.name }?.joinToString(" · ")
                                ?: "Tap Generate Fresh 7-Day Rotation above"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BrutalColors.Cream)
                                    .border(1.dp, BrutalColors.Hairline, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${dayFit.dayLabel} • ${dayFit.dayOfMonth}/${dayFit.monthValue}", style = MaterialTheme.typography.labelLarge)
                                    Text(plannedNames, style = MaterialTheme.typography.bodySmall, color = BrutalColors.MutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (planned != null && proState.isPro) {
                                    Box(modifier = Modifier.clickable { viewModel.logPlannedDay(dayFit) }) {
                                        BrutalStatusBadge(
                                            text = "LOG",
                                            backgroundColor = BrutalColors.Lime
                                        )
                                    }
                                }
                            }
                        }
                        if (!proState.isPro) {
                            Spacer(modifier = Modifier.height(10.dp))
                            BrutalButton(
                                text = "Unlock Full 7-Day Planner (Pro)",
                                containerColor = BrutalColors.Lime,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    proHighlight = "Plan all 7 days ahead without repeating tops with Crinkle Pro!"
                                    showProSheet = true
                                }
                            )
                        }
                    }
                }
            } else if (activeSubTab == "INSIGHTS") {
                item {
                    val total = data.allItems.size
                    val clean = data.allItems.count { it.availabilityStatus == "CLEAN" }
                    val topWorn = data.allItems.sortedByDescending { it.wearCount }.take(4)
                    val unwornDeadweight = data.allItems.filter { it.wearCount == 0 }.take(5)
                    BrutalCard(containerColor = BrutalColors.White) {
                        Text("WEAR ANALYTICS & DEADWEIGHT", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Closet Utilization: $clean/$total clean • ${data.allItems.sumOf { it.wearCount }} total wears logged",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BrutalColors.MutedText
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (proState.isPro) {
                            Text("MOST-WORN HEROES", style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.height(4.dp))
                            topWorn.forEach { item ->
                                Text("• ${item.name} (${item.wearCount}x)", style = MaterialTheme.typography.bodySmall)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("UNWORN / DEADWEIGHT (${unwornDeadweight.size})", style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.height(4.dp))
                            unwornDeadweight.forEach { item ->
                                Text("• ${item.name} — 0x worn (try pairing it this week)", style = MaterialTheme.typography.bodySmall, color = BrutalColors.MutedText)
                            }
                        } else {
                            BrutalCard(containerColor = BrutalColors.Yellow) {
                                Text(
                                    "${unwornDeadweight.size} pieces in your closet have 0 wears.",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    "Upgrade to Crinkle Pro to see your Most-Worn Heroes & Deadweight breakdown.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrutalColors.MutedText
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            BrutalButton(
                                text = "Unlock Wear Insights (Pro)",
                                containerColor = BrutalColors.Lime,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    proHighlight = "Unlock Wear Analytics & Deadweight Detector with Crinkle Pro!"
                                    showProSheet = true
                                }
                            )
                        }
                    }
                }
            }

            if (activeSubTab == "DAILY") {
            if (pendingLaundry != null) {
                item {
                    BrutalCard(containerColor = BrutalColors.Yellow) {
                        Text(pendingLaundry!!.message, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BrutalButton(
                                text = "Move Top to Laundry",
                                icon = Icons.Default.LocalLaundryService,
                                compact = true,
                                containerColor = BrutalColors.Coral,
                                onClick = viewModel::movePendingLaundryItems
                            )
                            BrutalButton(
                                text = "Keep Clean",
                                compact = true,
                                containerColor = BrutalColors.White,
                                onClick = viewModel::dismissPendingLaundry
                            )
                        }
                    }
                }
            }

            if (statusMsg != null) {
                item {
                    BrutalCard(containerColor = BrutalColors.Lime) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(statusMsg.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                            BrutalButton(
                                text = "OK",
                                compact = true,
                                containerColor = BrutalColors.White,
                                onClick = viewModel::clearStatusMessage
                            )
                        }
                    }
                }
            }

            // Monthly Grid
            item {
                MonthlyCalendarCard(
                    month = data.selectedMonth,
                    selectedEpochDay = data.selectedEpochDay,
                    loggedDays = data.logsByDay.keys,
                    onPrevMonth = viewModel::previousMonth,
                    onNextMonth = viewModel::nextMonth,
                    onSelectDay = viewModel::selectDay
                )
            }

            // Selected Date Panel
            item {
                BrutalSectionHeader(
                    title = DateUtils.formatEpochDay(data.selectedEpochDay),
                    trailing = {
                        BrutalButton(
                            text = "+ Log",
                            compact = true,
                            containerColor = BrutalColors.Yellow,
                            onClick = { showLogDialog = true }
                        )
                    }
                )
            }

            if (data.selectedDayLogs.isEmpty()) {
                item {
                    BrutalCard(containerColor = BrutalColors.White) {
                        Text(
                            "No outfit logged for this date yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BrutalColors.MutedText
                        )
                    }
                }
            } else {
                items(data.selectedDayLogs.size) { index ->
                    val log = data.selectedDayLogs[index]
                    val wornItems = log.itemIds.mapNotNull { data.itemsById[it] }
                    val linkedOutfit = log.outfitId?.let { data.outfitsById[it] }

                    BrutalCard(containerColor = BrutalColors.White) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = (log.notes ?: log.occasion).uppercase(),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = listOfNotNull(log.occasion, log.weatherSummary).joinToString(" • "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BrutalColors.MutedText
                                )
                            }
                            IconButton(onClick = { viewModel.deleteLog(log.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete log", tint = BrutalColors.Black)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        val tryOnPath = (log.tryOnImagePath ?: linkedOutfit?.tryOnImagePath)
                            ?.takeIf { File(it).exists() }
                        if (tryOnPath != null) {
                            AsyncImage(
                                model = File(tryOnPath),
                                contentDescription = "Logged Try-On",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(2.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        if (wornItems.isNotEmpty()) {
                            LookbookMagazineSpreadCard(
                                items = wornItems,
                                title = log.notes ?: log.occasion,
                                occasion = log.occasion,
                                subtitle = log.weatherSummary,
                                wornBadge = "WORN • LOGGED"
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            BrutalButton(
                                text = "Mark Worn Items Laundry",
                                icon = Icons.Default.LocalLaundryService,
                                compact = true,
                                containerColor = BrutalColors.Coral,
                                onClick = { viewModel.markItemsLaundry(wornItems.map { it.id }) }
                            )
                        }
                    }
                }
            }
            }
        }
    }

    if (showProSheet) {
        CrinkleProSheet(
            proManager = proManager,
            featureHighlight = proHighlight,
            onDismiss = { showProSheet = false }
        )
    }

    if (showLogDialog) {
        LogWearDialog(
            allItems = data.allItems,
            onDismiss = { showLogDialog = false },
            onSave = { selectedIds, occasion ->
                showLogDialog = false
                viewModel.logCustomWear(selectedIds, occasion)
            }
        )
    }
}

@Composable
private fun MonthlyCalendarCard(
    month: YearMonth,
    selectedEpochDay: Long,
    loggedDays: Set<Long>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (Long) -> Unit
) {
    val today = DateUtils.todayEpochDay()
    val firstDay = month.atDay(1)
    val leadingBlanks = (firstDay.dayOfWeek.value - 1) // Mon=0..Sun=6
    val totalDays = month.lengthOfMonth()

    BrutalCard(containerColor = BrutalColors.White) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onPrevMonth) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev", tint = BrutalColors.Black)
            }
            Text(
                text = DateUtils.formatMonthYear(firstDay),
                style = MaterialTheme.typography.titleMedium
            )
            IconButton(onClick = onNextMonth) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next", tint = BrutalColors.Black)
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(d, style = MaterialTheme.typography.labelSmall, color = BrutalColors.MutedText)
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))

        val totalCells = leadingBlanks + totalDays
        val rows = (totalCells + 6) / 7
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (c in 0 until 7) {
                        val cellIdx = r * 7 + c
                        val dayNum = cellIdx - leadingBlanks + 1
                        if (dayNum < 1 || dayNum > totalDays) {
                            Spacer(modifier = Modifier.weight(1f))
                        } else {
                            val date = month.atDay(dayNum)
                            val epoch = date.toEpochDay()
                            val isSelected = epoch == selectedEpochDay
                            val isToday = epoch == today
                            val hasLog = loggedDays.contains(epoch)
                            val bg = when {
                                isSelected -> BrutalColors.Lime
                                hasLog -> BrutalColors.Yellow
                                else -> BrutalColors.Cream
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(bg, RoundedCornerShape(4.dp))
                                    .border(
                                        width = if (isSelected || isToday) 2.dp else 1.dp,
                                        color = BrutalColors.Black,
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    .clickable { onSelectDay(epoch) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$dayNum",
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected || isToday) FontWeight.Black else FontWeight.Bold,
                                        color = BrutalColors.Black
                                    )
                                    if (hasLog) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .background(BrutalColors.Black, CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogWearDialog(
    allItems: List<ClothingItemEntity>,
    onDismiss: () -> Unit,
    onSave: (List<String>, String) -> Unit
) {
    val selectedIds = remember { mutableStateListOf<String>() }
    var occasion by remember { mutableStateOf(AppConfig.OCCASIONS.first()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }

    val categories = remember { listOf("ALL") + AppConfig.CLOTHING_CATEGORIES }
    val filteredItems = remember(allItems, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        allItems.filter { item ->
            val catOk = selectedCategory == "ALL" || item.category == selectedCategory
            val queryOk = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.subCategory.lowercase().contains(q) ||
                item.primaryColor.lowercase().contains(q)
            catOk && queryOk
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BrutalColors.Cream,
        title = { Text("LOG WORN OUTFIT", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("OCCASION", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppConfig.OCCASIONS.forEach { occ ->
                        BrutalTagChip(
                            label = occ,
                            selected = occasion == occ,
                            selectedColor = BrutalColors.Yellow,
                            onClick = { occasion = occ }
                        )
                    }
                }

                BrutalTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search garment name or color..."
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        BrutalTagChip(
                            label = cat,
                            selected = selectedCategory == cat,
                            selectedColor = BrutalColors.Lime,
                            onClick = { selectedCategory = cat }
                        )
                    }
                }

                Text("SELECT CLOTHES (${selectedIds.size})", style = MaterialTheme.typography.labelMedium)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 230.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (filteredItems.isEmpty()) {
                        item {
                            Text(
                                text = "No matching garments.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BrutalColors.MutedText,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    } else {
                        items(filteredItems, key = { it.id }) { item ->
                            val checked = selectedIds.contains(item.id)
                            val thumbPath = listOf(item.cutoutImagePath, item.originalImagePath)
                                .firstOrNull { File(it).exists() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (checked) BrutalColors.Yellow else BrutalColors.White,
                                        RoundedCornerShape(4.dp)
                                    )
                                    .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                                    .clickable {
                                        if (checked) selectedIds.remove(item.id) else selectedIds.add(item.id)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (checked) selectedIds.remove(item.id) else selectedIds.add(item.id)
                                    }
                                )
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(BrutalColors.Cream, RoundedCornerShape(4.dp))
                                        .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(4.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (thumbPath != null) {
                                        AsyncImage(
                                            model = File(thumbPath),
                                            contentDescription = item.name,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(2.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.category} • ${item.primaryColor}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = BrutalColors.MutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.availabilityStatus != "CLEAN") {
                                        Text(
                                            text = item.availabilityStatus.replace('_', ' '),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BrutalColors.Coral
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            BrutalButton(
                text = "Save Log",
                compact = true,
                enabled = selectedIds.isNotEmpty(),
                containerColor = BrutalColors.Lime,
                onClick = { onSave(selectedIds.toList(), occasion) }
            )
        },
        dismissButton = {
            BrutalButton(
                text = "Cancel",
                compact = true,
                containerColor = BrutalColors.White,
                onClick = onDismiss
            )
        }
    )
}

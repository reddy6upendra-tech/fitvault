package com.fitvault.app.ui.screens.studio

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitvault.app.AppConfig
import com.fitvault.app.BuildConfig
import com.fitvault.app.data.local.db.FitVaultDatabase
import com.fitvault.app.data.local.storage.ImageStorageManager
import com.fitvault.app.data.pro.ProManager
import com.fitvault.app.data.repository.ClosetRepository
import com.fitvault.app.ui.components.BrutalAppUpdateDialog
import com.fitvault.app.ui.components.BrutalButton
import com.fitvault.app.ui.components.BrutalCard
import com.fitvault.app.ui.components.BrutalStatusBadge
import com.fitvault.app.ui.components.BrutalTagChip
import com.fitvault.app.ui.components.BrutalTextField
import com.fitvault.app.ui.components.BrutalTopBar
import com.fitvault.app.ui.components.CrinkleProSheet
import com.fitvault.app.ui.theme.BrutalColors
import com.fitvault.app.util.PermissionHelper
import com.fitvault.app.util.WardrobeBackupHelper
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import android.widget.Toast
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    proManager: ProManager,
    closetRepository: ClosetRepository,
    imageStorage: ImageStorageManager,
    database: FitVaultDatabase,
    onOpenGuide: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val rules by viewModel.cooldownRules.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val proState by proManager.proState.collectAsStateWithLifecycle()
    var showProSheet by remember { mutableStateOf(false) }

    val restoreZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val bundle = WardrobeBackupHelper.restoreFullFromZip(
                        context = context,
                        zipUri = uri,
                        cutoutsDir = imageStorage.wardrobeDir,
                        originalsDir = imageStorage.wardrobeDir,
                        profileDir = imageStorage.profileDir,
                        tryOnDir = imageStorage.tryOnCacheDir
                    )
                    if (bundle.items.isNotEmpty()) {
                        closetRepository.upsertItems(bundle.items)
                    }
                    bundle.profile?.let { database.userProfileDao().upsert(it) }
                    if (bundle.outfits.isNotEmpty()) {
                        database.outfitDao().upsertAll(bundle.outfits)
                    }
                    bundle.wearLogs.forEach { database.wearLogDao().upsert(it) }
                    if (bundle.cooldownRules.isNotEmpty()) {
                        database.cooldownRuleDao().upsertAll(bundle.cooldownRules)
                    }
                    bundle.items.size
                }.onSuccess { count ->
                    Toast.makeText(context, "Restored $count garments & style data from backup!", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, "Restore failed: ${err.message ?: "Invalid backup"}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.updateNotificationSettings(true, profile.notificationHour, profile.notificationMinute)
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.any { it }) {
            viewModel.setPreferGpsForWeather(true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrutalColors.Cream)
    ) {
        BrutalTopBar(
            title = "SETTINGS & RULES",
            subtitle = "Cooldowns, Weather Location & Morning Alerts",
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BrutalColors.Black)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.statusMessage != null) {
                item {
                    BrutalCard(containerColor = BrutalColors.Lime) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(state.statusMessage.orEmpty(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = viewModel::clearStatusMessage) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = BrutalColors.Black)
                            }
                        }
                    }
                }
            }

            // Appearance & Theme Mode
            item {
                BrutalCard(containerColor = BrutalColors.White) {
                    Text("APPEARANCE & THEME", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Switch between Warm Linen Light and Dark Luxury Obsidian.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrutalColors.MutedText
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "light" to "Light Editorial",
                            "dark" to "Dark Luxury",
                            "system" to "System"
                        ).forEach { (mode, label) ->
                            BrutalTagChip(
                                label = label,
                                selected = state.themeMode == mode,
                                selectedColor = BrutalColors.Yellow,
                                onClick = { viewModel.setThemeMode(mode) }
                            )
                        }
                    }
                }
            }

            // Cooldown Rules Editor
            item {
                BrutalCard(containerColor = BrutalColors.White) {
                    Text("ANTI-REPEAT COOLDOWN RULES", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Minimum days before suggesting an item or exact combo again.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrutalColors.MutedText
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val categoryOrder = listOf("TOP", "BOTTOM", "OUTERWEAR", "FOOTWEAR", "FULL_BODY", "ETHNIC", "ACCESSORY")
                        val sortedRules = remember(rules) {
                            rules.sortedWith(compareBy({ val i = categoryOrder.indexOf(it.category); if (i >= 0) i else 99 }, { it.category }))
                        }
                        sortedRules.forEach { rule ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(BrutalColors.Cream, RoundedCornerShape(4.dp))
                                    .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = rule.category.replace('_', ' '),
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SmallSquareStepButton(
                                        icon = Icons.Default.Remove,
                                        bg = BrutalColors.White,
                                        onClick = { viewModel.updateCooldownRule(rule.category, rule.cooldownDays - 1) }
                                    )
                                    Text(
                                        text = "${rule.cooldownDays}d",
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    )
                                    SmallSquareStepButton(
                                        icon = Icons.Default.Add,
                                        bg = BrutalColors.Yellow,
                                        onClick = { viewModel.updateCooldownRule(rule.category, rule.cooldownDays + 1) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Daily Morning Notification
            item {
                BrutalCard(containerColor = BrutalColors.White) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("MORNING FIT NOTIFICATION", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "WorkManager generates 1 weather-matched look daily.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BrutalColors.MutedText
                            )
                        }
                        Switch(
                            checked = profile.morningNotificationEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !PermissionHelper.hasNotificationPermission(context)
                                ) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                viewModel.updateNotificationSettings(
                                    enabled,
                                    profile.notificationHour,
                                    profile.notificationMinute
                                )
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = BrutalColors.Black,
                                checkedTrackColor = BrutalColors.Lime
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    val formattedTime = String.format(
                        Locale.getDefault(),
                        "%02d:%02d",
                        profile.notificationHour,
                        profile.notificationMinute
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("TIME: $formattedTime", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallSquareStepButton(
                                icon = Icons.Default.Remove,
                                bg = BrutalColors.White,
                                onClick = {
                                    viewModel.updateNotificationSettings(
                                        profile.morningNotificationEnabled,
                                        (profile.notificationHour + 23) % 24,
                                        profile.notificationMinute
                                    )
                                }
                            )
                            Text("HR", style = MaterialTheme.typography.labelSmall)
                            SmallSquareStepButton(
                                icon = Icons.Default.Add,
                                bg = BrutalColors.Yellow,
                                onClick = {
                                    viewModel.updateNotificationSettings(
                                        profile.morningNotificationEnabled,
                                        (profile.notificationHour + 1) % 24,
                                        profile.notificationMinute
                                    )
                                }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            SmallSquareStepButton(
                                icon = Icons.Default.Remove,
                                bg = BrutalColors.White,
                                onClick = {
                                    viewModel.updateNotificationSettings(
                                        profile.morningNotificationEnabled,
                                        profile.notificationHour,
                                        (profile.notificationMinute + 45) % 60
                                    )
                                }
                            )
                            Text("MIN", style = MaterialTheme.typography.labelSmall)
                            SmallSquareStepButton(
                                icon = Icons.Default.Add,
                                bg = BrutalColors.Yellow,
                                onClick = {
                                    viewModel.updateNotificationSettings(
                                        profile.morningNotificationEnabled,
                                        profile.notificationHour,
                                        (profile.notificationMinute + 15) % 60
                                    )
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    BrutalButton(
                        text = "Send Test Notification",
                        icon = Icons.Default.Notifications,
                        compact = true,
                        containerColor = BrutalColors.Lilac,
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !PermissionHelper.hasNotificationPermission(context)
                            ) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.sendTestNotification()
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("WEEKDAY MORNING OCCASION", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppConfig.OCCASIONS.forEach { occ ->
                            BrutalTagChip(
                                label = occ,
                                selected = profile.weekdayOccasion == occ,
                                selectedColor = BrutalColors.Yellow,
                                onClick = { viewModel.updateWeekdayOccasion(occ) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tip: On Xiaomi, Vivo, Realme, OnePlus, or Samsung devices, set Crinkle Battery usage to Unrestricted in Android App Info so daily alerts trigger reliably.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrutalColors.MutedText
                    )
                }
            }

            // Weather City & GPS
            item {
                BrutalCard(containerColor = BrutalColors.White) {
                    Text("WEATHER LOCATION (OPEN-METEO)", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    val activeWeatherMode = if (profile.preferGpsForWeather || profile.manualLat == null) {
                        "Live GPS (Fallback: ${profile.manualCityName ?: "None"})"
                    } else {
                        "Manual City (${profile.manualCityName ?: "Custom"})"
                    }
                    Text(
                        text = "Active Source: $activeWeatherMode",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrutalColors.MutedText
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("LOCATION SOURCE", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BrutalTagChip(
                            label = "Use Live GPS",
                            selected = profile.preferGpsForWeather,
                            selectedColor = BrutalColors.Lime,
                            onClick = {
                                if (PermissionHelper.hasLocationPermission(context)) {
                                    viewModel.setPreferGpsForWeather(true)
                                } else {
                                    locationLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                            Manifest.permission.ACCESS_FINE_LOCATION
                                        )
                                    )
                                }
                            }
                        )
                        if (profile.manualLat != null) {
                            BrutalTagChip(
                                label = "Lock Manual City",
                                selected = !profile.preferGpsForWeather,
                                selectedColor = BrutalColors.Yellow,
                                onClick = { viewModel.setPreferGpsForWeather(false) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    BrutalButton(
                        text = "Request GPS Location",
                        icon = Icons.Default.LocationOn,
                        compact = true,
                        containerColor = BrutalColors.Blue,
                        contentColor = BrutalColors.White,
                        onClick = {
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                )
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BrutalTextField(
                            value = state.cityQuery,
                            onValueChange = viewModel::onCityQueryChange,
                            label = "Set Manual City",
                            placeholder = "Search e.g. Bengaluru, Delhi, NYC",
                            modifier = Modifier.weight(1f)
                        )
                        BrutalButton(
                            text = if (state.isSearchingCities) "..." else "Find",
                            icon = Icons.Default.Search,
                            compact = true,
                            containerColor = BrutalColors.Yellow,
                            onClick = viewModel::searchCities
                        )
                    }

                    if (state.cityResults.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.cityResults.forEach { city ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(BrutalColors.Cream, RoundedCornerShape(4.dp))
                                        .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                                        .clickable { viewModel.selectManualCity(city) }
                                        .padding(10.dp)
                                ) {
                                    Text(city.displayName(), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }

            // About, Storage & Updates
            item {
                BrutalCard(containerColor = BrutalColors.White) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ABOUT & STORAGE", style = MaterialTheme.typography.titleMedium)
                        BrutalStatusBadge("v${BuildConfig.VERSION_NAME}", BrutalColors.Lime)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "100% On-Device & Free: Profile scans, wardrobe cutouts, tagging, and outfit generation happen locally on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrutalColors.MutedText
                    )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "App Cache: ${state.cacheMb} MB • Saved Media: ${state.mediaMb} MB",
                    style = MaterialTheme.typography.labelLarge
                )
                if (state.storageStatusMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = state.storageStatusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrutalColors.Black
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BrutalButton(
                            text = "Clear Cache",
                            icon = Icons.Default.DeleteSweep,
                            compact = true,
                            containerColor = BrutalColors.Cream,
                            modifier = Modifier.weight(1f),
                            onClick = viewModel::clearAppCache
                        )
                        BrutalButton(
                            text = if (state.isCheckingUpdate) "Checking..." else "Check Updates",
                            icon = Icons.Default.Refresh,
                            compact = true,
                            containerColor = BrutalColors.Lime,
                            enabled = !state.isCheckingUpdate,
                            modifier = Modifier.weight(1f),
                            onClick = viewModel::checkForUpdates
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    BrutalButton(
                        text = "Open App Guide",
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        compact = true,
                        containerColor = BrutalColors.Yellow,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onOpenGuide
                    )
                }
            }

            // Pro Wardrobe Backup & Restore (.zip)
            item {
                BrutalCard(containerColor = BrutalColors.White) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("WARDROBE BACKUP (.ZIP) ★", style = MaterialTheme.typography.titleMedium)
                        BrutalStatusBadge(
                            text = if (proState.isPro) "PRO" else "PRO",
                            backgroundColor = if (proState.isPro) BrutalColors.Lime else BrutalColors.Yellow
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Export all cropped garments & tags to a single .zip file or restore on a new phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrutalColors.MutedText
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BrutalButton(
                            text = "Export .zip",
                            compact = true,
                            containerColor = BrutalColors.Lime,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (!proState.isPro) {
                                    showProSheet = true
                                } else {
                                    scope.launch {
                                        runCatching {
                                            val items = closetRepository.getAllItems()
                                            val prof = database.userProfileDao().getProfile()
                                            val outfits = database.outfitDao().getAll()
                                            val logs = database.wearLogDao().getSince(0L)
                                            val rules = database.cooldownRuleDao().getAll()
                                            WardrobeBackupHelper.exportAndShareZip(
                                                context = context,
                                                items = items,
                                                profile = prof,
                                                outfits = outfits,
                                                wearLogs = logs,
                                                cooldownRules = rules
                                            )
                                        }.onFailure { err ->
                                            Toast.makeText(context, "Export failed: ${err.message ?: "Error"}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            }
                        )
                        BrutalButton(
                            text = "Restore .zip",
                            compact = true,
                            containerColor = BrutalColors.Cream,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (!proState.isPro) {
                                    showProSheet = true
                                } else {
                                    restoreZipLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showProSheet) {
        CrinkleProSheet(
            proManager = proManager,
            featureHighlight = "1-Tap .zip Wardrobe Backup & Restore keeps your scanned closet safe across phones!",
            onDismiss = { showProSheet = false }
        )
    }

    val availableUpdate = state.availableUpdate
    if (availableUpdate != null) {
        BrutalAppUpdateDialog(
            update = availableUpdate,
            context = context,
            onDismiss = viewModel::dismissUpdateDialog
        )
    }
}

@Composable
private fun SmallSquareStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    bg: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .background(bg, RoundedCornerShape(4.dp))
            .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = BrutalColors.Black, modifier = Modifier.size(16.dp))
    }
}

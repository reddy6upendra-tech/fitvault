package com.fitvault.app.ui.screens.closet

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalLaundryService
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.fitvault.app.AppConfig
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.ui.components.BrutalButton
import com.fitvault.app.ui.components.BrutalCard
import com.fitvault.app.ui.components.BrutalEmptyState
import com.fitvault.app.ui.components.BrutalLoadingCard
import com.fitvault.app.ui.components.BrutalStatusBadge
import com.fitvault.app.ui.components.BrutalTagChip
import com.fitvault.app.ui.components.BrutalTextField
import com.fitvault.app.ui.components.BrutalTopBar
import com.fitvault.app.ui.theme.BrutalColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClosetScreen(
    viewModel: ClosetViewModel,
    onItemClick: (String) -> Unit,
    onOpenCamera: () -> Unit
) {
    val allItems by viewModel.allItems.collectAsStateWithLifecycle()
    val filteredItems by viewModel.filteredItems.collectAsStateWithLifecycle()
    val filter by viewModel.filterState.collectAsStateWithLifecycle()
    val progress by viewModel.intakeProgress.collectAsStateWithLifecycle()

    var showAddSheet by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var confirmBatchDelete by remember { mutableStateOf(false) }

    val bulkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = AppConfig.MAX_BULK_IMPORT_COUNT)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.importPhotos(uris)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BrutalColors.Cream)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            BrutalTopBar(
                title = "CLOSET VAULT",
                subtitle = "${allItems.size} items • ${allItems.count { it.availabilityStatus == "CLEAN" }} clean",
                actions = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (allItems.isNotEmpty()) {
                            BrutalButton(
                                text = if (selectionMode) "Cancel" else "Select",
                                icon = if (selectionMode) Icons.Default.Close else Icons.Default.Checklist,
                                compact = true,
                                containerColor = if (selectionMode) BrutalColors.Yellow else BrutalColors.White,
                                onClick = {
                                    selectionMode = !selectionMode
                                    if (!selectionMode) selectedIds = emptySet()
                                }
                            )
                        }
                        if (!selectionMode) {
                            BrutalButton(
                                text = "Add",
                                icon = Icons.Default.Add,
                                compact = true,
                                containerColor = BrutalColors.Lime,
                                onClick = { showAddSheet = true }
                            )
                        }
                    }
                }
            )

            AnimatedVisibility(visible = selectionMode) {
                ClosetBatchActionBar(
                    selectedCount = selectedIds.size,
                    totalFilteredCount = filteredItems.size,
                    onSelectAll = {
                        selectedIds = if (selectedIds.size >= filteredItems.size && filteredItems.isNotEmpty()) {
                            emptySet()
                        } else {
                            filteredItems.map { it.id }.toSet()
                        }
                    },
                    onMarkClean = {
                        viewModel.markItemsAvailability(selectedIds, "CLEAN")
                        selectedIds = emptySet()
                        selectionMode = false
                    },
                    onMarkLaundry = {
                        viewModel.markItemsAvailability(selectedIds, "IN_LAUNDRY")
                        selectedIds = emptySet()
                        selectionMode = false
                    },
                    onDeleteSelected = { confirmBatchDelete = true }
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 12.dp,
                    bottom = 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (progress.isRunning) {
                    item {
                        val frac = if (progress.totalCount > 0) {
                            progress.completedCount.toFloat() / progress.totalCount.toFloat()
                        } else null
                        BrutalLoadingCard(
                            title = "IMPORTING ${progress.completedCount}/${progress.totalCount}",
                            subtitle = progress.currentLabel,
                            progressFraction = frac,
                            accentColor = BrutalColors.Lime
                        )
                    }
                }

                if (progress.errors.isNotEmpty()) {
                    item {
                        BrutalCard(containerColor = BrutalColors.Yellow) {
                            Text("IMPORT NOTES", style = MaterialTheme.typography.titleSmall)
                            progress.errors.forEach { msg ->
                                Text("• $msg", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                if (filter.error != null) {
                    item {
                        BrutalCard(containerColor = BrutalColors.Coral) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    filter.error.orEmpty(),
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

                // Search & Filters
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BrutalTextField(
                            value = filter.searchQuery,
                            onValueChange = viewModel::updateSearch,
                            placeholder = "Search shirt, olive, cargo, sneakers..."
                        )

                        val laundryCount = allItems.count { it.availabilityStatus == "IN_LAUNDRY" }
                        if (laundryCount > 0) {
                            BrutalButton(
                                text = "Wash All Laundry ($laundryCount → Clean)",
                                icon = Icons.Default.LocalLaundryService,
                                compact = true,
                                containerColor = BrutalColors.Lime,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = viewModel::washAllLaundry
                            )
                        }

                        // Category Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (listOf("ALL") + AppConfig.CLOTHING_CATEGORIES).forEach { cat ->
                                BrutalTagChip(
                                    label = cat,
                                    selected = filter.selectedCategory == cat,
                                    selectedColor = BrutalColors.Yellow,
                                    onClick = { viewModel.selectCategory(cat) }
                                )
                            }
                        }

                        // Clean vs Laundry Status Filter
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("ALL", "CLEAN", "IN_LAUNDRY").forEach { status ->
                                BrutalTagChip(
                                    label = status.replace('_', ' '),
                                    selected = filter.selectedStatus == status,
                                    selectedColor = if (status == "IN_LAUNDRY") BrutalColors.Coral else BrutalColors.Lime,
                                    onClick = { viewModel.selectStatus(status) }
                                )
                            }
                        }
                    }
                }

                if (allItems.isEmpty() && !progress.isRunning) {
                    item {
                        BrutalEmptyState(
                            title = "Digitize Your Wardrobe",
                            body = "Select up to 20 garment photos at once or snap live with Camera. Crinkle cuts out backgrounds locally and auto-tags every detail.",
                            actionText = "+ Add Clothes",
                            onAction = { showAddSheet = true },
                            accentColor = BrutalColors.Yellow
                        )
                    }
                } else if (filteredItems.isEmpty() && !progress.isRunning) {
                    item {
                        BrutalEmptyState(
                            title = "No Matches Found",
                            body = "Try clearing your search or category/status filters.",
                            actionText = "Reset Filters",
                            onAction = {
                                viewModel.updateSearch("")
                                viewModel.selectCategory("ALL")
                                viewModel.selectStatus("ALL")
                                viewModel.selectFormality("ALL")
                            },
                            accentColor = BrutalColors.White
                        )
                    }
                } else {
                    val rackDefs = listOf(
                        "TOP" to "SHIRTS & TOPS",
                        "BOTTOM" to "BOTTOMS & DENIM",
                        "OUTERWEAR" to "OUTERWEAR & LAYERS",
                        "FOOTWEAR" to "FOOTWEAR",
                        "FULL_BODY" to "DRESSES & ONE-PIECES",
                        "ETHNIC" to "ETHNIC WEAR",
                        "ACCESSORY" to "ACCESSORIES"
                    )
                    val grouped = filteredItems.groupBy { it.category }
                    rackDefs.forEach { (catKey, rackTitle) ->
                        val rackItems = grouped[catKey].orEmpty()
                        if (rackItems.isNotEmpty()) {
                            item(key = "rack_$catKey") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "$rackTitle (${rackItems.size})",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "Scroll →",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BrutalColors.MutedText
                                        )
                                    }
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(rackItems, key = { it.id }) { item ->
                                            val isSelected = item.id in selectedIds
                                            Box(modifier = Modifier.width(178.dp)) {
                                                ClosetGridCard(
                                                    item = item,
                                                    selectionMode = selectionMode,
                                                    isSelected = isSelected,
                                                    onClick = {
                                                        if (selectionMode) {
                                                            selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                                        } else {
                                                            onItemClick(item.id)
                                                        }
                                                    },
                                                    onToggleLaundry = { viewModel.toggleLaundry(item) },
                                                    onQuickSetCategory = { newCat -> viewModel.quickSetCategory(item, newCat) }
                                                )
                                            }
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp)
                                            .height(1.dp)
                                            .background(BrutalColors.Hairline)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmBatchDelete) {
        val itemsToDelete = allItems.filter { it.id in selectedIds }
        AlertDialog(
            onDismissRequest = { confirmBatchDelete = false },
            title = { Text("Delete ${itemsToDelete.size} Items?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Removes selected garments and their cutouts from your device.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                BrutalButton(
                    text = "Delete",
                    compact = true,
                    containerColor = BrutalColors.Coral,
                    contentColor = BrutalColors.White,
                    onClick = {
                        confirmBatchDelete = false
                        viewModel.deleteItemsBatch(itemsToDelete) {
                            selectedIds = emptySet()
                            selectionMode = false
                        }
                    }
                )
            },
            dismissButton = {
                BrutalButton(
                    text = "Cancel",
                    compact = true,
                    containerColor = BrutalColors.White,
                    onClick = { confirmBatchDelete = false }
                )
            }
        )
    }

    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            containerColor = BrutalColors.Cream
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("ADD TO CLOSET VAULT", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Auto background removal & offline clothes recognition run on your phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrutalColors.MutedText
                )
                BrutalCard(
                    containerColor = BrutalColors.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "PHOTO TIPS FOR BEST ACCURACY",
                        style = MaterialTheme.typography.labelLarge,
                        color = BrutalColors.Black
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "• Shoot in bright, even light (avoid harsh dark shadows)\n• Lay clothes flat on a plain or light-colored surface\n• Keep one garment per photo, unfolded if possible",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrutalColors.MutedText
                    )
                }
                BrutalButton(
                    text = "Bulk Gallery Import (Up to 20)",
                    icon = Icons.Default.PhotoLibrary,
                    containerColor = BrutalColors.Lime,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        showAddSheet = false
                        bulkPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
                BrutalButton(
                    text = "Live Camera Capture",
                    icon = Icons.Default.CameraAlt,
                    containerColor = BrutalColors.Yellow,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        showAddSheet = false
                        onOpenCamera()
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClosetBatchActionBar(
    selectedCount: Int,
    totalFilteredCount: Int,
    onSelectAll: () -> Unit,
    onMarkClean: () -> Unit,
    onMarkLaundry: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BrutalColors.Yellow)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$selectedCount SELECTED",
                style = MaterialTheme.typography.titleSmall
            )
            BrutalTagChip(
                label = if (selectedCount >= totalFilteredCount && totalFilteredCount > 0) "Clear All" else "Select All ($totalFilteredCount)",
                selected = false,
                onClick = onSelectAll
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BrutalButton(
                text = "Mark Clean",
                icon = Icons.Default.CheckCircle,
                compact = true,
                enabled = selectedCount > 0,
                containerColor = BrutalColors.Lime,
                onClick = onMarkClean
            )
            BrutalButton(
                text = "Mark Laundry",
                icon = Icons.Default.LocalLaundryService,
                compact = true,
                enabled = selectedCount > 0,
                containerColor = BrutalColors.White,
                onClick = onMarkLaundry
            )
            BrutalButton(
                text = "Delete ($selectedCount)",
                icon = Icons.Default.Delete,
                compact = true,
                enabled = selectedCount > 0,
                containerColor = BrutalColors.Coral,
                contentColor = BrutalColors.White,
                onClick = onDeleteSelected
            )
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .background(BrutalColors.Black)
    )
}

@Composable
private fun ClosetGridCard(
    item: ClothingItemEntity,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onToggleLaundry: () -> Unit,
    onQuickSetCategory: (String) -> Unit
) {
    val isLaundry = item.availabilityStatus != "CLEAN"
    val imagePath = listOf(item.cutoutImagePath, item.originalImagePath).firstOrNull { File(it).exists() }
    var categoryMenuOpen by remember { mutableStateOf(false) }

    BrutalCard(
        containerColor = when {
            isSelected -> BrutalColors.Yellow
            isLaundry -> BrutalColors.SoftGrey
            else -> BrutalColors.White
        },
        contentPadding = PaddingValues(10.dp),
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(142.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(BrutalColors.Cream, RoundedCornerShape(6.dp))
                .border(2.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
        ) {
            if (imagePath != null) {
                AsyncImage(
                    model = File(imagePath),
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                )
            }

            // One-tap Laundry / Clean toggle OR Batch Select checkbox
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(32.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isSelected) BrutalColors.Lime else BrutalColors.White)
                        .border(2.dp, BrutalColors.Black, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                        contentDescription = if (isSelected) "Selected" else "Not selected",
                        tint = BrutalColors.Black,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(32.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isLaundry) BrutalColors.Coral else BrutalColors.Lime)
                        .border(2.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                        .clickable(onClick = onToggleLaundry),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isLaundry) Icons.Default.LocalLaundryService else Icons.Default.CheckCircle,
                        contentDescription = "Toggle Laundry",
                        tint = BrutalColors.Black,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = item.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Text(
                    text = "${item.category} ▾",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrutalColors.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(BrutalColors.SoftGrey)
                        .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                        .clickable(enabled = !selectionMode) { categoryMenuOpen = true }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                DropdownMenu(
                    expanded = categoryMenuOpen,
                    onDismissRequest = { categoryMenuOpen = false }
                ) {
                    AppConfig.CLOTHING_CATEGORIES.forEach { cat ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (cat == item.category) "✓ $cat" else cat,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            onClick = {
                                categoryMenuOpen = false
                                onQuickSetCategory(cat)
                            }
                        )
                    }
                }
            }
            BrutalStatusBadge(
                text = if (item.availabilityStatus == "CLEAN") "CLEAN" else "LAUNDRY",
                backgroundColor = if (item.availabilityStatus == "CLEAN") BrutalColors.Lime else BrutalColors.Coral
            )
        }
    }
}

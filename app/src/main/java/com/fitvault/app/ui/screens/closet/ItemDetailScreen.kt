package com.fitvault.app.ui.screens.closet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.fitvault.app.AppConfig
import com.fitvault.app.ui.components.BrutalButton
import com.fitvault.app.ui.components.BrutalCard
import com.fitvault.app.ui.components.BrutalColorSwatch
import com.fitvault.app.ui.components.BrutalLoadingCard
import com.fitvault.app.ui.components.BrutalTagChip
import com.fitvault.app.ui.components.BrutalTextField
import com.fitvault.app.ui.components.BrutalTopBar
import com.fitvault.app.ui.theme.BrutalColors
import com.fitvault.app.util.DateUtils
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemDetailScreen(
    itemId: String,
    viewModel: ClosetViewModel,
    onBack: () -> Unit
) {
    val itemState by remember(itemId) { viewModel.observeItem(itemId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val reanalyzingItemId by viewModel.reanalyzingItemId.collectAsStateWithLifecycle()
    val detailMessage by viewModel.detailMessage.collectAsStateWithLifecycle()

    val item = itemState
    if (item == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BrutalColors.Cream)
        ) {
            BrutalTopBar(
                title = "ITEM DETAIL",
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BrutalColors.Black)
                    }
                }
            )
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading garment...", style = MaterialTheme.typography.titleMedium)
            }
        }
        return
    }

    var name by remember(item) { mutableStateOf(item.name) }
    var category by remember(item) { mutableStateOf(item.category) }
    var subCategory by remember(item) { mutableStateOf(item.subCategory) }
    var primaryColor by remember(item) { mutableStateOf(item.primaryColor) }
    var colorHex by remember(item) { mutableStateOf(item.colorHex) }
    var pattern by remember(item) { mutableStateOf(item.pattern) }
    var fabricWeight by remember(item) { mutableStateOf(item.fabricWeight) }
    var formality by remember(item) { mutableStateOf(item.formality) }
    var fit by remember(item) { mutableStateOf(item.fit) }
    var tagsText by remember(item) { mutableStateOf(item.styleTags.joinToString(", ")) }
    var status by remember(item) { mutableStateOf(item.availabilityStatus) }
    var showOriginal by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val isReanalyzing = reanalyzingItemId == item.id

    val displayPath = if (showOriginal && File(item.originalImagePath).exists()) {
        item.originalImagePath
    } else {
        listOf(item.cutoutImagePath, item.originalImagePath).firstOrNull { File(it).exists() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrutalColors.Cream)
    ) {
        BrutalTopBar(
            title = "EDIT GARMENT",
            subtitle = "Worn ${item.wearCount}x • Last: ${DateUtils.formatTimestampShort(item.lastWornTimestamp)}",
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BrutalColors.Black)
                }
            },
            actions = {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = BrutalColors.Black)
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BrutalCard(containerColor = BrutalColors.White) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrutalTagChip(
                        label = "Cutout",
                        selected = !showOriginal,
                        selectedColor = BrutalColors.Lime,
                        onClick = { showOriginal = false }
                    )
                    BrutalTagChip(
                        label = "Original Photo",
                        selected = showOriginal,
                        selectedColor = BrutalColors.Yellow,
                        onClick = { showOriginal = true }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(BrutalColors.Cream, RoundedCornerShape(6.dp))
                        .border(2.dp, BrutalColors.Black, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (displayPath != null) {
                        AsyncImage(
                            model = File(displayPath),
                            contentDescription = name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                BrutalColorSwatch(colorName = primaryColor, hexColor = colorHex)
                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BrutalButton(
                        text = if (isReanalyzing) "Scanning..." else "Re-Detect Tags",
                        icon = Icons.Default.AutoAwesome,
                        compact = true,
                        enabled = !isReanalyzing,
                        containerColor = BrutalColors.Yellow,
                        onClick = { viewModel.reanalyzeItem(item) }
                    )
                    BrutalButton(
                        text = "Rotate 90°",
                        icon = Icons.Default.RotateRight,
                        compact = true,
                        enabled = !isReanalyzing,
                        containerColor = BrutalColors.Cream,
                        onClick = { viewModel.rotateItem90(item) }
                    )
                    if (item.cutoutImagePath != item.originalImagePath && File(item.originalImagePath).exists()) {
                        BrutalButton(
                            text = "Use Original as Card",
                            icon = Icons.Default.Photo,
                            compact = true,
                            enabled = !isReanalyzing,
                            containerColor = BrutalColors.Lilac,
                            onClick = {
                                viewModel.useOriginalAsCutout(item)
                                showOriginal = false
                            }
                        )
                    }
                }

                if (isReanalyzing) {
                    Spacer(modifier = Modifier.height(10.dp))
                    BrutalLoadingCard(
                        title = "DETECTING GARMENT...",
                        subtitle = "Extracting dominant colors, pattern & category on-device",
                        accentColor = BrutalColors.Lime
                    )
                } else if (detailMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    BrutalCard(
                        containerColor = BrutalColors.Lime,
                        modifier = Modifier.clickable { viewModel.clearDetailMessage() }
                    ) {
                        Text(
                            text = "$detailMessage (tap to dismiss)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            BrutalCard(containerColor = BrutalColors.White) {
                BrutalTextField(value = name, onValueChange = { name = it }, label = "Name", placeholder = "Olive Overshirt")
                Spacer(modifier = Modifier.height(10.dp))
                BrutalTextField(value = subCategory, onValueChange = { subCategory = it }, label = "Sub-Category", placeholder = "Overshirt")
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BrutalTextField(
                        value = primaryColor,
                        onValueChange = { primaryColor = it },
                        label = "Color",
                        placeholder = "Olive",
                        modifier = Modifier.weight(1f)
                    )
                    BrutalTextField(
                        value = colorHex,
                        onValueChange = { colorHex = it },
                        label = "Hex",
                        placeholder = "#556B2F",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BrutalTextField(
                        value = pattern,
                        onValueChange = { pattern = it },
                        label = "Pattern",
                        placeholder = "Solid",
                        modifier = Modifier.weight(1f)
                    )
                    BrutalTextField(
                        value = fit,
                        onValueChange = { fit = it },
                        label = "Fit",
                        placeholder = "Relaxed",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                BrutalTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = "Style Tags (comma separated)",
                    placeholder = "layering, streetwear, earthy"
                )
            }

            BrutalCard(containerColor = BrutalColors.White) {
                Text("AVAILABILITY STATUS", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppConfig.AVAILABILITY_STATUSES.forEach { st ->
                        BrutalTagChip(
                            label = st.replace('_', ' '),
                            selected = status == st,
                            selectedColor = if (st == "IN_LAUNDRY") BrutalColors.Coral else BrutalColors.Lime,
                            onClick = { status = st }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("CATEGORY", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppConfig.CLOTHING_CATEGORIES.forEach { cat ->
                        BrutalTagChip(
                            label = cat,
                            selected = category == cat,
                            selectedColor = BrutalColors.Yellow,
                            onClick = { category = cat }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("FABRIC WEIGHT", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppConfig.FABRIC_WEIGHTS.forEach { fw ->
                        BrutalTagChip(
                            label = fw.replace('_', ' '),
                            selected = fabricWeight == fw,
                            selectedColor = BrutalColors.Lilac,
                            onClick = { fabricWeight = fw }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("FORMALITY", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppConfig.FORMALITIES.forEach { form ->
                        BrutalTagChip(
                            label = form.replace('_', ' '),
                            selected = formality == form,
                            selectedColor = BrutalColors.Yellow,
                            onClick = { formality = form }
                        )
                    }
                }
            }

            BrutalButton(
                text = "Save Changes",
                icon = Icons.Default.Save,
                containerColor = BrutalColors.Lime,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val tags = tagsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    viewModel.saveEditedItem(
                        item.copy(
                            name = name.trim().ifBlank { item.name },
                            category = category,
                            subCategory = subCategory.trim().ifBlank { item.subCategory },
                            primaryColor = primaryColor.trim().ifBlank { item.primaryColor },
                            colorHex = colorHex.trim().ifBlank { item.colorHex },
                            pattern = pattern.trim().ifBlank { item.pattern },
                            fabricWeight = fabricWeight,
                            formality = formality,
                            fit = fit.trim().ifBlank { item.fit },
                            styleTags = tags,
                            availabilityStatus = status
                        ),
                        onDone = onBack
                    )
                }
            )
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = BrutalColors.Cream,
            title = { Text("DELETE GARMENT?", style = MaterialTheme.typography.headlineSmall) },
            text = { Text("Removes \"${item.name}\" and its local photos permanently.") },
            confirmButton = {
                BrutalButton(
                    text = "Delete",
                    compact = true,
                    containerColor = BrutalColors.Coral,
                    onClick = {
                        confirmDelete = false
                        viewModel.deleteItem(item, onBack)
                    }
                )
            },
            dismissButton = {
                BrutalButton(
                    text = "Cancel",
                    compact = true,
                    containerColor = BrutalColors.White,
                    onClick = { confirmDelete = false }
                )
            }
        )
    }
}

package com.fitvault.app.ui.screens.shop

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.fitvault.app.AppConfig
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.ShoppingRecommendationEntity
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShopScreen(
    viewModel: ShopViewModel
) {
    val context = LocalContext.current
    val data by viewModel.data.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var budgetMinText by remember { mutableStateOf(data.profile.budgetMin.toString()) }
    var budgetMaxText by remember { mutableStateOf(data.profile.budgetMax.toString()) }
    LaunchedEffect(data.profile.budgetMin) {
        if (budgetMinText.toIntOrNull() != data.profile.budgetMin) {
            budgetMinText = data.profile.budgetMin.toString()
        }
    }
    LaunchedEffect(data.profile.budgetMax) {
        if (budgetMaxText.toIntOrNull() != data.profile.budgetMax) {
            budgetMaxText = data.profile.budgetMax.toString()
        }
    }
    var setupExpanded by remember(data.recommendations.isEmpty()) {
        mutableStateOf(data.recommendations.isEmpty())
    }

    val purchasedPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.addPurchasedToCloset(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrutalColors.Cream)
    ) {
        BrutalTopBar(
            title = "BUY NEXT",
            subtitle = "Ranked by New Outfits Unlocked"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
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

            if (state.isImportingPurchased) {
                item {
                    BrutalLoadingCard(
                        title = "Adding Purchased Item to Closet...",
                        subtitle = "Cutting out background & auto-tagging via Gemini",
                        accentColor = BrutalColors.Lime
                    )
                }
            }

            if (state.statusBanner != null) {
                item {
                    BrutalCard(
                        containerColor = BrutalColors.Lime,
                        onClick = viewModel::dismissStatusBanner
                    ) {
                        Text(
                            text = "${state.statusBanner} (tap to dismiss)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            item {
                BrutalCard(containerColor = BrutalColors.White) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { setupExpanded = !setupExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SHOP FILTERS & BUDGET", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${data.profile.styleGender} • ${data.profile.currencySymbol}${data.profile.budgetMin}–${data.profile.budgetMax} • ${state.selectedOccasion}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BrutalColors.MutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (setupExpanded || state.isAnalyzing) {
                                Icons.Default.KeyboardArrowUp
                            } else {
                                Icons.Default.KeyboardArrowDown
                            },
                            contentDescription = "Toggle Shop Filters",
                            tint = BrutalColors.Black
                        )
                    }

                    if (!setupExpanded && !state.isAnalyzing) {
                        Spacer(modifier = Modifier.height(10.dp))
                        BrutalButton(
                            text = "Re-Analyze Gaps",
                            icon = Icons.Default.AutoAwesome,
                            compact = true,
                            containerColor = BrutalColors.Lime,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = viewModel::analyzeGaps
                        )
                    }

                    AnimatedVisibility(visible = setupExpanded || state.isAnalyzing) {
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            Text("TARGET AESTHETICS", style = MaterialTheme.typography.labelMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AppConfig.DEFAULT_AESTHETICS.forEach { aes ->
                                    BrutalTagChip(
                                        label = aes,
                                        selected = data.profile.targetAesthetics.contains(aes),
                                        selectedColor = BrutalColors.Yellow,
                                        onClick = { viewModel.toggleAesthetic(aes) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                BrutalTextField(
                                    value = budgetMinText,
                                    onValueChange = {
                                        budgetMinText = it
                                        val min = it.toIntOrNull() ?: return@BrutalTextField
                                        viewModel.updateBudget(min, budgetMaxText.toIntOrNull() ?: min)
                                    },
                                    label = "Min (${data.profile.currencySymbol})",
                                    placeholder = "800",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                BrutalTextField(
                                    value = budgetMaxText,
                                    onValueChange = {
                                        budgetMaxText = it
                                        val max = it.toIntOrNull() ?: return@BrutalTextField
                                        viewModel.updateBudget(budgetMinText.toIntOrNull() ?: 0, max)
                                    },
                                    label = "Max (${data.profile.currencySymbol})",
                                    placeholder = "3500",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text("OCCASION FOR SUGGESTIONS", style = MaterialTheme.typography.labelMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (listOf("Everyday / Versatile") + AppConfig.OCCASIONS).forEach { occ ->
                                    BrutalTagChip(
                                        label = occ,
                                        selected = state.selectedOccasion == occ,
                                        selectedColor = BrutalColors.Yellow,
                                        onClick = { viewModel.selectOccasion(occ) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text("WHAT TO RECOMMEND", style = MaterialTheme.typography.labelMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "ALL" to "Clothes + Accessories",
                                    "ACCESSORIES" to "Accessories Only",
                                    "CLOTHES" to "Clothes & Shoes"
                                ).forEach { (key, label) ->
                                    BrutalTagChip(
                                        label = label,
                                        selected = state.focusMode == key,
                                        selectedColor = BrutalColors.Lilac,
                                        onClick = { viewModel.selectFocusMode(key) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text("PREFERRED STORES", style = MaterialTheme.typography.labelMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AppConfig.DEFAULT_STORES.forEach { store ->
                                    BrutalTagChip(
                                        label = store,
                                        selected = data.profile.preferredStores.contains(store),
                                        selectedColor = BrutalColors.Lime,
                                        onClick = { viewModel.toggleStore(store) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            if (state.isAnalyzing) {
                                BrutalLoadingCard(
                                    title = "Analyzing Wardrobe Gaps...",
                                    subtitle = "Calculating multiplier items for your ${data.closetSize} pieces",
                                    accentColor = BrutalColors.Lime
                                )
                            } else {
                                BrutalButton(
                                    text = "Analyze My Wardrobe Gaps",
                                    icon = Icons.Default.AutoAwesome,
                                    containerColor = BrutalColors.Lime,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = viewModel::analyzeGaps
                                )
                            }
                        }
                    }
                }
            }

            if (data.recommendations.isEmpty() && !state.isAnalyzing) {
                item {
                    BrutalEmptyState(
                        title = "Smart Capsule Shopping",
                        body = "Tap Analyze My Wardrobe Gaps above to discover the 5–8 highest-impact pieces that unlock the most new outfits with clothes you already own.",
                        accentColor = BrutalColors.Yellow
                    )
                }
            } else {
                itemsIndexed(data.recommendations, key = { _, rec -> rec.id }) { idx, rec ->
                    val pairingItems = rec.pairsWithItemIds.mapNotNull { data.itemsById[it] }
                    ShoppingRecommendationCard(
                        rank = idx + 1,
                        rec = rec,
                        pairingItems = pairingItems,
                        preferredStores = data.profile.preferredStores,
                        onOpenStore = { store ->
                            StoreLinkHelper.openStoreSearch(
                                context = context,
                                storeName = store,
                                searchQuery = rec.searchQuery,
                                styleGender = data.profile.styleGender
                            )
                        },
                        onTogglePurchased = {
                            viewModel.togglePurchased(rec.id, rec.isPurchased)
                        },
                        onAddToCloset = {
                            purchasedPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShoppingRecommendationCard(
    rank: Int,
    rec: ShoppingRecommendationEntity,
    pairingItems: List<ClothingItemEntity>,
    preferredStores: List<String>,
    onOpenStore: (String) -> Unit,
    onTogglePurchased: () -> Unit,
    onAddToCloset: () -> Unit
) {
    BrutalCard(
        containerColor = if (rec.isPurchased) BrutalColors.SoftGrey else BrutalColors.White
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BrutalStatusBadge(
                text = "#$rank • UNLOCKS +${rec.unlocksNewOutfitsCount} NEW OUTFITS",
                backgroundColor = if (rank == 1) BrutalColors.Lime else BrutalColors.Yellow
            )
            BrutalStatusBadge(
                text = rec.estimatedPriceRange.ifBlank { rec.category },
                backgroundColor = BrutalColors.Lilac
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = rec.itemTitle.uppercase(),
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = "${rec.category} • ${rec.colorAndFitAdvice}",
            style = MaterialTheme.typography.titleSmall,
            color = BrutalColors.MutedText
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = rec.whyItFitsUser,
            style = MaterialTheme.typography.bodyMedium
        )

        if (pairingItems.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text("PAIRS WITH YOUR CLOSET:", style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pairingItems.forEach { item ->
                    val path = listOf(item.cutoutImagePath, item.originalImagePath).firstOrNull { File(it).exists() }
                    Column(
                        modifier = Modifier
                            .width(74.dp)
                            .background(BrutalColors.Cream, RoundedCornerShape(4.dp))
                            .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (path != null) {
                            AsyncImage(
                                model = File(path),
                                contentDescription = item.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(54.dp)
                            )
                        }
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("SEARCH STORES:", style = MaterialTheme.typography.labelMedium)
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            preferredStores.forEach { store ->
                BrutalButton(
                    text = store,
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    compact = true,
                    containerColor = BrutalColors.Blue,
                    contentColor = BrutalColors.White,
                    onClick = { onOpenStore(store) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BrutalButton(
                text = if (rec.isPurchased) "Purchased ✓" else "Mark as Purchased",
                icon = Icons.Default.CheckCircle,
                compact = true,
                containerColor = if (rec.isPurchased) BrutalColors.Lime else BrutalColors.Cream,
                onClick = onTogglePurchased
            )
            if (rec.isPurchased) {
                BrutalButton(
                    text = "Add to Closet",
                    icon = Icons.Default.Add,
                    compact = true,
                    containerColor = BrutalColors.Yellow,
                    onClick = onAddToCloset
                )
            }
        }
    }
}

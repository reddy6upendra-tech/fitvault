package com.fitvault.app.ui.screens.fit

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.fitvault.app.AppConfig
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.OutfitEntity
import com.fitvault.app.data.pro.ProManager
import com.fitvault.app.ui.components.BrutalButton
import com.fitvault.app.ui.components.BrutalCard
import com.fitvault.app.ui.components.BrutalEmptyState
import com.fitvault.app.ui.components.BrutalLoadingCard
import com.fitvault.app.ui.components.BrutalSectionHeader
import com.fitvault.app.ui.components.BrutalStatusBadge
import com.fitvault.app.ui.components.BrutalTagChip
import com.fitvault.app.ui.components.BrutalTopBar
import com.fitvault.app.ui.components.CrinkleProSheet
import com.fitvault.app.ui.components.OutfitFlatLayCollage
import com.fitvault.app.ui.components.TryOnHandoffBottomSheet
import com.fitvault.app.ui.theme.BrutalColors
import com.fitvault.app.util.TryOnHandoffHelper
import java.io.File

private data class SwapTarget(
    val outfit: OutfitEntity,
    val oldItem: ClothingItemEntity
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FitScreen(
    viewModel: FitViewModel,
    proManager: ProManager,
    highlightedOutfitId: String?,
    onGoToCloset: () -> Unit,
    onGoToLog: () -> Unit,
    onGoToGuide: () -> Unit,
    onGoToSettings: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val data by viewModel.dataSnapshot.collectAsStateWithLifecycle()
    val proState by proManager.proState.collectAsStateWithLifecycle()
    val viewModeMap = remember { mutableStateMapOf<String, Boolean>() } // true = tryOn, false = flatLay
    var showProSheet by remember { mutableStateOf(false) }

    var tryOnHandoffOutfit by remember { mutableStateOf<OutfitEntity?>(null) }
    var swapTarget by remember { mutableStateOf<SwapTarget?>(null) }
    var pendingImportOutfitId by remember { mutableStateOf<String?>(null) }
    var showQuickFeedbackSheet by remember { mutableStateOf(false) }
    var quickRating by remember { mutableStateOf(5) }
    var quickNote by remember { mutableStateOf("") }

    val tryOnImportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val id = pendingImportOutfitId
        pendingImportOutfitId = null
        if (uri != null && id != null) {
            viewModel.attachImportedTryOn(id, uri)
            viewModeMap[id] = true
        }
    }

    LaunchedEffect(data.outfits) {
        data.outfits.forEach { outfit ->
            if (!outfit.tryOnImagePath.isNullOrBlank() && !viewModeMap.containsKey(outfit.id)) {
                viewModeMap[outfit.id] = true
            }
        }
    }

    val orderedOutfits = remember(data.outfits, highlightedOutfitId) {
        if (highlightedOutfitId.isNullOrBlank()) data.outfits
        else {
            val target = data.outfits.firstOrNull { it.id == highlightedOutfitId }
            if (target == null) data.outfits else listOf(target) + data.outfits.filterNot { it.id == highlightedOutfitId }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrutalColors.Cream)
    ) {
        BrutalTopBar(
            title = data.profile.displayName.trim()
                .takeIf { it.isNotBlank() }
                ?.let { "${it.uppercase()}'S FIT" }
                ?: "TODAY'S FIT",
            subtitle = "${data.cleanCount} clean ready"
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.error.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = viewModel::dismissError) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = BrutalColors.Black)
                            }
                        }
                    }
                }
            }

            if (data.allItems.size < 3) {
                item {
                    BrutalEmptyState(
                        title = "Your Closet Needs Clothes",
                        body = "Add at least 3 pieces (top, bottom, shoes) using Bulk Gallery Import or Camera. Crinkle cuts backgrounds and sorts everything offline on your phone.",
                        actionText = "Upload Clothes",
                        onAction = onGoToCloset,
                        accentColor = BrutalColors.Yellow
                    )
                }
            }

            // Gentle non-spam reminder shown at top (at most one card at a time)
            val showShareNudge = viewModel.shouldShowShareNudge(orderedOutfits.isNotEmpty())
            val showFeedbackNudge = !showShareNudge && viewModel.shouldShowFeedbackNudge(data.allItems.size)
            if (showShareNudge) {
                item {
                    val firstOutfit = orderedOutfits.first()
                    val firstItems = firstOutfit.itemIds.mapNotNull { data.itemsById[it] }
                    BrutalCard(containerColor = BrutalColors.White) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("LOVE YOUR LOOK?", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Share your flat-lay card with a friend & invite them to Crinkle.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrutalColors.MutedText
                                )
                            }
                            IconButton(onClick = viewModel::dismissShareNudge) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = BrutalColors.MutedText)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        BrutalButton(
                            text = "Share Outfit Card",
                            icon = Icons.Default.Share,
                            compact = true,
                            containerColor = BrutalColors.Yellow,
                            onClick = { viewModel.shareOutfitCard(context, firstOutfit, firstItems) }
                        )
                    }
                }
            } else if (showFeedbackNudge) {
                item {
                    BrutalCard(containerColor = BrutalColors.White) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("QUICK 5-SECOND CHECK-IN", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Enjoying Crinkle? Tell us how we can make your closet smarter.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrutalColors.MutedText
                                )
                            }
                            IconButton(onClick = viewModel::dismissFeedbackNudge) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = BrutalColors.MutedText)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        BrutalButton(
                            text = "Rate Crinkle (5★)",
                            icon = Icons.Default.Star,
                            compact = true,
                            containerColor = BrutalColors.Lime,
                            onClick = { showQuickFeedbackSheet = true }
                        )
                    }
                }
            }

            item {
                BrutalCard(containerColor = BrutalColors.White) {
                    BrutalSectionHeader(title = "Occasion")
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppConfig.OCCASIONS.forEach { occasion ->
                            BrutalTagChip(
                                label = occasion,
                                selected = state.selectedOccasion == occasion,
                                selectedColor = BrutalColors.Yellow,
                                onClick = { viewModel.selectOccasion(occasion) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Include cooldown items", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = state.includeCooldownItems,
                            onCheckedChange = viewModel::toggleIncludeCooldown,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = BrutalColors.Black,
                                checkedTrackColor = BrutalColors.Lime,
                                uncheckedThumbColor = BrutalColors.Black,
                                uncheckedTrackColor = BrutalColors.SoftGrey
                            )
                        )
                    }
                }
            }

            // Interactive Mix & Match Rails
            item {
                val activePool = remember(data.allItems) {
                    data.allItems.filter { it.availabilityStatus == "CLEAN" }
                }
                val topRail = remember(activePool) {
                    activePool.filter { it.category in listOf("TOP", "ETHNIC", "FULL_BODY", "OUTERWEAR") }
                }
                val bottomRail = remember(activePool) {
                    activePool.filter { it.category == "BOTTOM" }
                }
                val footRail = remember(activePool) {
                    activePool.filter { it.category == "FOOTWEAR" }
                }

                if (topRail.isNotEmpty() || bottomRail.isNotEmpty() || footRail.isNotEmpty()) {
                    val topPager = rememberPagerState(pageCount = { topRail.size.coerceAtLeast(1) })
                    val bottomPager = rememberPagerState(pageCount = { bottomRail.size.coerceAtLeast(1) })
                    val footPager = rememberPagerState(pageCount = { footRail.size.coerceAtLeast(1) })

                    // Sync rails whenever Shuffle / Generate produces a new Style DNA outfit
                    val leadOutfit = orderedOutfits.firstOrNull()
                    LaunchedEffect(leadOutfit?.id, topRail.size, bottomRail.size, footRail.size) {
                        if (leadOutfit != null) {
                            val ids = leadOutfit.itemIds
                            val tIdx = topRail.indexOfFirst { it.id in ids }
                            val bIdx = bottomRail.indexOfFirst { it.id in ids }
                            val fIdx = footRail.indexOfFirst { it.id in ids }
                            if (tIdx >= 0) topPager.animateScrollToPage(tIdx)
                            if (bIdx >= 0) bottomPager.animateScrollToPage(bIdx)
                            if (fIdx >= 0) footPager.animateScrollToPage(fIdx)
                        }
                    }

                    val selectedTop = topRail.getOrNull(topPager.currentPage)
                    val selectedBottom = if (selectedTop?.category == "FULL_BODY") null else bottomRail.getOrNull(bottomPager.currentPage)
                    val selectedFoot = footRail.getOrNull(footPager.currentPage)
                    val currentCombo = listOfNotNull(selectedTop, selectedBottom, selectedFoot)

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        BrutalSectionHeader(title = "Mix & Match Rails")

                        @Composable
                        fun GarmentRail(
                            label: String,
                            railItems: List<ClothingItemEntity>,
                            pagerState: androidx.compose.foundation.pager.PagerState
                        ) {
                            if (railItems.isEmpty()) return
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$label  •  ${pagerState.currentPage + 1} / ${railItems.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BrutalColors.MutedText
                                    )
                                    Text(
                                        text = "< SWIPE >",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrutalColors.MutedText
                                    )
                                }
                                HorizontalPager(
                                    state = pagerState,
                                    contentPadding = PaddingValues(horizontal = 52.dp),
                                    pageSpacing = 12.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) { page ->
                                    val piece = railItems[page]
                                    val isCurrent = page == pagerState.currentPage
                                    val imgPath = listOf(piece.cutoutImagePath, piece.originalImagePath)
                                        .firstOrNull { File(it).exists() }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (isCurrent) BrutalColors.White else BrutalColors.SoftGrey)
                                            .border(
                                                width = if (isCurrent) 1.5.dp else 1.dp,
                                                color = if (isCurrent) BrutalColors.Black else BrutalColors.Hairline,
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            .padding(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(140.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(androidx.compose.ui.graphics.Color.White),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (imgPath != null) {
                                                AsyncImage(
                                                    model = File(imgPath),
                                                    contentDescription = piece.name,
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(6.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = piece.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        GarmentRail("TOPS RAIL", topRail, topPager)
                        if (selectedTop?.category != "FULL_BODY") {
                            GarmentRail("BOTTOMS RAIL", bottomRail, bottomPager)
                        }
                        GarmentRail("FOOTWEAR RAIL", footRail, footPager)

                        // Anchored Mix & Match Action Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BrutalButton(
                                text = "Shuffle All",
                                icon = Icons.Default.Shuffle,
                                compact = true,
                                containerColor = BrutalColors.Yellow,
                                enabled = data.cleanCount >= 2 && !state.isGeneratingOutfits,
                                modifier = Modifier.weight(1f),
                                onClick = viewModel::generateOutfits
                            )
                            BrutalButton(
                                text = "Wear Today",
                                icon = Icons.Default.CheckCircle,
                                compact = true,
                                containerColor = BrutalColors.Lime,
                                enabled = currentCombo.isNotEmpty(),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    viewModel.wearCustomOutfitToday(currentCombo, state.selectedOccasion, onGoToLog)
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BrutalButton(
                                text = "Share Lookbook",
                                icon = Icons.Default.Share,
                                compact = true,
                                containerColor = BrutalColors.White,
                                enabled = currentCombo.isNotEmpty(),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    viewModel.shareCustomOutfitCard(context, currentCombo, state.selectedOccasion)
                                }
                            )
                            BrutalButton(
                                text = "Try On Me",
                                icon = Icons.Default.AutoAwesome,
                                compact = true,
                                containerColor = BrutalColors.Coral,
                                enabled = currentCombo.isNotEmpty(),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    tryOnHandoffOutfit = OutfitEntity(
                                        id = "mix_${System.currentTimeMillis()}",
                                        title = currentCombo.take(2).joinToString(" & ") { it.primaryColor }.ifBlank { "Crinkle Mix" },
                                        occasion = state.selectedOccasion,
                                        itemIds = currentCombo.map { it.id },
                                        stylingNotes = "Mixed & matched on Crinkle",
                                        bodyAndSkinMatchReason = currentCombo.joinToString(" · ") { it.name },
                                        createdAt = System.currentTimeMillis()
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showProSheet) {
        CrinkleProSheet(
            proManager = proManager,
            featureHighlight = "Free plan includes 3 saved looks. Upgrade to Crinkle Pro for unlimited saved looks & collections!",
            onDismiss = { showProSheet = false }
        )
    }

    if (showQuickFeedbackSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickFeedbackSheet = false },
            containerColor = BrutalColors.Cream
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("RATE CRINKLE", style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..5).forEach { star ->
                        BrutalTagChip(
                            label = "$star ★",
                            selected = quickRating >= star,
                            selectedColor = BrutalColors.Yellow,
                            onClick = { quickRating = star }
                        )
                    }
                }
                OutlinedTextField(
                    value = quickNote,
                    onValueChange = { quickNote = it },
                    label = { Text("Message (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
                BrutalButton(
                    text = "Send Feedback",
                    containerColor = BrutalColors.Lime,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        showQuickFeedbackSheet = false
                        viewModel.submitQuickAppRating(quickRating, quickNote) {
                            Toast.makeText(context, "Feedback submitted! Thank you.", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    // Personal Gemini Try-On Handoff Sheet
    tryOnHandoffOutfit?.let { outfit ->
        val outfitItems = outfit.itemIds.mapNotNull { data.itemsById[it] }
        val prompt = remember(outfit.id, outfit.itemIds) {
            TryOnHandoffHelper.buildOutfitTryOnPrompt(outfit, outfitItems)
        }
        val userPhoto = data.profile.fullBodyImagePaths.firstOrNull { File(it).exists() }
        val garmentPaths = outfitItems.mapNotNull { item ->
            listOf(item.cutoutImagePath, item.originalImagePath).firstOrNull { File(it).exists() }
        }
        val allPaths = listOfNotNull(userPhoto) + garmentPaths.take(4)

        TryOnHandoffBottomSheet(
            title = "Try On: ${outfit.title}",
            subtitle = if (userPhoto == null) {
                "Tip: Add a full-body photo in Studio → My Profile so we attach it automatically."
            } else {
                "Send your photo + outfit pieces to Gemini App/Web for a 100% free Virtual Try-On, then save the photo back here!"
            },
            promptPreview = prompt,
            imageCountLabel = "${allPaths.size} photos ready",
            onShareToGeminiApp = {
                tryOnHandoffOutfit = null
                TryOnHandoffHelper.shareToGeminiApp(context, allPaths, prompt)
            },
            onOpenGeminiWeb = {
                tryOnHandoffOutfit = null
                TryOnHandoffHelper.openGeminiWeb(context, prompt)
            },
            onImportResultImage = {
                pendingImportOutfitId = outfit.id
                tryOnHandoffOutfit = null
                tryOnImportPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDirectApiTryOn = null,
            onDismiss = { tryOnHandoffOutfit = null }
        )
    }

    // Swap Single Garment Piece Sheet — strictly locked to tapped piece's category
    swapTarget?.let { target ->
        val candidates = remember(target, data.allItems) {
            data.allItems.filter {
                it.id != target.oldItem.id &&
                    it.availabilityStatus == "CLEAN" &&
                    it.category == target.oldItem.category
            }
        }
        ModalBottomSheet(
            onDismissRequest = { swapTarget = null },
            containerColor = BrutalColors.Cream
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "SWAP ${target.oldItem.category}: ${target.oldItem.name.uppercase()}",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (candidates.isEmpty()) {
                    Text(
                        "No other clean ${target.oldItem.category.lowercase()} pieces available to swap — add another one in Closet first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrutalColors.MutedText
                    )
                } else {
                    candidates.forEach { cand ->
                        val imgPath = listOf(cand.cutoutImagePath, cand.originalImagePath)
                            .firstOrNull { File(it).exists() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(BrutalColors.White, RoundedCornerShape(6.dp))
                                .border(2.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
                                .clickable {
                                    viewModel.swapOutfitPiece(target.outfit.id, target.oldItem.id, cand.id)
                                    swapTarget = null
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (imgPath != null) {
                                AsyncImage(
                                    model = File(imgPath),
                                    contentDescription = cand.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cand.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${cand.primaryColor} • ${cand.fit} • ${cand.formality.replace('_', ' ')}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BrutalColors.MutedText
                                )
                            }
                            BrutalStatusBadge("SELECT", BrutalColors.Lime)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    state.fullscreenTryOnPath?.let { path ->
        FullscreenTryOnDialog(
            imagePath = path,
            onDismiss = viewModel::closeFullscreenTryOn
        )
    }
}

@Composable
private fun OutfitCard(
    outfit: OutfitEntity,
    items: List<ClothingItemEntity>,
    isHighlighted: Boolean,
    isTryingOn: Boolean,
    hasTryOnImage: Boolean,
    showingTryOn: Boolean,
    onToggleViewMode: (Boolean) -> Unit,
    onSwapItemClick: (ClothingItemEntity) -> Unit,
    onTryOnClick: () -> Unit,
    onOpenFullscreenTryOn: () -> Unit,
    onWearToday: () -> Unit,
    onTogglePin: () -> Unit,
    onShareCard: () -> Unit
) {
    BrutalCard(
        containerColor = if (isHighlighted) BrutalColors.Cream else BrutalColors.White
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = outfit.title.uppercase(),
                    style = MaterialTheme.typography.headlineSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BrutalStatusBadge(text = outfit.occasion, backgroundColor = BrutalColors.Yellow)
                    if (outfit.isPinned) {
                        BrutalStatusBadge(text = "SAVED", backgroundColor = BrutalColors.Lime)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (outfit.isPinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = if (outfit.isPinned) "Unpin outfit" else "Pin outfit",
                        tint = BrutalColors.Black
                    )
                }
                IconButton(onClick = onShareCard, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Share, contentDescription = "Share Outfit Card", tint = BrutalColors.Black)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (hasTryOnImage) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BrutalTagChip(
                    label = "Flat-Lay",
                    selected = !showingTryOn,
                    selectedColor = BrutalColors.Yellow,
                    onClick = { onToggleViewMode(false) }
                )
                BrutalTagChip(
                    label = "Try-On Photo",
                    selected = showingTryOn,
                    selectedColor = BrutalColors.Coral,
                    onClick = { onToggleViewMode(true) }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (showingTryOn && hasTryOnImage) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .border(2.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenFullscreenTryOn)
            ) {
                AsyncImage(
                    model = File(outfit.tryOnImagePath!!),
                    contentDescription = "Virtual Try-On",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .background(BrutalColors.Yellow, RoundedCornerShape(4.dp))
                        .border(2.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ZoomIn, contentDescription = null, modifier = Modifier.size(14.dp), tint = BrutalColors.Black)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ZOOM", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        } else {
            OutfitFlatLayCollage(
                items = items,
                onItemClick = onSwapItemClick
            )
        }

        if (isTryingOn) {
            Spacer(modifier = Modifier.height(10.dp))
            BrutalLoadingCard(
                title = "Generating Virtual Try-On...",
                subtitle = "Dressing your reference photo with these exact pieces",
                accentColor = BrutalColors.Coral
            )
        }

        if (outfit.stylingNotes.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(outfit.stylingNotes, style = MaterialTheme.typography.bodyMedium, color = BrutalColors.MutedText)
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BrutalButton(
                text = "Wear Today",
                icon = Icons.Default.CheckCircle,
                containerColor = BrutalColors.Lime,
                compact = true,
                modifier = Modifier.weight(1f),
                onClick = onWearToday
            )
            BrutalButton(
                text = if (hasTryOnImage) "Try-On Options" else "Try On Me",
                icon = Icons.Default.AutoAwesome,
                containerColor = BrutalColors.Coral,
                compact = true,
                enabled = !isTryingOn,
                modifier = Modifier.weight(1f),
                onClick = onTryOnClick
            )
        }
    }
}

@Composable
private fun FullscreenTryOnDialog(
    imagePath: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 4f)
        offset = if (scale > 1f) offset + panChange else Offset.Zero
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BrutalColors.Black)
        ) {
            AsyncImage(
                model = File(imagePath),
                contentDescription = "Fullscreen Virtual Try-On",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
                    .transformable(state = transformState)
            )
            BrutalButton(
                text = "Close",
                icon = Icons.Default.Close,
                compact = true,
                containerColor = BrutalColors.Yellow,
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            )
        }
    }
}

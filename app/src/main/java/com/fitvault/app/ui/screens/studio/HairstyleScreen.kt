package com.fitvault.app.ui.screens.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.fitvault.app.data.local.db.HairstyleCheckEntity
import com.fitvault.app.domain.model.HairstyleSuggestion
import com.fitvault.app.ui.components.BrutalButton
import com.fitvault.app.ui.components.BrutalCard
import com.fitvault.app.ui.components.BrutalEmptyState
import com.fitvault.app.ui.components.BrutalLoadingCard
import com.fitvault.app.ui.components.BrutalStatusBadge
import com.fitvault.app.ui.components.BrutalTagChip
import com.fitvault.app.ui.components.BrutalTextField
import com.fitvault.app.ui.components.BrutalTopBar
import com.fitvault.app.ui.components.TryOnHandoffBottomSheet
import com.fitvault.app.ui.theme.BrutalColors
import com.fitvault.app.util.DateUtils
import com.fitvault.app.util.TryOnHandoffHelper
import kotlinx.coroutines.launch
import java.io.File

private val DAILY_LIFE_PRESETS = listOf(
    "College & Active",
    "Low-Maintenance (2 min)",
    "Office / Smart Formal",
    "Gym & Sweaty",
    "Creative / Streetwear",
    "Curly / Natural Texture"
)

private data class HairTryOnTarget(
    val check: HairstyleCheckEntity,
    val suggestion: HairstyleSuggestion
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HairstyleScreen(
    viewModel: HairstyleViewModel,
    onOpenCamera: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val checks by viewModel.checks.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()

    var tryOnTarget by remember { mutableStateOf<HairTryOnTarget?>(null) }
    var pendingImportTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var setupExpanded by remember(checks.isEmpty()) { mutableStateOf(checks.isEmpty()) }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 3)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) viewModel.analyzeFromUris(uris)
    }

    val tryOnResultPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val pair = pendingImportTarget
        pendingImportTarget = null
        if (uri != null && pair != null) {
            viewModel.attachTryOnResult(pair.first, pair.second, uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrutalColors.Cream)
    ) {
        BrutalTopBar(
            title = "HAIRSTYLE STUDIO",
            subtitle = "Multi-Angle Scan • Haircut Rater • Try-On",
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
            if (state.error != null) {
                item {
                    BrutalCard(containerColor = BrutalColors.Coral) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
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
                            Text("NEW HAIRSTYLE SCAN", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Age ${state.age} • ${state.dailyLife}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BrutalColors.MutedText
                            )
                        }
                        Icon(
                            imageVector = if (setupExpanded || state.isAnalyzing) {
                                Icons.Default.KeyboardArrowUp
                            } else {
                                Icons.Default.KeyboardArrowDown
                            },
                            contentDescription = "Toggle Scan Setup",
                            tint = BrutalColors.Black
                        )
                    }

                    AnimatedVisibility(visible = setupExpanded || state.isAnalyzing) {
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("YOUR AGE", style = MaterialTheme.typography.labelMedium)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .background(BrutalColors.SoftGrey, RoundedCornerShape(4.dp))
                                            .border(2.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                                            .clickable { viewModel.updateAge(state.age - 1) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Decrease", tint = BrutalColors.Black)
                                    }
                                    Text(
                                        text = "${state.age} yrs",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .background(BrutalColors.Lime, RoundedCornerShape(4.dp))
                                            .border(2.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                                            .clickable { viewModel.updateAge(state.age + 1) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Increase", tint = BrutalColors.Black)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text("DAILY LIFE & MAINTENANCE", style = MaterialTheme.typography.labelMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DAILY_LIFE_PRESETS.forEach { preset ->
                                    BrutalTagChip(
                                        label = preset,
                                        selected = state.dailyLife == preset,
                                        selectedColor = BrutalColors.Yellow,
                                        onClick = { viewModel.selectDailyLife(preset) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            BrutalTextField(
                                value = state.hairNotes,
                                onValueChange = viewModel::updateHairNotes,
                                label = "Hair Notes (Optional)",
                                placeholder = "e.g., wavy hair, sides puff out, wear glasses"
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "Pick 1–3 photos (Front + Side + Top) — analysis starts automatically!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BrutalColors.MutedText
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (state.isAnalyzing) {
                                BrutalLoadingCard(
                                    title = "Analyzing Face Shape & Hair...",
                                    subtitle = "Rating current cut and crafting 4 swipeable styles for age ${state.age}",
                                    accentColor = BrutalColors.Lime
                                )
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    BrutalButton(
                                        text = "Cam (1–3)",
                                        icon = Icons.Default.CameraAlt,
                                        containerColor = BrutalColors.Coral,
                                        modifier = Modifier.weight(1f),
                                        onClick = onOpenCamera
                                    )
                                    BrutalButton(
                                        text = "Gallery (1–3)",
                                        icon = Icons.Default.PhotoLibrary,
                                        containerColor = BrutalColors.Yellow,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            multiPhotoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                    )
                                }
                                val validProfilePhotos = profile.fullBodyImagePaths.filter { File(it).exists() }
                                if (validProfilePhotos.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    BrutalButton(
                                        text = "Scan Saved Profile Photo(s) (${validProfilePhotos.size})",
                                        icon = Icons.Default.Person,
                                        compact = true,
                                        containerColor = BrutalColors.Lime,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { viewModel.analyzeFromProfilePhotos(validProfilePhotos) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (checks.isEmpty() && !state.isAnalyzing) {
                item {
                    BrutalEmptyState(
                        title = "Find Your Best Haircut",
                        body = "Upload 1–3 front/side/top photos to detect your face shape, rate your current haircut (/10), swipe through 4 tailored cuts with barber notes, and try them on using Gemini.",
                        accentColor = BrutalColors.Lilac
                    )
                }
            } else {
                items(checks, key = { it.id }) { check ->
                    val suggestions = remember(check.id, check.suggestionsJson) {
                        viewModel.decodeSuggestions(check.suggestionsJson)
                    }
                    HairstyleCheckResultCard(
                        check = check,
                        suggestions = suggestions,
                        onTryOnSuggestion = { sug -> tryOnTarget = HairTryOnTarget(check, sug) },
                        onShareCard = { viewModel.shareCheckCard(context, check) },
                        onDelete = { viewModel.deleteCheck(check) }
                    )
                }
            }
        }
    }

    tryOnTarget?.let { target ->
        val prompt = remember(target.suggestion.id) {
            target.suggestion.tryOnPrompt.ifBlank {
                TryOnHandoffHelper.buildHairstyleTryOnPrompt(
                    hairstyleName = target.suggestion.name,
                    barberInstructions = target.suggestion.barberInstructions,
                    faceShape = target.check.faceShape
                )
            }
        }
        val paths = (listOf(target.check.imagePath) + target.check.imagePaths)
            .distinct()
            .filter { File(it).exists() }
            .take(3)

        TryOnHandoffBottomSheet(
            title = "Try Hairstyle: ${target.suggestion.name}",
            subtitle = "Share your face photo(s) + prompt to Personal Gemini App or Gemini Web to preview this haircut for free, then save the result photo back here!",
            promptPreview = prompt,
            imageCountLabel = "${paths.size} photo(s) ready",
            onShareToGeminiApp = {
                tryOnTarget = null
                TryOnHandoffHelper.shareToGeminiApp(context, paths, prompt)
            },
            onOpenGeminiWeb = {
                tryOnTarget = null
                TryOnHandoffHelper.openGeminiWeb(context, prompt)
            },
            onImportResultImage = {
                pendingImportTarget = target.check.id to target.suggestion.id
                tryOnTarget = null
                tryOnResultPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDirectApiTryOn = null,
            onDismiss = { tryOnTarget = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HairstyleCheckResultCard(
    check: HairstyleCheckEntity,
    suggestions: List<HairstyleSuggestion>,
    onTryOnSuggestion: (HairstyleSuggestion) -> Unit,
    onShareCard: () -> Unit,
    onDelete: () -> Unit
) {
    val allPhotos = remember(check.id) {
        (listOf(check.imagePath) + check.imagePaths).distinct().filter { File(it).exists() }
    }
    val pagerState = rememberPagerState(pageCount = { suggestions.size.coerceAtLeast(1) })
    val scope = rememberCoroutineScope()

    BrutalCard(containerColor = BrutalColors.White) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                BrutalStatusBadge(
                    text = "CUT ${check.currentHaircutScore}/10",
                    backgroundColor = if (check.currentHaircutScore >= 8) BrutalColors.Lime else BrutalColors.Yellow
                )
                BrutalStatusBadge(
                    text = check.faceShape.uppercase(),
                    backgroundColor = BrutalColors.Lilac
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onShareCard) {
                    Icon(Icons.Default.Share, contentDescription = "Share Card", tint = BrutalColors.Black)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = BrutalColors.Black)
                }
            }
        }

        Text(
            text = "${check.hairTypeAndDensity} • Age ${check.age} • ${check.dailyLife}",
            style = MaterialTheme.typography.bodyMedium,
            color = BrutalColors.MutedText
        )
        Text(
            text = DateUtils.formatTimestampShort(check.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = BrutalColors.MutedText
        )

        if (allPhotos.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                allPhotos.forEachIndexed { i, path ->
                    AsyncImage(
                        model = File(path),
                        contentDescription = "Angle ${i + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .height(if (allPhotos.size == 1) 210.dp else 130.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .border(2.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("CURRENT CUT VERDICT", style = MaterialTheme.typography.labelMedium)
        Text(check.currentHaircutVerdict, style = MaterialTheme.typography.bodyLarge)

        if (check.whatsWorking.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("WHAT'S WORKING", style = MaterialTheme.typography.labelMedium)
            check.whatsWorking.forEach { w ->
                Text("✓ $w", style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (check.quickGroomingTweaks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BrutalColors.Yellow, RoundedCornerShape(4.dp))
                    .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                    .padding(8.dp)
            ) {
                Column {
                    Text("QUICK TWEAKS", style = MaterialTheme.typography.labelMedium)
                    check.quickGroomingTweaks.forEach { t ->
                        Text("→ $t", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        if (suggestions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RECOMMENDED CUTS (${pagerState.currentPage + 1}/${suggestions.size})",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "SWIPE ↔",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrutalColors.MutedText
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestions.forEachIndexed { idx, _ ->
                    BrutalTagChip(
                        label = "Cut #${idx + 1}",
                        selected = pagerState.currentPage == idx,
                        selectedColor = BrutalColors.Lime,
                        onClick = { scope.launch { pagerState.animateScrollToPage(idx) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalPager(
                state = pagerState,
                pageSpacing = 10.dp,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val sug = suggestions[page]
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BrutalColors.Cream, RoundedCornerShape(8.dp))
                        .border(2.5.dp, BrutalColors.Black, RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Badges cleanly wrapped in FlowRow so title NEVER gets squeezed vertically
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BrutalStatusBadge("OPTION #${page + 1}", BrutalColors.Yellow)
                            if (sug.dailyMaintenanceNote.isNotBlank()) {
                                BrutalStatusBadge(sug.dailyMaintenanceNote, BrutalColors.Lime)
                            }
                        }

                        // Full-width crisp bold title
                        Text(
                            text = sug.name.uppercase(),
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = sug.whyItFitsFaceAndAge,
                            style = MaterialTheme.typography.bodyMedium
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BrutalColors.White, RoundedCornerShape(6.dp))
                                .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
                                .padding(8.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("BARBER INSTRUCTIONS", style = MaterialTheme.typography.labelMedium)
                                Text(sug.barberInstructions, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BrutalColors.Lilac, RoundedCornerShape(6.dp))
                                .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "PRODUCTS: ${sug.stylingProducts}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        val previewPath = sug.savedTryOnImagePath?.takeIf { File(it).exists() }
                        if (previewPath != null) {
                            AsyncImage(
                                model = File(previewPath),
                                contentDescription = "${sug.name} try-on",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(2.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
                            )
                        }

                        BrutalButton(
                            text = if (previewPath != null) "Try-On / Update Photo" else "Try On Me",
                            icon = Icons.Default.AutoAwesome,
                            compact = true,
                            containerColor = BrutalColors.Coral,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onTryOnSuggestion(sug) }
                        )
                    }
                }
            }
        }
    }
}

package com.fitvault.app.ui.screens.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.fitvault.app.data.local.db.MirrorCheckEntity
import com.fitvault.app.ui.components.BrutalButton
import com.fitvault.app.ui.components.BrutalCard
import com.fitvault.app.ui.components.BrutalEmptyState
import com.fitvault.app.ui.components.BrutalLoadingCard
import com.fitvault.app.ui.components.BrutalStatusBadge
import com.fitvault.app.ui.components.BrutalTextField
import com.fitvault.app.ui.components.BrutalTopBar
import com.fitvault.app.ui.theme.BrutalColors
import com.fitvault.app.util.DateUtils
import java.io.File

@Composable
fun MirrorCheckScreen(
    viewModel: MirrorCheckViewModel,
    onOpenCamera: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val checks by viewModel.checks.collectAsStateWithLifecycle()

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) viewModel.analyzePhoto(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrutalColors.Cream)
    ) {
        BrutalTopBar(
            title = "MIRROR CHECK",
            subtitle = "Fit Scorecard & Instant Tweaks",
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
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = BrutalColors.Black)
                            }
                        }
                    }
                }
            }

            item {
                BrutalCard(containerColor = BrutalColors.White) {
                    BrutalTextField(
                        value = state.occasion,
                        onValueChange = viewModel::updateOccasion,
                        label = "Occasion (Optional)",
                        placeholder = "e.g., Date night, College presentation, Party"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (state.isRating) {
                        BrutalLoadingCard(
                            title = "Rating Your Fit...",
                            subtitle = "Checking silhouette, color harmony & undertone match",
                            accentColor = BrutalColors.Coral
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BrutalButton(
                                text = "Snap Mirror",
                                icon = Icons.Default.CameraAlt,
                                containerColor = BrutalColors.Coral,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenCamera
                            )
                            BrutalButton(
                                text = "From Gallery",
                                icon = Icons.Default.PhotoLibrary,
                                containerColor = BrutalColors.Yellow,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    picker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            if (checks.isEmpty() && !state.isRating) {
                item {
                    BrutalEmptyState(
                        title = "Instant Outfit Check",
                        body = "Snap a mirror selfie right before heading out. Get an honest score out of 10, color harmony check, and 2–3 instant tweaks.",
                        accentColor = BrutalColors.Yellow
                    )
                }
            } else {
                items(checks, key = { it.id }) { check ->
                    MirrorCheckCard(
                        check = check,
                        onShareCard = { viewModel.shareCheckCard(context, check) },
                        onDelete = { viewModel.deleteCheck(check) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MirrorCheckCard(
    check: MirrorCheckEntity,
    onShareCard: () -> Unit,
    onDelete: () -> Unit
) {
    BrutalCard(containerColor = BrutalColors.White) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BrutalStatusBadge(
                    text = "FIT ${check.overallScore}/10",
                    backgroundColor = if (check.overallScore >= 8) BrutalColors.Lime else BrutalColors.Yellow
                )
                BrutalStatusBadge(
                    text = "COLOR ${check.colorHarmonyScore}/10",
                    backgroundColor = BrutalColors.Lilac
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    DateUtils.formatTimestampShort(check.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = BrutalColors.MutedText
                )
                IconButton(onClick = onShareCard) {
                    Icon(Icons.Default.Share, contentDescription = "Share Card", tint = BrutalColors.Black)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = BrutalColors.Black)
                }
            }
        }

        if (!check.occasion.isNullOrBlank()) {
            Text("Occasion: ${check.occasion}", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
        }

        if (File(check.imagePath).exists()) {
            AsyncImage(
                model = File(check.imagePath),
                contentDescription = "Mirror Check",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .border(2.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        Text(check.summaryFeedback, style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(BrutalColors.SoftGrey, RoundedCornerShape(4.dp))
                .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                .padding(8.dp)
        ) {
            Column {
                Text("PROPORTIONS VERDICT", style = MaterialTheme.typography.labelMedium)
                Text(check.proportionVerdict, style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (check.whatsWorking.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("WHAT'S WORKING", style = MaterialTheme.typography.labelMedium)
            check.whatsWorking.forEach { bullet ->
                Text("✓ $bullet", style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (check.instantTweaks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BrutalColors.Yellow, RoundedCornerShape(4.dp))
                    .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                    .padding(8.dp)
            ) {
                Column {
                    Text("INSTANT TWEAKS", style = MaterialTheme.typography.labelMedium)
                    check.instantTweaks.forEach { tweak ->
                        Text("→ $tweak", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

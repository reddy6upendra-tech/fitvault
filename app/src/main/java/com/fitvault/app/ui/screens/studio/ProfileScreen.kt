package com.fitvault.app.ui.screens.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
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
import com.fitvault.app.ui.components.BrutalStatusBadge
import com.fitvault.app.ui.components.BrutalTagChip
import com.fitvault.app.ui.components.BrutalTextField
import com.fitvault.app.ui.components.BrutalTopBar
import com.fitvault.app.ui.theme.BrutalColors
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onOpenCamera: () -> Unit,
    onBack: () -> Unit
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var nameInput by remember(profile.displayName) { mutableStateOf(profile.displayName) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 3)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) viewModel.addPhotos(uris)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrutalColors.Cream)
    ) {
        BrutalTopBar(
            title = "BODY & SKIN DNA",
            subtitle = "Reference Photos & Flattering Palette",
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
                            Text(state.error.orEmpty(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = viewModel::clearNotices) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = BrutalColors.Black)
                            }
                        }
                    }
                }
            }
            if (state.message != null) {
                item {
                    BrutalCard(containerColor = BrutalColors.Lime) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(state.message.orEmpty(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = viewModel::clearNotices) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = BrutalColors.Black)
                            }
                        }
                    }
                }
            }

            item {
                BrutalCard(containerColor = BrutalColors.White) {
                    Text("REFERENCE PHOTOS (${profile.fullBodyImagePaths.size}/3)", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Primary full-body photo is also used for Virtual Try-On.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrutalColors.MutedText
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BrutalButton(
                            text = "Gallery",
                            icon = Icons.Default.PhotoLibrary,
                            compact = true,
                            containerColor = BrutalColors.Yellow,
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        )
                        BrutalButton(
                            text = "Camera",
                            icon = Icons.Default.CameraAlt,
                            compact = true,
                            containerColor = BrutalColors.Lilac,
                            onClick = onOpenCamera,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (profile.fullBodyImagePaths.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            profile.fullBodyImagePaths.forEach { path ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(130.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(2.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
                                ) {
                                    AsyncImage(
                                        model = File(path),
                                        contentDescription = "Profile photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(22.dp)
                                            .background(BrutalColors.Coral, RoundedCornerShape(4.dp))
                                            .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                                            .clickable { viewModel.removePhoto(path) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove", tint = BrutalColors.Black, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    if (state.isScanning) {
                        BrutalLoadingCard(
                            title = "Evaluating Your Portraits...",
                            subtitle = "Measuring skin tone, contrast & face proportions offline",
                            accentColor = BrutalColors.Lilac
                        )
                    } else {
                        BrutalButton(
                            text = "Re-Evaluate My Photos",
                            icon = Icons.Default.AutoAwesome,
                            enabled = profile.fullBodyImagePaths.isNotEmpty(),
                            containerColor = BrutalColors.Lime,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { viewModel.rescanProfile("Balanced Proportions") }
                        )
                    }
                }
            }

            if (profile.skinUndertone.isNotBlank() || profile.bestColors.isNotEmpty() || profile.flatteringSilhouettes.isNotEmpty()) {
                item {
                    BrutalCard(containerColor = BrutalColors.White) {
                        if (profile.seasonalPalette.isNotBlank() || profile.faceShape.isNotBlank()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (profile.seasonalPalette.isNotBlank()) {
                                    BrutalStatusBadge(profile.seasonalPalette, BrutalColors.Lilac)
                                }
                                if (profile.faceShape.isNotBlank()) {
                                    BrutalStatusBadge("${profile.faceShape} Face", BrutalColors.Yellow)
                                }
                                BrutalStatusBadge("${profile.fitPreference} Fit", BrutalColors.Lime)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        if (profile.bestColors.isNotEmpty()) {
                            Text("BEST POWER COLORS", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                profile.bestColors.forEach { BrutalColorSwatch(it) }
                            }
                        }
                        if (profile.colorsToAvoid.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("COLORS TO AVOID", style = MaterialTheme.typography.labelMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                profile.colorsToAvoid.forEach { BrutalStatusBadge(it, BrutalColors.SoftGrey) }
                            }
                        }
                        if (profile.flatteringSilhouettes.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("FLATTERING SILHOUETTES", style = MaterialTheme.typography.labelMedium)
                            profile.flatteringSilhouettes.forEach { tip ->
                                Text("• $tip", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            item {
                BrutalCard(containerColor = BrutalColors.White) {
                    BrutalTextField(
                        value = nameInput,
                        onValueChange = {
                            nameInput = it
                            viewModel.updateDisplayName(it)
                        },
                        label = "Your First Name",
                        placeholder = "e.g., Arjun"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("STYLE PREFERENCE", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Men", "Women", "Unisex").forEach { g ->
                            BrutalTagChip(
                                label = g,
                                selected = profile.styleGender == g,
                                selectedColor = BrutalColors.Yellow,
                                onClick = { viewModel.selectStyleGender(g) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("AGE GROUP", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Teen (<18)", "18–25", "26–35", "36+").forEach { age ->
                            BrutalTagChip(
                                label = age,
                                selected = profile.ageGroup == age,
                                selectedColor = BrutalColors.Yellow,
                                onClick = { viewModel.selectAgeGroup(age) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("TARGET AESTHETICS", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppConfig.DEFAULT_AESTHETICS.forEach { aes ->
                            BrutalTagChip(
                                label = aes,
                                selected = profile.targetAesthetics.contains(aes),
                                selectedColor = BrutalColors.Yellow,
                                onClick = { viewModel.toggleAesthetic(aes) }
                            )
                        }
                    }
                }
            }
        }
    }
}

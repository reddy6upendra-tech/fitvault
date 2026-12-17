package com.fitvault.app.ui.screens.onboarding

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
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

private val SIMPLE_ONBOARDING_NOTE = "Crinkle analyzes your portraits and clothes directly on your phone. Your photos never leave your device."

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onOpenCamera: () -> Unit,
    onFinished: () -> Unit
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var nameText by remember(profile.displayName) { mutableStateOf(profile.displayName) }

    val photoPicker = rememberLauncherForActivityResult(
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
            title = "CRINKLE",
            subtitle = "Offline Editorial Lookbook • Zero Login Needed",
            actions = {
                BrutalButton(
                    text = "Skip",
                    compact = true,
                    containerColor = BrutalColors.White,
                    onClick = { viewModel.completeOnboarding(onFinished) }
                )
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Crisp 3-step indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("1. About You", "2. 3 Photos", "3. Style DNA").forEachIndexed { idx, label ->
                    BrutalTagChip(
                        label = label,
                        selected = state.step == idx,
                        selectedColor = BrutalColors.Lime,
                        onClick = { viewModel.setStep(idx) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (state.error != null) {
                BrutalCard(containerColor = BrutalColors.Coral) {
                    Text(state.error.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (state.statusBanner != null) {
                BrutalCard(containerColor = BrutalColors.Lime) {
                    Text(state.statusBanner.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                }
            }

            when (state.step) {
                0 -> {
                    BrutalCard(containerColor = BrutalColors.Yellow) {
                        Text("NO LOGIN • NO API KEY • 100% PRIVATE", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            SIMPLE_ONBOARDING_NOTE,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    BrutalCard(containerColor = BrutalColors.White) {
                        BrutalTextField(
                            value = nameText,
                            onValueChange = {
                                nameText = it
                                viewModel.updateDisplayName(it)
                            },
                            label = "Your First Name (Optional)",
                            placeholder = "e.g., Arjun"
                        )

                        Spacer(modifier = Modifier.height(14.dp))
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

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("AGE GROUP", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("DAILY STYLE VIBES", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppConfig.DEFAULT_AESTHETICS.forEach { aesthetic ->
                                BrutalTagChip(
                                    label = aesthetic,
                                    selected = profile.targetAesthetics.contains(aesthetic),
                                    selectedColor = BrutalColors.Lime,
                                    onClick = { viewModel.toggleAesthetic(aesthetic) }
                                )
                            }
                        }
                    }

                    BrutalButton(
                        text = "Next: Take / Pick 3 Photos",
                        onClick = { viewModel.setStep(1) },
                        containerColor = BrutalColors.Lime,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                1 -> {
                    BrutalCard(containerColor = BrutalColors.White) {
                        Text("ADD UP TO 3 PHOTOS (${profile.fullBodyImagePaths.size}/3)", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Pick or snap 1 natural-light selfie + 1 front full-body photo + 1 extra pose. We evaluate your skin undertone, contrast, and best colors offline.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BrutalColors.MutedText
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BrutalButton(
                                text = "Gallery (1–3)",
                                icon = Icons.Default.PhotoLibrary,
                                containerColor = BrutalColors.Yellow,
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                            BrutalButton(
                                text = "Camera (1–3)",
                                icon = Icons.Default.CameraAlt,
                                containerColor = BrutalColors.Lilac,
                                onClick = onOpenCamera,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (profile.fullBodyImagePaths.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                profile.fullBodyImagePaths.forEach { path ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(140.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .border(2.5.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
                                    ) {
                                        AsyncImage(
                                            model = File(path),
                                            contentDescription = "User photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(24.dp)
                                                .background(BrutalColors.Coral, RoundedCornerShape(4.dp))
                                                .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                                                .clickable { viewModel.removePhoto(path) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Remove",
                                                tint = BrutalColors.Black,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.isScanning) {
                        BrutalLoadingCard(
                            title = "Evaluating Your Style Profile...",
                            subtitle = "Measuring skin undertone, contrast & best palette on-device",
                            accentColor = BrutalColors.Lilac
                        )
                    } else {
                        BrutalButton(
                            text = "Evaluate My 3 Photos",
                            icon = Icons.Default.AutoAwesome,
                            enabled = profile.fullBodyImagePaths.isNotEmpty(),
                            containerColor = BrutalColors.Lime,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = viewModel::scanProfile
                        )
                    }
                }

                2 -> {
                    if (profile.skinUndertone.isBlank()) {
                        BrutalCard(containerColor = BrutalColors.Yellow) {
                            Text("NO EVALUATION YET", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Go back to Step 2 and add 1–3 photos, or enter Crinkle now and scan later from Studio → My Profile.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        val greeting = profile.displayName.trim()
                            .takeIf { it.isNotEmpty() }
                            ?.let { "${it.uppercase()}'S STYLE DNA" }
                            ?: "YOUR STYLE DNA"

                        BrutalCard(containerColor = BrutalColors.Lilac) {
                            Text(greeting, style = MaterialTheme.typography.headlineSmall)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(profile.aiStyleSummary, style = MaterialTheme.typography.bodyMedium)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BrutalCard(
                                modifier = Modifier.weight(1f),
                                containerColor = BrutalColors.White
                            ) {
                                Text("SEASON & UNDERTONE", style = MaterialTheme.typography.labelMedium)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    profile.seasonalPalette.ifBlank { profile.skinUndertone },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    "${profile.skinUndertone} • ${profile.skinDepthAndContrast}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BrutalColors.MutedText
                                )
                            }
                            BrutalCard(
                                modifier = Modifier.weight(1f),
                                containerColor = BrutalColors.White
                            ) {
                                Text("FACE & PROPORTIONS", style = MaterialTheme.typography.labelMedium)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    profile.faceShape.takeIf { it.isNotBlank() }?.let { "$it Face" }
                                        ?: profile.bodyShapeAndProportions,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    "${profile.bodyShapeAndProportions} • ${profile.fitPreference} Fit",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BrutalColors.MutedText
                                )
                            }
                        }

                        BrutalCard(containerColor = BrutalColors.White) {
                            Text("BEST POWER COLORS", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                profile.bestColors.forEach { colorName ->
                                    BrutalColorSwatch(colorName = colorName)
                                }
                            }
                            if (profile.colorsToAvoid.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("COLORS TO SKIP", style = MaterialTheme.typography.labelMedium)
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    profile.colorsToAvoid.forEach { c ->
                                        BrutalStatusBadge(text = c, backgroundColor = BrutalColors.SoftGrey)
                                    }
                                }
                            }
                        }

                        BrutalCard(containerColor = BrutalColors.Yellow) {
                            Text("FLATTERING CUTS", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            profile.flatteringSilhouettes.forEach { tip ->
                                Text("• $tip", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    BrutalButton(
                        text = "Enter Crinkle",
                        containerColor = BrutalColors.Lime,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { viewModel.completeOnboarding(onFinished) }
                    )
                }
            }
        }
    }
}

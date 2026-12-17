package com.fitvault.app.ui.screens.studio

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitvault.app.BuildConfig
import com.fitvault.app.data.pro.ProManager
import com.fitvault.app.ui.components.BrutalButton
import com.fitvault.app.ui.components.BrutalCard
import com.fitvault.app.ui.components.BrutalStatusBadge
import com.fitvault.app.ui.components.BrutalTagChip
import com.fitvault.app.ui.components.BrutalTextField
import com.fitvault.app.ui.components.BrutalTopBar
import com.fitvault.app.ui.components.CrinkleProSheet
import com.fitvault.app.ui.theme.BrutalColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    profileViewModel: ProfileViewModel,
    proManager: ProManager,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenPacking: () -> Unit
) {
    val context = LocalContext.current
    val profile by profileViewModel.profile.collectAsStateWithLifecycle()
    val state by profileViewModel.uiState.collectAsStateWithLifecycle()
    val proState by proManager.proState.collectAsStateWithLifecycle()
    var showFeedbackSheet by remember { mutableStateOf(false) }
    var showProSheet by remember { mutableStateOf(false) }
    var proHighlight by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrutalColors.Cream)
    ) {
        BrutalTopBar(
            title = "STUDIO",
            subtitle = "My Style Profile & App Settings"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                val proBadge = if (proState.isPro) {
                    "ACTIVE • ${proState.plan.uppercase().ifBlank { "PRO" }}"
                } else {
                    "UPGRADE"
                }
                StudioHubCard(
                    title = if (proState.isPro) "Crinkle Pro Active" else "Unlock Crinkle Pro",
                    subtitle = if (proState.isPro) {
                        "Weekly Planner, Unlimited Saved Looks, Closet Gap Calculator, Trip Capsule, Insights & .zip Backup unlocked."
                    } else {
                        "Weekly Outfit Planner, Closet Gap Calculator, Trip Capsule, Wear Insights & .zip Backup (100% offline)."
                    },
                    badgeText = proBadge,
                    accentColor = if (proState.isPro) BrutalColors.Lime else BrutalColors.Yellow,
                    icon = Icons.Default.Star,
                    onClick = {
                        proHighlight = null
                        showProSheet = true
                    }
                )
            }

            item {
                StudioHubCard(
                    title = "Closet Gap & Missing Pieces ★",
                    subtitle = "Spot missing essentials that unlock new outfits from clothes you already own.",
                    badgeText = if (proState.isPro) "PRO UNLOCKED" else "PRO",
                    accentColor = BrutalColors.Coral,
                    icon = Icons.Default.Star,
                    onClick = {
                        if (proState.isPro) {
                            onOpenShop()
                        } else {
                            proHighlight = "Upgrade to Crinkle Pro to unlock the full Closet Gap & Missing-Piece Calculator!"
                            showProSheet = true
                        }
                    }
                )
            }

            item {
                StudioHubCard(
                    title = "Trip & Packing Capsule ★",
                    subtitle = "Pick days & weather to pack the smallest mix-and-match capsule from your closet.",
                    badgeText = if (proState.isPro) "PRO UNLOCKED" else "PRO",
                    accentColor = BrutalColors.Lilac,
                    icon = Icons.Default.Star,
                    onClick = {
                        if (proState.isPro) {
                            onOpenPacking()
                        } else {
                            proHighlight = "Upgrade to Crinkle Pro to unlock the offline Trip & Packing Capsule builder!"
                            showProSheet = true
                        }
                    }
                )
            }

            item {
                val badgeList = listOfNotNull(
                    profile.seasonalPalette.takeIf { it.isNotBlank() }?.uppercase(),
                    profile.faceShape.takeIf { it.isNotBlank() }?.let { "${it.uppercase()} FACE" },
                    if (profile.skinUndertone.isNotBlank()) "${profile.fullBodyImagePaths.size} PHOTOS" else null
                )
                val profileBadge = if (badgeList.isNotEmpty()) badgeList.joinToString(" • ") else "SCAN NEEDED"
                StudioHubCard(
                    title = "My Style Profile",
                    subtitle = "3-photo Style DNA (${profile.fitPreference} fit), face framing, power colors & personal routine.",
                    badgeText = profileBadge,
                    accentColor = BrutalColors.Lilac,
                    icon = Icons.Default.Person,
                    onClick = onOpenProfile
                )
            }

            item {
                val timeStr = String.format(
                    Locale.getDefault(),
                    "%02d:%02d",
                    profile.notificationHour,
                    profile.notificationMinute
                )
                StudioHubCard(
                    title = "Settings & Rules",
                    subtitle = "Weather location (${profile.manualCityName ?: "GPS"}), anti-repeat cooldown days & morning alert ($timeStr).",
                    badgeText = "PREFERENCES",
                    accentColor = BrutalColors.Yellow,
                    icon = Icons.Default.Settings,
                    onClick = onOpenSettings
                )
            }

            item {
                StudioHubCard(
                    title = "Send App Feedback",
                    subtitle = "Report closet detection misses, request new features, or rate your daily outfits.",
                    badgeText = "FEEDBACK",
                    accentColor = BrutalColors.Lime,
                    icon = Icons.Default.ChatBubbleOutline,
                    onClick = {
                        profileViewModel.clearNotices()
                        showFeedbackSheet = true
                    }
                )
            }

            item {
                BrutalCard(containerColor = BrutalColors.White) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("CRINKLE v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "100% Offline Core • Photos never leave your phone",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BrutalColors.MutedText
                            )
                        }
                        BrutalButton(
                            text = "Quick Guide",
                            icon = Icons.AutoMirrored.Filled.HelpOutline,
                            compact = true,
                            containerColor = BrutalColors.Lime,
                            onClick = onOpenGuide
                        )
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

    if (showFeedbackSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var rating by remember { mutableIntStateOf(5) }
        var msg by remember { mutableStateOf("") }

        val ratingCaption = when (rating) {
            1 -> "Needs Work"
            2 -> "Below Expectations"
            3 -> "Okay So Far"
            4 -> "Really Good"
            else -> "Loved It!"
        }

        ModalBottomSheet(
            onDismissRequest = { showFeedbackSheet = false },
            sheetState = sheetState,
            containerColor = BrutalColors.Cream
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "RATE CRINKLE",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "How has your wardrobe & outfit styling experience been?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrutalColors.MutedText,
                    modifier = Modifier.fillMaxWidth()
                )

                if (state.feedbackStatus != null) {
                    BrutalCard(containerColor = BrutalColors.Lime, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(state.feedbackStatus.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                            BrutalButton(
                                text = "Send via Email / Share",
                                icon = Icons.Default.Email,
                                compact = true,
                                containerColor = BrutalColors.White,
                                onClick = {
                                    val shareBody = buildString {
                                        appendLine("Crinkle v${BuildConfig.VERSION_NAME} Feedback ($rating/5 stars)")
                                        if (msg.isNotBlank()) appendLine("Note: ${msg.trim()}")
                                    }
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Crinkle v${BuildConfig.VERSION_NAME} Feedback ($rating★)")
                                        putExtra(Intent.EXTRA_TEXT, shareBody)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Send Crinkle Feedback"))
                                }
                            )
                        }
                    }
                }
                if (state.error != null) {
                    BrutalCard(containerColor = BrutalColors.Coral, modifier = Modifier.fillMaxWidth()) {
                        Text(state.error.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    }
                }

                // Polished 5-Star Selector
                BrutalCard(containerColor = BrutalColors.White, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            (1..5).forEach { star ->
                                val filled = star <= rating
                                val starScale by animateFloatAsState(
                                    targetValue = if (star == rating) 1.16f else 1f,
                                    animationSpec = tween(160),
                                    label = "starScale"
                                )
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .scale(starScale)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (filled) BrutalColors.Yellow else BrutalColors.Cream)
                                        .border(
                                            1.dp,
                                            if (filled) BrutalColors.GoldStar else BrutalColors.Hairline,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable { rating = star },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (filled) Icons.Default.Star else Icons.Outlined.StarOutline,
                                        contentDescription = "$star stars",
                                        tint = if (filled) BrutalColors.GoldStar else BrutalColors.MutedText.copy(alpha = 0.55f),
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "$rating / 5  •  $ratingCaption",
                            style = MaterialTheme.typography.titleSmall,
                            color = BrutalColors.Black
                        )
                    }
                }

                BrutalTextField(
                    value = msg,
                    onValueChange = { msg = it },
                    label = "Message (Optional)",
                    placeholder = "Share what you love or what we should improve...",
                    singleLine = false,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                BrutalButton(
                    text = if (state.isSendingFeedback) "Sending..." else "Send Feedback",
                    icon = Icons.AutoMirrored.Filled.Send,
                    enabled = !state.isSendingFeedback,
                    containerColor = BrutalColors.Lime,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        profileViewModel.submitAppFeedback(rating, "General", msg, "") { toastMsg ->
                            Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                            showFeedbackSheet = false
                        }
                    }
                )
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun StudioHubCard(
    title: String,
    subtitle: String,
    badgeText: String,
    accentColor: Color,
    icon: ImageVector,
    onClick: () -> Unit
) {
    BrutalCard(
        containerColor = BrutalColors.White,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(accentColor, RoundedCornerShape(6.dp))
                    .border(2.5.dp, BrutalColors.Black, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = BrutalColors.Black, modifier = Modifier.size(28.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                BrutalStatusBadge(text = badgeText, backgroundColor = accentColor)
                Spacer(modifier = Modifier.height(6.dp))
                Text(title.uppercase(), style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = BrutalColors.MutedText)
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = BrutalColors.Black,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

package com.fitvault.app.ui.screens.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.fitvault.app.ui.components.BrutalButton
import com.fitvault.app.ui.components.BrutalCard
import com.fitvault.app.ui.components.BrutalStatusBadge
import com.fitvault.app.ui.components.BrutalTagChip
import com.fitvault.app.ui.components.BrutalTopBar
import com.fitvault.app.ui.navigation.Routes
import com.fitvault.app.ui.theme.BrutalColors

private data class GuideStep(
    val stepNumber: Int,
    val topic: String,
    val badge: String,
    val title: String,
    val whatToDo: List<String>,
    val proTip: String,
    val accentColor: Color,
    val icon: ImageVector,
    val actionLabel: String,
    val targetRoute: String
)

@Composable
fun AppGuideScreen(
    onNavigateToRoute: (String) -> Unit,
    onBack: () -> Unit
) {
    val topics = listOf("All", "Profile & Closet", "Fit & Try-On", "Log & Rules")
    var selectedTopic by remember { mutableStateOf("All") }

    val allSteps = remember {
        listOf(
            GuideStep(
                stepNumber = 1,
                topic = "Profile & Closet",
                badge = "STEP 1 • STYLE DNA",
                title = "Evaluate Your 3 Photos",
                whatToDo = listOf(
                    "Open Studio → My Style Profile and upload up to 3 natural-light photos (face selfie + full-body standing).",
                    "Tap Evaluate My 3 Photos — Crinkle analyzes your skin undertone, contrast & best palette 100% offline.",
                    "Pick your Style Preference (Men / Women / Unisex) and Vibes."
                ),
                proTip = "Your primary full-body photo is also reused automatically when using Free Try-On.",
                accentColor = BrutalColors.Lilac,
                icon = Icons.Default.Person,
                actionLabel = "Open My Profile",
                targetRoute = Routes.STUDIO_PROFILE
            ),
            GuideStep(
                stepNumber = 2,
                topic = "Profile & Closet",
                badge = "STEP 2 • WARDROBE",
                title = "Upload & Segregate Your Closet",
                whatToDo = listOf(
                    "Open CLOSET and tap + Add → Bulk Gallery Import (up to 20 items) or Camera.",
                    "Crinkle removes messy backgrounds cleanly on-device and tags clothing categories and colors automatically.",
                    "Use the Just Imported bar (or tap the category pill on any card) for 1-tap category tweaks."
                ),
                proTip = "Tap the green Check icon on any card to move worn clothes into Laundry, or Wash All Laundry in 1 tap.",
                accentColor = BrutalColors.Yellow,
                icon = Icons.Default.Checkroom,
                actionLabel = "Go to Closet",
                targetRoute = Routes.CLOSET
            ),
            GuideStep(
                stepNumber = 3,
                topic = "Fit & Try-On",
                badge = "STEP 3 • DAILY FIT",
                title = "Generate Today's Fit & Free Try-On",
                whatToDo = listOf(
                    "In FIT, choose an Occasion (College Daily, Date Night, Party, Formal) and tap Generate Outfits.",
                    "Tap Shuffle New Outfits anytime for fresh combinations—it never gets stuck on the same 3 looks.",
                    "Tap any item tile inside an outfit collage to swap a single piece without regenerating.",
                    "Tap Try On Me → Open Gemini App to preview the outfit on your photo for free, then save the result back!"
                ),
                proTip = "Tap the Bookmark icon on favorite outfits to keep them pinned above future generations.",
                accentColor = BrutalColors.Lime,
                icon = Icons.Default.AutoAwesome,
                actionLabel = "Go to Fit",
                targetRoute = Routes.FIT
            ),
            GuideStep(
                stepNumber = 4,
                topic = "Log & Rules",
                badge = "STEP 4 • CALENDAR",
                title = "Track Outfits & Cooldown Rules",
                whatToDo = listOf(
                    "Tap Wear Today on any outfit card to save it to today's calendar and jump straight to LOG.",
                    "Or tap any date on the Monthly Calendar to log clothes manually with search & category filters.",
                    "Set Anti-Repeat Cooldown days and daily Morning Fit Notification times inside Studio → Settings."
                ),
                proTip = "Your Wear Calendar keeps outfits rotating naturally so your favorite shirts aren't suggested two days in a row.",
                accentColor = BrutalColors.Coral,
                icon = Icons.Default.CalendarMonth,
                actionLabel = "Go to Log",
                targetRoute = Routes.LOG
            )
        )
    }

    val visibleSteps = remember(selectedTopic) {
        if (selectedTopic == "All") allSteps else allSteps.filter { it.topic == selectedTopic }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrutalColors.Cream)
    ) {
        BrutalTopBar(
            title = "HOW TO USE CRINKLE",
            subtitle = "Simple 4-Step Guide (100% Free & Offline)",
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
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    topics.forEach { topic ->
                        BrutalTagChip(
                            label = topic,
                            selected = selectedTopic == topic,
                            selectedColor = BrutalColors.Lime,
                            onClick = { selectedTopic = topic }
                        )
                    }
                }
            }

            items(visibleSteps, key = { it.stepNumber }) { step ->
                BrutalCard(containerColor = BrutalColors.White) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(step.accentColor, RoundedCornerShape(6.dp))
                                .border(2.dp, BrutalColors.Black, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(step.icon, contentDescription = null, tint = BrutalColors.Black)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            BrutalStatusBadge(step.badge, step.accentColor)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(step.title.uppercase(), style = MaterialTheme.typography.headlineSmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        step.whatToDo.forEachIndexed { idx, line ->
                            Text(
                                text = "${idx + 1}. $line",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BrutalColors.Cream, RoundedCornerShape(6.dp))
                            .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "TIP: ${step.proTip}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BrutalColors.MutedText
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    BrutalButton(
                        text = step.actionLabel,
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        compact = true,
                        containerColor = step.accentColor,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onNavigateToRoute(step.targetRoute) }
                    )
                }
            }
        }
    }
}

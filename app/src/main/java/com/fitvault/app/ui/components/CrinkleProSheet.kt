package com.fitvault.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.fitvault.app.data.pro.ProManager
import com.fitvault.app.ui.theme.BrutalColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrinkleProSheet(
    proManager: ProManager,
    featureHighlight: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val isIndia = remember { proManager.isIndiaLocale() }
    var selectedPlan by remember { mutableStateOf("yearly") }
    var showCodeEntry by remember { mutableStateOf(false) }
    var codeInput by remember { mutableStateOf("") }
    var codeError by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }

    val plans = if (isIndia) {
        listOf(
            Triple("monthly", "Monthly", "₹49 / mo"),
            Triple("yearly", "Yearly • Best Value", "₹299 / yr"),
            Triple("lifetime", "Lifetime • Early Bird", "₹599 once")
        )
    } else {
        listOf(
            Triple("monthly", "Monthly", "$2.99 / mo"),
            Triple("yearly", "Yearly • Best Value", "$14.99 / yr"),
            Triple("lifetime", "Lifetime • Launch Offer", "$29.99 once")
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BrutalColors.Cream
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    BrutalStatusBadge(text = "CRINKLE PRO", backgroundColor = BrutalColors.Yellow)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Master Your Entire Wardrobe",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
            }

            if (!featureHighlight.isNullOrBlank()) {
                BrutalCard(containerColor = BrutalColors.Yellow) {
                    Text(featureHighlight, style = MaterialTheme.typography.bodyMedium)
                }
            }

            BrutalCard(containerColor = BrutalColors.White) {
                val perks = listOf(
                    "Weekly Outfit Planner (Mon–Sun cooldown-safe grid)",
                    "Unlimited Saved Looks Vault & occasion folders",
                    "Full Closet Gap & missing-piece calculator",
                    "Trip & Packing Capsule builder (2–14 days)",
                    "Wear Analytics & 60-day Deadweight detector",
                    "1-Tap .zip Wardrobe Backup & Restore across phones"
                )
                perks.forEach { perk ->
                    Row(
                        modifier = Modifier.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = BrutalColors.Black)
                        Text(perk, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            plans.forEach { (key, title, price) ->
                val isSelected = selectedPlan == key
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) BrutalColors.Lime else BrutalColors.White)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) BrutalColors.Black else BrutalColors.Hairline,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { selectedPlan = key }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(price, style = MaterialTheme.typography.titleMedium)
                }
            }

            BrutalButton(
                text = "Continue with Dodo Payments",
                icon = Icons.Default.AutoAwesome,
                containerColor = BrutalColors.Lime,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    proManager.openDodoCheckout(context, selectedPlan, isIndia)
                    Toast.makeText(
                        context,
                        "Opening secure Dodo checkout — Crinkle unlocks automatically once paid!",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCodeEntry = !showCodeEntry }
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (showCodeEntry) "Hide Activation Code" else "Already paid? Enter Pro Code (CRK-...)",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrutalColors.MutedText
                )
            }

            if (showCodeEntry) {
                BrutalTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it },
                    label = "Pro Activation Code",
                    placeholder = "CRK-Y-XXXX-XXXXXX"
                )
                if (codeError != null) {
                    Text(codeError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = BrutalColors.Black)
                }
                BrutalButton(
                    text = if (isVerifying) "Verifying..." else "Activate Pro Code",
                    icon = Icons.Default.LockOpen,
                    compact = true,
                    enabled = !isVerifying && codeInput.isNotBlank(),
                    containerColor = BrutalColors.Yellow,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        isVerifying = true
                        codeError = null
                        scope.launch {
                            val res = proManager.activateWithCode(codeInput)
                            isVerifying = false
                            res.onSuccess {
                                Toast.makeText(context, "Welcome to Crinkle Pro!", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }.onFailure { err ->
                                codeError = err.message ?: "Invalid code"
                            }
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

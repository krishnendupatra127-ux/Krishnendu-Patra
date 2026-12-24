package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.monetization.MonetizationConfig
import com.example.monetization.QuotaStatus
import com.example.monetization.SubscriptionPlan
import com.example.ui.ProStrings

private val GoldAccent = Color(0xFFF5B942)
private val GoldContainer = Color(0xFF332609)

@Composable
fun MonetizationScreen(
    isBengali: Boolean,
    proStrings: ProStrings,
    quotaStatus: QuotaStatus,
    referralCode: String,
    upiId: String,
    websiteUrl: String,
    onSaveUpiId: (String) -> Unit,
    onSaveWebsiteUrl: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var selectedPlan by remember { mutableStateOf(MonetizationConfig.plans[1]) }
    var showBillingDialog by remember { mutableStateOf(false) }
    var showAdDialog by remember { mutableStateOf(false) }
    var showUpiEditDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ProHeroCard(proStrings = proStrings)
            }

            item {
                QuotaUsageCard(
                    proStrings = proStrings,
                    quotaStatus = quotaStatus
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = proStrings.plansTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = proStrings.plansSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    MonetizationConfig.plans.forEach { plan ->
                        PlanOptionCard(
                            plan = plan,
                            isBengali = isBengali,
                            selected = selectedPlan.id == plan.id,
                            onSelect = { selectedPlan = plan }
                        )
                    }

                    Button(
                        onClick = { showBillingDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldAccent,
                            contentColor = Color(0xFF1F1600)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("pro_continue_billing_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WorkspacePremium,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${proStrings.continueButton} (${selectedPlan.priceDisplay(isBengali)})",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item {
                UpiPaymentCard(
                    proStrings = proStrings,
                    upiId = upiId,
                    selectedPlan = selectedPlan,
                    isBengali = isBengali,
                    onCopyUpi = {
                        clipboard.setText(AnnotatedString(upiId))
                        onShowMessage(proStrings.upiCopiedToast)
                    },
                    onEditUpi = { showUpiEditDialog = true },
                    onPayViaUpi = {
                        if (!MonetizationConfig.isValidUpiId(upiId)) {
                            onShowMessage(proStrings.upiInvalidError)
                            return@UpiPaymentCard
                        }
                        val uri = MonetizationConfig.buildUpiPaymentUri(
                            upiId = upiId,
                            amountInr = selectedPlan.amountInr,
                            transactionNote = "Krishnendu AI ${selectedPlan.titleEn}"
                        )
                        val intent = Intent(Intent.ACTION_VIEW, uri)
                        try {
                            context.startActivity(Intent.createChooser(intent, proStrings.upiTitle))
                        } catch (_: ActivityNotFoundException) {
                            onShowMessage(proStrings.upiNoAppToast)
                        }
                    }
                )
            }

            item {
                ComparisonTableCard(proStrings = proStrings)
            }

            item {
                AdSlotCard(
                    proStrings = proStrings,
                    onOpenGuide = { showAdDialog = true }
                )
            }

            item {
                ReferralShareCard(
                    proStrings = proStrings,
                    referralCode = referralCode.ifBlank { "KAI-READY1" },
                    onCopy = { code ->
                        clipboard.setText(AnnotatedString(code))
                        onShowMessage(proStrings.codeCopiedToast)
                    },
                    onShare = { code ->
                        val shareText = String.format(proStrings.shareMessageTemplate, code)
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        val chooser = Intent.createChooser(sendIntent, proStrings.shareInvite)
                        context.startActivity(chooser)
                    }
                )
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MonetizationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = proStrings.ownerChecklistTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        proStrings.ownerChecklistSteps.forEach { step ->
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                AppVerificationAndWebsiteCard(
                    isBengali = isBengali,
                    websiteUrl = websiteUrl,
                    onSaveWebsiteUrl = onSaveWebsiteUrl,
                    onShowMessage = onShowMessage
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showUpiEditDialog) {
        UpiEditDialog(
            proStrings = proStrings,
            currentUpiId = upiId,
            onDismiss = { showUpiEditDialog = false },
            onSave = { updated ->
                onSaveUpiId(updated)
                showUpiEditDialog = false
                onShowMessage(proStrings.upiSavedToast)
            }
        )
    }

    if (showBillingDialog) {
        AlertDialog(
            onDismissRequest = { showBillingDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.WorkspacePremium,
                    contentDescription = null,
                    tint = GoldAccent
                )
            },
            title = { Text(proStrings.billingNotConnectedTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = proStrings.billingNotConnectedBody,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${proStrings.productIdLabel} ${selectedPlan.productId}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showBillingDialog = false }) {
                    Text(proStrings.close)
                }
            }
        )
    }

    if (showAdDialog) {
        AlertDialog(
            onDismissRequest = { showAdDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Campaign,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
            },
            title = { Text(proStrings.adSetupDialogTitle, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = proStrings.adSetupDialogBody,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(onClick = { showAdDialog = false }) {
                    Text(proStrings.close)
                }
            }
        )
    }
}

@Composable
private fun UpiPaymentCard(
    proStrings: ProStrings,
    upiId: String,
    selectedPlan: SubscriptionPlan,
    isBengali: Boolean,
    onCopyUpi: () -> Unit,
    onEditUpi: () -> Unit,
    onPayViaUpi: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = proStrings.upiTitle,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = proStrings.upiSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = proStrings.upiActiveLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = upiId,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("active_upi_id_text")
                        )
                    }
                    Row {
                        TextButton(
                            onClick = onCopyUpi,
                            modifier = Modifier.testTag("copy_upi_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = proStrings.copyCode,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(proStrings.copyCode)
                        }
                        TextButton(
                            onClick = onEditUpi,
                            modifier = Modifier.testTag("edit_upi_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = proStrings.upiEditButton,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(proStrings.upiEditButton)
                        }
                    }
                }
            }

            Button(
                onClick = onPayViaUpi,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pay_via_upi_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.AccountBalanceWallet,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = String.format(proStrings.upiPayButton, selectedPlan.priceDisplay(isBengali)),
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = proStrings.upiPolicyNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UpiEditDialog(
    proStrings: ProStrings,
    currentUpiId: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var draft by rememberSaveable { mutableStateOf(currentUpiId) }
    val isValid = MonetizationConfig.isValidUpiId(draft)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(proStrings.upiDialogTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text(proStrings.upiFieldLabel) },
                    singleLine = true,
                    isError = draft.isNotBlank() && !isValid,
                    supportingText = {
                        if (draft.isNotBlank() && !isValid) {
                            Text(proStrings.upiInvalidError)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upi_id_input")
                )
                TextButton(
                    onClick = { draft = MonetizationConfig.DEFAULT_UPI_ID },
                    modifier = Modifier.testTag("reset_default_upi_button")
                ) {
                    Text("${proStrings.upiResetDefault}: ${MonetizationConfig.DEFAULT_UPI_ID}")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft.trim()) },
                enabled = isValid,
                modifier = Modifier.testTag("save_upi_button")
            ) {
                Text(proStrings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(proStrings.cancel)
            }
        }
    )
}

@Composable
private fun ProHeroCard(proStrings: ProStrings) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF1A1405), Color(0xFF0D1D2C), Color(0xFF09211B))
                    )
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = GoldAccent.copy(alpha = 0.2f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WorkspacePremium,
                        contentDescription = null,
                        tint = GoldAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = proStrings.proBadge,
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = proStrings.heroTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Text(
                text = proStrings.heroSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFDCE6F0)
            )
        }
    }
}

@Composable
private fun QuotaUsageCard(
    proStrings: ProStrings,
    quotaStatus: QuotaStatus
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = proStrings.quotaTitle,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = proStrings.quotaSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            QuotaBar(
                label = proStrings.repliesUsedLabel,
                used = quotaStatus.todayAiRepliesUsed,
                limit = quotaStatus.todayAiRepliesLimit
            )
            QuotaBar(
                label = proStrings.scansUsedLabel,
                used = quotaStatus.todaySpamScansUsed,
                limit = quotaStatus.todaySpamScansLimit
            )
            QuotaBar(
                label = proStrings.replyRulesUsedLabel,
                used = quotaStatus.replyRulesUsed,
                limit = quotaStatus.replyRulesLimit
            )
            QuotaBar(
                label = proStrings.spamRulesUsedLabel,
                used = quotaStatus.spamRulesUsed,
                limit = quotaStatus.spamRulesLimit
            )
        }
    }
}

@Composable
private fun QuotaBar(
    label: String,
    used: Int,
    limit: Int
) {
    val progress = (used.toFloat() / limit.coerceAtLeast(1)).coerceIn(0f, 1f)
    val barColor = when {
        progress >= 0.95f -> MaterialTheme.colorScheme.error
        progress >= 0.7f -> GoldAccent
        else -> MaterialTheme.colorScheme.primary
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$used / $limit",
                style = MaterialTheme.typography.labelMedium,
                color = barColor,
                fontWeight = FontWeight.Bold
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            color = barColor,
            trackColor = barColor.copy(alpha = 0.16f),
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50))
        )
    }
}

@Composable
private fun PlanOptionCard(
    plan: SubscriptionPlan,
    isBengali: Boolean,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val borderColor = if (selected) GoldAccent else MaterialTheme.colorScheme.outlineVariant
    val bgColor = if (selected) {
        GoldContainer.copy(alpha = 0.24f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onSelect)
            .testTag("plan_${plan.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (selected) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = plan.title(isBengali),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        plan.badge(isBengali)?.let { badgeText ->
                            Surface(
                                color = GoldAccent,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF1F1600),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = plan.subtitle(isBengali),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = plan.priceDisplay(isBengali),
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) GoldAccent else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ComparisonTableCard(proStrings: ProStrings) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = proStrings.comparisonTitle,
                style = MaterialTheme.typography.titleLarge
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.weight(1.6f))
                Text(
                    text = proStrings.freeHeader,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.9f)
                )
                Text(
                    text = proStrings.proHeader,
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldAccent,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.9f)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            proStrings.comparisonRows.forEach { (feature, freeVal, proVal) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = feature,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1.6f)
                    )
                    Text(
                        text = freeVal,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.9f)
                    )
                    Text(
                        text = proVal,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AdSlotCard(
    proStrings: ProStrings,
    onOpenGuide: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = proStrings.adSlotTitle,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = proStrings.adSlotBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = proStrings.adSlotSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedButton(
                onClick = onOpenGuide,
                modifier = Modifier.testTag("admob_setup_guide_button")
            ) {
                Text(proStrings.adSlotInfoButton)
            }
        }
    }
}

@Composable
private fun ReferralShareCard(
    proStrings: ProStrings,
    referralCode: String,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = proStrings.referralTitle,
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Text(
                text = proStrings.referralSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = proStrings.yourCodeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = referralCode,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(
                        onClick = { onCopy(referralCode) },
                        modifier = Modifier.testTag("copy_referral_code_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(proStrings.copyCode)
                    }
                }
            }

            Button(
                onClick = { onShare(referralCode) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("share_referral_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(proStrings.shareInvite)
            }
        }
    }
}

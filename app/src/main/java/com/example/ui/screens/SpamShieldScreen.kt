package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhoneDisabled
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AutoReplySettings
import com.example.data.local.CallLogEntity
import com.example.data.local.CallVerdict
import com.example.data.local.SpamBlockMode
import com.example.data.local.SpamRuleEntity
import com.example.data.local.SpamRuleType
import com.example.ui.AppStrings
import com.example.ui.SpamScanUiState
import kotlin.math.roundToInt

@Composable
fun SpamShieldScreen(
    settings: AutoReplySettings,
    isBengali: Boolean,
    strings: AppStrings,
    isRoleSupported: Boolean,
    isRoleHeld: Boolean,
    spamRules: List<SpamRuleEntity>,
    callLogs: List<CallLogEntity>,
    scanState: SpamScanUiState,
    onGrantRole: () -> Unit,
    onRefreshRole: () -> Unit,
    onMasterToggle: (Boolean) -> Unit,
    onAiCheckToggle: (Boolean) -> Unit,
    onSilenceHiddenToggle: (Boolean) -> Unit,
    onBlockModeChange: (SpamBlockMode) -> Unit,
    onRiskThresholdChange: (Int) -> Unit,
    onAnalyzeCall: (phoneNumber: String, context: String) -> Unit,
    onAddOrUpdateSpamRule: (pattern: String, isPrefix: Boolean, type: SpamRuleType, label: String, existingId: Long) -> Unit,
    onToggleSpamRule: (SpamRuleEntity, Boolean) -> Unit,
    onDeleteSpamRule: (Long) -> Unit,
    onDeleteCallLog: (Long) -> Unit,
    onClearCallLogs: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showRuleDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<SpamRuleEntity?>(null) }

    val blockedCount = remember(callLogs) {
        callLogs.count { it.verdict == CallVerdict.BLOCKED.name }
    }
    val silencedCount = remember(callLogs) {
        callLogs.count { it.verdict == CallVerdict.SILENCED.name }
    }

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
                ShieldHeroCard(
                    strings = strings,
                    isSupported = isRoleSupported,
                    isRoleHeld = isRoleHeld,
                    isEnabled = settings.spamProtectionEnabled,
                    onToggleEnabled = onMasterToggle,
                    onGrantRole = onGrantRole,
                    onRefreshRole = onRefreshRole
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ShieldStatCard(
                        modifier = Modifier.weight(1f),
                        value = blockedCount.toString(),
                        label = strings.blockedCallsStat,
                        icon = Icons.Filled.PhoneDisabled,
                        accent = MaterialTheme.colorScheme.error
                    )
                    ShieldStatCard(
                        modifier = Modifier.weight(1f),
                        value = silencedCount.toString(),
                        label = strings.silencedCallsStat,
                        icon = Icons.Filled.NotificationsOff,
                        accent = MaterialTheme.colorScheme.tertiary
                    )
                    ShieldStatCard(
                        modifier = Modifier.weight(1f),
                        value = spamRules.size.toString(),
                        label = strings.spamRulesStat,
                        icon = Icons.Filled.Rule,
                        accent = MaterialTheme.colorScheme.primary
                    )
                }
            }

            item {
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
                        Text(
                            text = strings.shieldControlsTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = strings.blockActionLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SpamBlockMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = settings.spamBlockMode == mode,
                                        onClick = { onBlockModeChange(mode) },
                                        label = { Text(mode.label(isBengali)) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("spam_mode_${mode.id.lowercase()}")
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Text(
                                    text = strings.aiSpamCheckLabel,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = strings.aiSpamCheckDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.aiSpamCheckEnabled,
                                onCheckedChange = onAiCheckToggle,
                                modifier = Modifier.testTag("ai_spam_check_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Text(
                                    text = strings.silenceHiddenLabel,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = strings.silenceHiddenDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.silenceHiddenCalls,
                                onCheckedChange = onSilenceHiddenToggle,
                                modifier = Modifier.testTag("silence_hidden_switch")
                            )
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = strings.riskThresholdLabel,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "${settings.spamRiskThreshold}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = settings.spamRiskThreshold.toFloat(),
                                onValueChange = { onRiskThresholdChange(it.roundToInt()) },
                                valueRange = 50f..95f,
                                steps = 8
                            )
                        }
                    }
                }
            }

            item {
                AiSpamScannerCard(
                    strings = strings,
                    scanState = scanState,
                    onAnalyze = onAnalyzeCall,
                    onQuickAddRule = { number, type, label ->
                        onAddOrUpdateSpamRule(number, false, type, label, 0L)
                        val msg = if (type == SpamRuleType.BLOCK) {
                            strings.addedToBlocklistToast
                        } else {
                            strings.addedToAllowlistToast
                        }
                        onShowMessage(msg)
                    }
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.spamRulesTitle,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = strings.spamRulesSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            editingRule = null
                            showRuleDialog = true
                        },
                        modifier = Modifier.testTag("add_spam_rule_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.addSpamRuleButton)
                    }
                }
            }

            if (spamRules.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = strings.noSpamRulesTitle,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = strings.noSpamRulesDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(spamRules, key = { "rule_${it.id}" }) { rule ->
                    SpamRuleItemCard(
                        rule = rule,
                        strings = strings,
                        onToggle = { onToggleSpamRule(rule, it) },
                        onEdit = {
                            editingRule = rule
                            showRuleDialog = true
                        },
                        onDelete = { onDeleteSpamRule(rule.id) }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.callLogsTitle,
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (callLogs.isNotEmpty()) {
                        TextButton(
                            onClick = onClearCallLogs,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.clearHistory)
                        }
                    }
                }
            }

            if (callLogs.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = strings.noCallLogsTitle,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = strings.noCallLogsDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(callLogs, key = { "call_${it.id}" }) { log ->
                    CallLogItemCard(
                        log = log,
                        strings = strings,
                        onDelete = { onDeleteCallLog(log.id) }
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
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
                        Text(
                            text = strings.shieldHowItWorksTitle,
                            style = MaterialTheme.typography.titleMedium
                        )
                        strings.shieldHowItWorksSteps.forEach { step ->
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showRuleDialog) {
        SpamRuleEditorDialog(
            strings = strings,
            existing = editingRule,
            onDismiss = { showRuleDialog = false },
            onSave = { pattern, isPrefix, type, label ->
                onAddOrUpdateSpamRule(pattern, isPrefix, type, label, editingRule?.id ?: 0L)
                showRuleDialog = false
            }
        )
    }
}

@Composable
private fun ShieldStatCard(
    modifier: Modifier,
    value: String,
    label: String,
    icon: ImageVector,
    accent: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

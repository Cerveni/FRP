package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.diagnostics.DeviceDiagnosticsReader
import com.example.diagnostics.DiagnosticsSnapshot
import com.example.diagnostics.FrpGuideTopic
import com.example.diagnostics.OemRecoveryGuideline
import com.example.diagnostics.RecoveryKnowledgeBase
import com.example.diagnostics.RecoveryResource
import com.example.ui.components.DiagnosticCard
import com.example.ui.components.InfoCalloutBox
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.StatusTone
import com.example.ui.components.ToolkitActionButton

@Composable
fun RecoveryScreen(
    snapshot: DiagnosticsSnapshot,
    onOpenUrl: (String) -> Unit,
    onShareReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val manufacturer = snapshot.device.manufacturer
    val sortedOems = remember(manufacturer) {
        RecoveryKnowledgeBase.sortGuidelinesForDevice(manufacturer)
    }
    var selectedOemFilter by rememberSaveable { mutableStateOf("ALL") }

    val visibleOems = remember(sortedOems, selectedOemFilter) {
        if (selectedOemFilter == "ALL") {
            sortedOems
        } else {
            sortedOems.filter { it.id == selectedOemFilter }
        }
    }

    val resources = DeviceDiagnosticsReader.officialRecoveryResources
    val guideTopics = RecoveryKnowledgeBase.frpGuideTopics

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "Authorized Device Recovery",
                icon = Icons.Outlined.VerifiedUser
            )
        }

        item {
            DiagnosticCard(
                title = "Google FRP Policy & Scope",
                icon = Icons.Outlined.Shield,
                badgeText = "AUTHORIZED ONLY",
                badgeTone = StatusTone.NEUTRAL
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhoneAndroid,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Device profile: ${snapshot.device.manufacturer} ${snapshot.device.model} (Android ${snapshot.device.androidRelease})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Factory Reset Protection (FRP) requires the Google account previously synced to the device, or an authorized manufacturer/carrier recovery process.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                InfoCalloutBox(
                    text = "This toolkit does not bypass, disable, or remove FRP. Use the educational guide and verified OEM support channels below.",
                    icon = Icons.Outlined.Lock,
                    tone = StatusTone.WARNING
                )
            }
        }

        item {
            SectionHeader(
                title = "FRP Informational Guide",
                icon = Icons.AutoMirrored.Outlined.HelpOutline
            )
        }

        items(guideTopics, key = { it.id }) { topic ->
            FrpGuideTopicCard(
                topic = topic,
                initiallyExpanded = topic.id == "what_is_frp"
            )
        }

        item {
            SectionHeader(
                title = "Manufacturer-Specific Guidelines",
                icon = Icons.Outlined.Business
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OemFilterChip(
                    label = "All OEMs",
                    selected = selectedOemFilter == "ALL",
                    testTag = "oem_filter_all",
                    onClick = { selectedOemFilter = "ALL" }
                )
                sortedOems.forEach { oem ->
                    val shortName = when (oem.id) {
                        "google_pixel" -> "Google Pixel"
                        "samsung" -> "Samsung"
                        "motorola" -> "Motorola"
                        "xiaomi" -> "Xiaomi"
                        "oneplus_oppo" -> "OnePlus / OPPO"
                        else -> oem.manufacturerName
                    }
                    OemFilterChip(
                        label = shortName,
                        selected = selectedOemFilter == oem.id,
                        testTag = "oem_filter_${oem.id}",
                        onClick = { selectedOemFilter = oem.id }
                    )
                }
            }
        }

        items(visibleOems, key = { it.id }) { guideline ->
            val isMatched = RecoveryKnowledgeBase.isMatchedManufacturer(guideline, manufacturer)
            OemGuidelineCard(
                guideline = guideline,
                isMatchedDevice = isMatched,
                initiallyExpanded = isMatched || selectedOemFilter != "ALL" || guideline.id == sortedOems.firstOrNull()?.id,
                onOpenUrl = onOpenUrl
            )
        }

        item {
            SectionHeader(
                title = "Official Recovery Channels",
                icon = Icons.AutoMirrored.Outlined.OpenInNew
            )
        }

        items(resources, key = { it.id }) { resource ->
            RecoveryLinkCard(
                resource = resource,
                onClick = { onOpenUrl(resource.url) }
            )
        }

        item {
            DiagnosticCard(
                title = "On-Device Privacy & Support Export",
                icon = Icons.Outlined.PrivacyTip,
                badgeText = "LOCAL ONLY",
                badgeTone = StatusTone.POSITIVE
            ) {
                Text(
                    text = stringResource(R.string.privacy_notice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                ToolkitActionButton(
                    text = stringResource(R.string.action_share_report),
                    icon = Icons.Outlined.Share,
                    testTag = "recovery_share_report_button",
                    onClick = onShareReport
                )
            }
        }
    }
}

@Composable
private fun OemFilterChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label) },
        modifier = Modifier
            .heightIn(min = 40.dp)
            .testTag(testTag),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.primary,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}

@Composable
private fun FrpGuideTopicCard(
    topic: FrpGuideTopic,
    initiallyExpanded: Boolean
) {
    var expanded by rememberSaveable(topic.id) { mutableStateOf(initiallyExpanded) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { expanded = !expanded }
            .testTag("frp_guide_${topic.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    StatusBadge(
                        text = topic.toneLabel,
                        tone = if (topic.id == "password_cooldown") StatusTone.WARNING else StatusTone.NEUTRAL
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = topic.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Collapse ${topic.title}" else "Expand ${topic.title}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = topic.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    topic.keyPoints.forEach { point ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(15.dp)
                            )
                            Text(
                                text = point,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OemGuidelineCard(
    guideline: OemRecoveryGuideline,
    isMatchedDevice: Boolean,
    initiallyExpanded: Boolean,
    onOpenUrl: (String) -> Unit
) {
    var expanded by rememberSaveable(guideline.id) { mutableStateOf(initiallyExpanded) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { expanded = !expanded }
            .testTag("oem_guideline_${guideline.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (isMatchedDevice) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = guideline.manufacturerName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isMatchedDevice) {
                            StatusBadge(text = "THIS DEVICE", tone = StatusTone.POSITIVE)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Lock checks: ${guideline.lockMechanisms}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Collapse ${guideline.manufacturerName}" else "Expand ${guideline.manufacturerName}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    guideline.checklistSteps.forEachIndexed { index, step ->
                        Text(
                            text = "${index + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    ToolkitActionButton(
                        text = guideline.officialSupportTitle,
                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                        testTag = "oem_support_link_${guideline.id}",
                        emphasized = isMatchedDevice,
                        onClick = { onOpenUrl(guideline.officialSupportUrl) }
                    )
                    if (guideline.secondaryLinkTitle != null && guideline.secondaryLinkUrl != null) {
                        ToolkitActionButton(
                            text = guideline.secondaryLinkTitle,
                            icon = Icons.AutoMirrored.Outlined.OpenInNew,
                            testTag = "oem_secondary_link_${guideline.id}",
                            onClick = { onOpenUrl(guideline.secondaryLinkUrl) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecoveryLinkCard(
    resource: RecoveryResource,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("recovery_link_${resource.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = resource.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusBadge(text = resource.badge, tone = StatusTone.NEUTRAL)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = resource.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = "Open ${resource.title}",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

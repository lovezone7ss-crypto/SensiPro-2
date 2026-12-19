package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdsClick
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.engine.GameplayProblem
import com.example.engine.ProblemCategory
import com.example.engine.Scope
import com.example.engine.WeaponCategory
import com.example.engine.WeaponDpiBinder
import com.example.engine.WeaponPreset
import com.example.engine.WeaponPresets
import com.example.model.fmt
import com.example.ui.components.ScanLockedGateCard
import com.example.ui.components.TelemetryCard
import com.example.ui.components.WeaponBadge
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.WarnAmber
import com.example.viewmodel.SensiProUiState

/**
 * Automated Multi-Weapon Calibration Screen (PART 1 & PART 3):
 * - Supports selecting 1, multiple, or ALL 9 approved weapons independently.
 * - Strictly excludes M500, M4A1, M14, AC80, SKS.
 * - Zero manual sliders, custom draft editors, or manual offset buttons.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeaponsScreen(
    state: SensiProUiState,
    onToggleWeapon: (WeaponPreset) -> Unit,
    onSelectAllWeapons: () -> Unit,
    onFocusWeapon: (WeaponPreset) -> Unit,
    onToggleWeaponFeedback: (GameplayProblem) -> Unit = {},
    onApplyWeaponFeedback: () -> Unit = {},
    onClearWeaponFeedback: () -> Unit = {},
    onToggleWeaponFeedbackDrawer: () -> Unit = {},
    onGoToScan: () -> Unit,
    onStartScanNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rec = state.recommendation
    val hw = state.hardware
    val lv = state.live
    val deviceTitle = if (hw != null && lv != null) {
        "${hw.manufacturer} ${hw.model} • ${lv.display.densityDpi} DPI • ${fmt("%.0f", lv.display.refreshHz)}Hz"
    } else {
        "Awaiting device scan…"
    }

    if (!state.isSensitivityUnlocked || rec == null) {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .testTag("weapons_locked_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ScanLockedGateCard(
                    stage = state.stage,
                    deviceTitle = deviceTitle,
                    dpiChangeNotice = state.dpiChangeNotice,
                    failureReason = state.scanFailureReason,
                    onGoToScan = onGoToScan,
                    onStartScanNow = onStartScanNow
                )
            }
        }
        return
    }

    val selected = state.selectedWeaponIds.mapNotNull { id ->
        WeaponPresets.all.firstOrNull { it.id == id }
    }
    val mainValues = rec.values
    val baseValues = state.weaponAdjustedSensi ?: mainValues
    val drawerOpen = state.weaponFeedbackDrawerOpen
    val breakdownWeapon: WeaponPreset? = state.focusedWeapon.takeIf { it.id in state.selectedWeaponIds }
        ?: selected.lastOrNull()
    val allSelected = selected.size == WeaponPresets.all.size

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("weapons_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Multi-weapon selection bar + Select All 9 Weapons CTA
        item {
            TelemetryCard(
                title = "Multi-Weapon Calibration (${selected.size}/${WeaponPresets.all.size})",
                icon = Icons.Rounded.AdsClick,
                accentColor = CyberMint
            ) {
                Text(
                    text = "Tap any weapon to include or exclude it from your sensitivity calibration. You can select one, multiple, or all 9 weapons simultaneously.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onSelectAllWeapons,
                    enabled = !allSelected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("select_all_weapons_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricBlue,
                        contentColor = Color.White
                    ),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (allSelected) "All 9 Weapons Selected" else "Select All 9 Weapons")
                }
            }
        }

        // Info note
        item {
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, OutlineSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = WarnAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = WeaponPresets.GLOBAL_SENSI_NOTE,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Group 1: One-Tap / Custom / Freestyle (Playstyles)
        item {
            WeaponCategorySection(
                category = WeaponCategory.PLAYSTYLE_ONE_TAP,
                weapons = WeaponPresets.byCategory(WeaponCategory.PLAYSTYLE_ONE_TAP),
                selectedIds = state.selectedWeaponIds,
                focusedId = breakdownWeapon?.id.orEmpty(),
                onToggleWeapon = onToggleWeapon
            )
        }

        // Group 2: SMG / AR
        item {
            WeaponCategorySection(
                category = WeaponCategory.SMG_AR,
                weapons = WeaponPresets.byCategory(WeaponCategory.SMG_AR),
                selectedIds = state.selectedWeaponIds,
                focusedId = breakdownWeapon?.id.orEmpty(),
                onToggleWeapon = onToggleWeapon
            )
        }

        // Unified Combined / Single Weapon Handling Breakdown Card
        item {
            val focused = state.focusedWeapon.takeIf { it.id in state.selectedWeaponIds }
                ?: selected.lastOrNull()
            val isMultiple = selected.size > 1

            if (focused != null || isMultiple) {
                TelemetryCard(
                    title = if (isMultiple) "Combined Handling Breakdown" else "${focused?.name ?: "Weapon"} • Handling Breakdown",
                    accentColor = CyberMint,
                    modifier = Modifier.testTag("multi_weapon_compare_card")
                ) {
                    WeaponBadge(
                        selected = if (isMultiple) selected else listOfNotNull(focused)
                    )
                    state.live?.display?.let { d ->
                        val bound = WeaponDpiBinder.boundDpi(
                            deviceDpi = d.densityDpi,
                            selectedWeapons = selected,
                            limits = state.game.limits
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Device DPI: ${d.densityDpi}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "Weapon-bound DPI: $bound",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = CyberMint
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val scopes = listOf(
                        Scope.GENERAL to "GEN",
                        Scope.RED_DOT to "RED",
                        Scope.SCOPE_2X to "2X",
                        Scope.SCOPE_4X to "4X",
                        Scope.SNIPER_SCOPE to "SN",
                        Scope.FREE_LOOK to "FL"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        scopes.forEach { (sc, label) ->
                            Surface(
                                color = SurfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, OutlineSubtle),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = baseValues[sc].toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = CyberMint
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val focusWeapon = focused ?: selected.firstOrNull()
                    if (focusWeapon != null) {
                        val h = focusWeapon.handling
                        listOf(
                            "Drag Speed" to h.dragSpeed,
                            "Recoil Recovery" to h.recoilRecovery,
                            "Over-Drag Control" to h.overDragControl,
                            "Spray Stability" to h.sprayStability,
                            "Tracking" to h.tracking,
                            "Scope Control" to h.scopeControl,
                            "Precision Handling" to h.precisionHandling
                        ).forEach { (label, value) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                LinearProgressIndicator(
                                    progress = { value / 100f },
                                    modifier = Modifier.weight(1.2f).height(6.dp),
                                    color = CyberMint,
                                    trackColor = SurfaceElevated
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "$value/100",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = CyberMint,
                                    modifier = Modifier.width(52.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            state.weaponFeedbackOutcome?.let { outcome ->
                Surface(
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Weapon feedback applied (${state.weaponFeedbackProblems.size} item(s))",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ElectricCyan
                        )
                        outcome.summaryNote?.let { note ->
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Total delta: ${outcome.totalDelta}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            val wfb = state.weaponFeedbackProblems
            TelemetryCard(
                title = "Weapon Feedback (Scoped)",
                accentColor = ElectricCyan
            ) {
                Text(
                    text = "This feedback ONLY affects the selected weapon(s) breakdown. It does NOT change your main sensitivity or DPI baseline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onToggleWeaponFeedbackDrawer() },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (drawerOpen) "Hide weapon feedback" else "Show weapon feedback (${wfb.size} selected)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (drawerOpen) "▲" else "▼",
                        style = MaterialTheme.typography.titleSmall,
                        color = ElectricCyan
                    )
                }
                if (wfb.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onClearWeaponFeedback() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = com.example.ui.theme.CritRed)
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = "Clear weapon feedback",
                                style = MaterialTheme.typography.bodyMedium,
                                color = com.example.ui.theme.CritRed
                            )
                        }
                    }
                }
                if (drawerOpen) {
                    Spacer(Modifier.height(8.dp))
                    ProblemCategory.values().forEach { cat ->
                        val items = GameplayProblem.values().filter { it.category == cat }
                        Text(
                            text = cat.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = WarnAmber,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                        )
                        items.forEach { problem ->
                            val isSel = problem in wfb
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { onToggleWeaponFeedback(problem) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isSel) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = if (isSel) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.size(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${problem.number}. ${problem.titleEn}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = problem.subtitleBn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (wfb.isNotEmpty()) {
                        Surface(
                            color = ElectricBlue,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { onApplyWeaponFeedback() }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Apply Weapon Feedback",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeaponCategorySection(
    category: WeaponCategory,
    weapons: List<WeaponPreset>,
    selectedIds: Set<String>,
    focusedId: String,
    onToggleWeapon: (WeaponPreset) -> Unit
) {
    TelemetryCard(
        title = category.label,
        icon = Icons.Rounded.AdsClick,
        accentColor = if (category == WeaponCategory.PLAYSTYLE_ONE_TAP) CyberMint else ElectricCyan
    ) {
        Text(
            text = category.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            weapons.forEach { weapon ->
                val isSelected = weapon.id in selectedIds
                val isFocused = weapon.id == focusedId
                Card(
                    modifier = Modifier
                        .width(152.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onToggleWeapon(weapon) }
                        .testTag("weapon_card_${weapon.id}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) ElectricBlue.copy(alpha = 0.16f) else SurfaceElevated
                    ),
                    border = BorderStroke(
                        width = if (isFocused) 1.6.dp else 1.dp,
                        color = when {
                            isSelected -> CyberMint
                            else -> OutlineSubtle
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isSelected) "ACTIVE" else "SELECT",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) CyberMint else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = if (isSelected) "${weapon.name} selected" else "Select ${weapon.name}",
                                tint = if (isSelected) CyberMint else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .testTag("weapon_toggle_${weapon.id}")
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Image(
                            painter = painterResource(id = weapon.iconRes),
                            contentDescription = "${weapon.name} icon",
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        if (isSelected) {
                            Surface(
                                color = CyberMint.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, CyberMint),
                                modifier = Modifier.padding(bottom = 6.dp)
                            ) {
                                Text(
                                    text = "● SELECTED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberMint,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = weapon.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = weapon.roleTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HandlingMetricBar(label: String, value: Int) {
    Column(modifier = Modifier.padding(vertical = 3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "$value/100",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = CyberMint
            )
        }
        Spacer(Modifier.height(3.dp))
        LinearProgressIndicator(
            progress = { (value / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = ElectricBlue,
            trackColor = SurfaceGraphite
        )
    }
}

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.engine.Scope
import com.example.engine.WeaponCategory
import com.example.engine.WeaponPreset
import com.example.engine.WeaponPresets
import com.example.model.fmt
import com.example.ui.components.ScanLockedGateCard
import com.example.ui.components.TelemetryCard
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

    val selectedList = state.selectedWeapons
    val focused = state.focusedWeapon
    val tuned = focused.tunedValues(rec.systemBaseline, state.game.limits)
    val allSelected = selectedList.size == WeaponPresets.all.size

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
                title = "Multi-Weapon Calibration (${selectedList.size}/${WeaponPresets.all.size})",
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
                focusedId = focused.id,
                onToggleWeapon = onToggleWeapon
            )
        }

        // Group 2: SMG / AR
        item {
            WeaponCategorySection(
                category = WeaponCategory.SMG_AR,
                weapons = WeaponPresets.byCategory(WeaponCategory.SMG_AR),
                selectedIds = state.selectedWeaponIds,
                focusedId = focused.id,
                onToggleWeapon = onToggleWeapon
            )
        }

        // Selected Weapons Comparison Table (supports 1..9)
        if (selectedList.isNotEmpty()) {
            item {
                TelemetryCard(
                    title = "Selected Weapons (${state.selectedWeaponIds.size}) • Weighted Combined",
                    icon = Icons.Rounded.AdsClick,
                    accentColor = ElectricCyan,
                    modifier = Modifier.testTag("multi_weapon_compare_card")
                ) {
                    Text(
                        text = "Weighted blend of your current weapon selection on the 0–200 scale. Tap a row to inspect handling details.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Weapon", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.6f))
                        Text("GEN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(0.75f))
                        Text("RED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(0.75f))
                        Text("2X", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(0.75f))
                        Text("4X", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(0.75f))
                        Text("SN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(0.75f))
                    }
                    HorizontalDivider(color = OutlineSubtle, modifier = Modifier.padding(vertical = 4.dp))
                    selectedList.forEach { w ->
                        val vals = w.tunedValues(rec.systemBaseline, state.game.limits)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onFocusWeapon(w) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = w.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (w.id == focused.id) CyberMint else Color.White,
                                modifier = Modifier.weight(1.6f)
                            )
                            listOf(
                                Scope.GENERAL,
                                Scope.RED_DOT,
                                Scope.SCOPE_2X,
                                Scope.SCOPE_4X,
                                Scope.SNIPER_SCOPE
                            ).forEach { sc ->
                                Text(
                                    text = "${vals[sc]}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = CyberMint,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.75f)
                                )
                            }
                        }
                        HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.45f))
                    }
                }
            }
        }

        // Focused Weapon Handling Profile (Read-Only)
        item {
            TelemetryCard(
                title = "${focused.name} • Handling Breakdown",
                icon = Icons.Rounded.AdsClick,
                accentColor = CyberMint
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CyberMint.copy(alpha = 0.45f)),
                        modifier = Modifier.size(60.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(id = focused.iconRes),
                                contentDescription = "${focused.name} icon",
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = focused.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "${focused.roleTag} • ${focused.category.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = focused.tacticalNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Scope.values().forEach { sc ->
                        Surface(
                            color = SurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, OutlineSubtle)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(sc.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "${tuned[sc]}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = CyberMint
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                val h = focused.handling
                HandlingMetricBar("Drag Speed", h.dragSpeed)
                HandlingMetricBar("Recoil Recovery", h.recoilRecovery)
                HandlingMetricBar("Over-Drag Control", h.overDragControl)
                HandlingMetricBar("Spray Stability", h.sprayStability)
                HandlingMetricBar("Tracking", h.tracking)
                HandlingMetricBar("Scope Control", h.scopeControl)
                HandlingMetricBar("Precision Handling", h.precisionHandling)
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

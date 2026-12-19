package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.GameplayProblem
import com.example.engine.ProblemCategory
import com.example.model.fmt
import com.example.ui.components.ScanLockedGateCard
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.CritRed
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoodGreen
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.WarnAmber
import com.example.viewmodel.SensiProUiState

/**
 * Multi-Select Gameplay Feedback & Automatic Adaptive Recalibration Screen (PART 11 & PART 12).
 * Zero manual sliders, steppers, or custom numeric entry.
 */
@Composable
fun FeedbackScreen(
    state: SensiProUiState,
    onToggleProblem: (GameplayProblem) -> Unit,
    onClearSelection: () -> Unit,
    onResetAndGenerateNew: () -> Unit,
    onOpenCompare: () -> Unit,
    onGoToScan: () -> Unit,
    onStartScanNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hw = state.hardware
    val lv = state.live
    val rec = state.recommendation
    val deviceTitle = if (hw != null && lv != null) {
        "${hw.manufacturer} ${hw.model} • ${lv.display.densityDpi} DPI • ${fmt("%.0f", lv.display.refreshHz)}Hz"
    } else {
        "Awaiting device scan…"
    }

    if (!state.isSensitivityUnlocked || rec == null) {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .testTag("feedback_locked_list"),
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

    val selectedCount = state.selectedFeedbackProblems.size

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("feedback_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Selected Counter
        item {
            TelemetryCard(
                title = "Gameplay Feedback",
                icon = Icons.Rounded.Feedback,
                accentColor = CyberMint
            ) {
                Text(
                    text = "Select all problems you experienced while testing your sensitivity.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "সব সমস্যা সিলেক্ট করো যেগুলো তুমি টেস্টে অনুভব করেছ। তারপর Reset & Generate New Sensitivity চাপো।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (selectedCount > 0) ElectricBlue.copy(alpha = 0.22f) else SurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (selectedCount > 0) CyberMint else OutlineSubtle),
                        modifier = Modifier.testTag("feedback_selected_count")
                    ) {
                        Text(
                            text = "$selectedCount problem(s) selected",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selectedCount > 0) CyberMint else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    if (selectedCount > 0) {
                        OutlinedButton(
                            onClick = onClearSelection,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("feedback_clear_btn"),
                            border = BorderStroke(1.dp, OutlineSubtle)
                        ) {
                            Text("Clear", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Latest Recalibration Outcome Banner (if just recalibrated)
        state.lastRecalibrationOutcome?.let { outcome ->
            item {
                Surface(
                    color = GoodGreen.copy(alpha = 0.12f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, GoodGreen.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recalibration_outcome_banner")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = GoodGreen, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Version v${outcome.nextVersionNumber} Generated • ${outcome.statusLabel}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = GoodGreen
                            )
                        }
                        Text(
                            text = outcome.interpretationSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                        outcome.conflictResolvedNote?.let { conflict ->
                            Text(
                                text = conflict,
                                style = MaterialTheme.typography.labelSmall,
                                color = WarnAmber
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenCompare,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("feedback_view_comparison_btn"),
                            border = BorderStroke(1.dp, GoodGreen.copy(alpha = 0.55f))
                        ) {
                            Text("View Before / After Comparison", color = GoodGreen)
                        }
                    }
                }
            }
        }

        // 3 Categorized Problem Groups (12 Independent Multi-Select Items)
        ProblemCategory.values().forEach { category ->
            val itemsInCat = GameplayProblem.values().filter { it.category == category }
            item {
                TelemetryCard(
                    title = category.title,
                    accentColor = when (category) {
                        ProblemCategory.DRAG_AND_MOVEMENT -> CyberMint
                        ProblemCategory.AIM_CONTROL -> ElectricCyan
                        ProblemCategory.SENSITIVITY_ACCURACY -> WarnAmber
                    }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsInCat.forEach { problem ->
                            val isSelected = problem in state.selectedFeedbackProblems
                            Surface(
                                color = if (isSelected) ElectricBlue.copy(alpha = 0.20f) else SurfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) CyberMint else OutlineSubtle
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleProblem(problem) }
                                    .testTag("feedback_item_${problem.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                        contentDescription = if (isSelected) "${problem.titleEn} checked" else "Select ${problem.titleEn}",
                                        tint = if (isSelected) CyberMint else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${problem.number}. ${problem.titleEn}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = problem.subtitleBn,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isSelected) CyberMint else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "→ ${problem.affectedScopesHint}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Validation Error + Reset & Generate New Sensitivity Primary CTA
        item {
            Surface(
                color = SurfaceGraphite,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, OutlineSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.feedbackErrorMessage?.let { err ->
                        Surface(
                            color = CritRed.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CritRed.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth().testTag("feedback_error_banner")
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = CritRed,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Text(
                        text = "Recalibration preserves your previous sensitivity versions, scan profile, and selected weapons while creating a new active version.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = onResetAndGenerateNew,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("reset_generate_sensitivity_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reset & Generate New Sensitivity", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

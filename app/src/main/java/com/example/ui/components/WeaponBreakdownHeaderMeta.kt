package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.WeaponDpiBinder
import com.example.engine.WeaponFeedbackOutcome
import com.example.engine.WeaponPreset
import com.example.ui.theme.CritRed
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NumericSmallStyle
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.WarnAmber

@Composable
fun WeaponBreakdownHeaderMeta(
    deviceDpi: Int?,
    selectedWeapons: List<WeaponPreset>,
    feedbackOutcome: WeaponFeedbackOutcome?,
    feedbackCount: Int,
    onClearWeaponFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (deviceDpi != null && deviceDpi > 0) {
            val boundDpi = WeaponDpiBinder.boundDpi(
                deviceDpi = deviceDpi,
                selectedWeapons = selectedWeapons
            )
            val dpiDelta = boundDpi - deviceDpi
            val deltaText = when {
                dpiDelta > 0 -> "+$dpiDelta DPI"
                dpiDelta < 0 -> "$dpiDelta DPI"
                else -> "0 DPI"
            }
            val deltaColor = when {
                dpiDelta > 0 -> CyberMint
                dpiDelta < 0 -> WarnAmber
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Device: $deviceDpi",
                    style = NumericSmallStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Bound: $boundDpi",
                    style = NumericSmallStyle.merge(TextStyle(fontWeight = FontWeight.Bold, color = ElectricCyan))
                )
                Spacer(Modifier.weight(1f))
                DeltaPill(text = deltaText, accent = deltaColor)
            }
        }
        if (feedbackOutcome != null && feedbackCount > 0) {
            val totalDelta = feedbackOutcome.totalDelta
            val deltaPrefix = if (totalDelta > 0) "+" else ""
            val badgeAccent = when {
                totalDelta > 0 -> CyberMint
                totalDelta < 0 -> CritRed
                else -> ElectricCyan
            }
            val chipShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(chipShape)
                    .background(SurfaceElevated, chipShape)
                    .border(1.dp, badgeAccent.copy(alpha = 0.45f), chipShape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = badgeAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "$feedbackCount feedback • $deltaPrefix$totalDelta delta",
                    style = NumericSmallStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            role = Role.Button,
                            onClick = onClearWeaponFeedback
                        )
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear weapon feedback",
                            tint = CritRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Clear",
                            style = NumericSmallStyle,
                            color = CritRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeltaPill(
    text: String,
    accent: Color
) {
    val pillShape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .clip(pillShape)
            .background(accent.copy(alpha = 0.14f), pillShape)
            .border(1.dp, accent.copy(alpha = 0.45f), pillShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = NumericSmallStyle,
            color = accent,
            maxLines = 1
        )
    }
}

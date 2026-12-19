package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.RecommendedDpi
import com.example.ui.theme.CyberMint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated

@Composable
fun RecommendedDpiCard(
    currentDpi: Int,
    widthPx: Int,
    heightPx: Int,
    refreshHz: Float,
    modifier: Modifier = Modifier
) {
    val rec = RecommendedDpi.calculate(currentDpi, widthPx, heightPx, refreshHz)
    val swDp = RecommendedDpi.smallestWidthDp(rec.recommendedDpi, widthPx, heightPx)
    TelemetryCard(
        title = "Recommended DPI (Guide Only)",
        icon = Icons.Rounded.DisplaySettings,
        accentColor = CyberMint,
        modifier = modifier
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            DpiStat(
                label = "Current DPI",
                value = currentDpi.toString(),
                modifier = Modifier.weight(1f)
            )
            DpiStat(
                label = "Recommended DPI",
                value = rec.recommendedDpi.toString(),
                modifier = Modifier.weight(1f),
                highlight = true
            )
            DpiStat(
                label = "Delta",
                value = (if (rec.delta > 0) "+" else "") + rec.delta.toString(),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = rec.reason,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Surface(
            color = SurfaceElevated,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, OutlineSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = "How to apply manually (non-root):",
                    style = MaterialTheme.typography.labelMedium,
                    color = CyberMint
                )
                Text(
                    text = "Settings → Developer Options → Smallest width → set to ${swDp}dp (current ~${RecommendedDpi.smallestWidthDp(currentDpi, widthPx, heightPx)}dp). " +
                        "Developer Options may need to be enabled first (tap Build Number 7 times in About Phone).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DpiStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = if (highlight) CyberMint else MaterialTheme.colorScheme.onSurface
        )
    }
}

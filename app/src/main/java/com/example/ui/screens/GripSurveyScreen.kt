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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.DeviceHold
import com.example.engine.FingerSize
import com.example.engine.GripStyle
import com.example.engine.GripSurveyAnswers
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated

@Composable
fun GripSurveyScreen(
    current: GripSurveyAnswers,
    onSave: (GripSurveyAnswers) -> Unit,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var finger by remember { mutableStateOf(current.finger) }
    var grip by remember { mutableStateOf(current.grip) }
    var hold by remember { mutableStateOf(current.hold) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TelemetryCard(
                title = "Quick Calibration Survey",
                accentColor = CyberMint
            ) {
                Text(
                    text = "সব প্রশ্নের উত্তর দাও — এই তথ্য দিয়ে SensiPro baseline সামান্য adjust করবে। সব উত্তর পরে পরিবর্তন করা যাবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            TelemetryCard(title = "1. Finger Size", accentColor = ElectricCyan) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FingerSize.values().forEach { f ->
                        SelectTile(label = f.label, active = finger == f, onClick = { finger = f })
                    }
                }
            }
        }
        item {
            TelemetryCard(title = "2. Grip Style", accentColor = ElectricCyan) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GripStyle.values().forEach { g ->
                        SelectTile(label = g.label, active = grip == g, onClick = { grip = g })
                    }
                }
            }
        }
        item {
            TelemetryCard(title = "3. Device Hold", accentColor = ElectricCyan) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeviceHold.values().forEach { h ->
                        SelectTile(label = h.label, active = hold == h, onClick = { hold = h })
                    }
                }
            }
        }
        item {
            Button(
                onClick = {
                    onSave(
                        GripSurveyAnswers(
                            finger = finger,
                            grip = grip,
                            hold = hold,
                            completed = true
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save & Recalibrate", fontWeight = FontWeight.Bold)
            }
            if (onDismiss != null) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, OutlineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onDismiss() }
                ) {
                    Text(
                        text = "Skip for now",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectTile(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (active) CyberMint.copy(alpha = 0.15f) else SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (active) CyberMint else OutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (active) "● " else "○ ",
                style = MaterialTheme.typography.titleMedium,
                color = if (active) CyberMint else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

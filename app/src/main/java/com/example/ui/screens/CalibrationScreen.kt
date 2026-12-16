package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.Feel
import com.example.engine.Scope
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.CritRed
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.WarnAmber
import com.example.viewmodel.SensiProUiState

@Composable
fun CalibrationScreen(
    state: SensiProUiState,
    feedbackMaxOffset: Int,
    onFeedback: (Scope, Feel) -> Unit,
    onResetFeedback: () -> Unit,
    onAdjustDraft: (Scope, Int) -> Unit,
    onCopyRecommended: () -> Unit,
    onSaveProfile: (String) -> String?,
    onLoadProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val rec = state.recommendation
    var profileName by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 10. Training Ground Feedback
        item {
            TelemetryCard(
                title = "১০. Custom Calibration — ফিডব্যাক",
                icon = Icons.Rounded.Tune,
                accentColor = CyberMint
            ) {
                Text(
                    text = "Training Ground-এ এই মান দিয়ে ড্র্যাগ ও এইম কন্ট্রোল টেস্ট করো, তারপর প্রতি স্কোপে কেমন লাগল জানাও। অ্যাপ হেডশট অ্যাকুরেসি মাপতে পারে না — শুধু তোমার ফিডব্যাকে প্রস্তাব ২ পয়েন্ট করে সরায় (সর্বোচ্চ ±$feedbackMaxOffset)।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                Scope.values().forEach { sc ->
                    val currentVal = rec.values[sc]
                    val offset = rec.feedbackOffsets.getValue(sc)
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = sc.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (offset != 0) {
                                        Text(
                                            text = "অফসেট ${if (offset > 0) "+" else ""}$offset  ",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WarnAmber
                                        )
                                    }
                                    Text(
                                        text = currentVal.toString(),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = CyberMint
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "বেশি লাগছে" to Feel.TOO_HIGH,
                                    "ঠিক আছে" to Feel.GOOD,
                                    "কম লাগছে" to Feel.TOO_LOW
                                ).forEach { (label, feel) ->
                                    OutlinedButton(
                                        onClick = { onFeedback(sc, feel) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                        border = BorderStroke(1.dp, OutlineSubtle),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("fb_${sc.name.lowercase()}_${feel.name.lowercase()}")
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onResetFeedback,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("fb_reset_button")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ফিডব্যাক রিসেট")
                }
            }
        }

        // Custom Profile & Comparison
        item {
            TelemetryCard(
                title = "কাস্টম প্রোফাইল ও তুলনা",
                icon = Icons.Rounded.BookmarkAdd,
                accentColor = ElectricCyan
            ) {
                Text(
                    text = "নিজের মান বসাও (− / +), তারপর সেভ করো।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))

                Scope.values().forEach { sc ->
                    val draftVal = state.customDraft[sc] ?: rec.values[sc]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = sc.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { onAdjustDraft(sc, -1) },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("draft_minus_${sc.name.lowercase()}")
                        ) {
                            Text("−", style = MaterialTheme.typography.titleLarge)
                        }
                        Text(
                            text = draftVal.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(52.dp)
                        )
                        OutlinedButton(
                            onClick = { onAdjustDraft(sc, 1) },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("draft_plus_${sc.name.lowercase()}")
                        ) {
                            Text("+", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onCopyRecommended,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("copy_recommended_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("প্রস্তাবিত মান কপি করো")
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "প্রস্তাবিত বনাম কাস্টম:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                CompareRow(listOf("স্কোপ", "প্রস্তাবিত", "কাস্টম", "পার্থক্য"), header = true)
                HorizontalDivider(color = OutlineSubtle, modifier = Modifier.padding(vertical = 4.dp))
                Scope.values().forEach { sc ->
                    val cu = state.customDraft[sc] ?: 0
                    val diff = cu - rec.values[sc]
                    CompareRow(
                        listOf(
                            sc.label,
                            rec.values[sc].toString(),
                            cu.toString(),
                            if (diff > 0) "+$diff" else diff.toString()
                        )
                    )
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    label = { Text("প্রোফাইলের নাম") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val saved = onSaveProfile(profileName)
                        if (saved == null) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.error_profile_name_empty),
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            Toast.makeText(context, "'$saved' সেভ হয়েছে", Toast.LENGTH_SHORT).show()
                            profileName = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_profile_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberMint,
                        contentColor = Color(0xFF002920)
                    ),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text("কাস্টম প্রোফাইল সেভ করো")
                }

                if (state.savedProfiles.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "সেভ করা প্রোফাইল (Custom User Profile স্টাইলের ভিত্তি = সিলেক্টেড):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    state.savedProfiles.forEach { (name, set) ->
                        val selected = state.selectedProfileName == name
                        Surface(
                            color = if (selected) CyberMint.copy(alpha = 0.12f) else SurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) CyberMint else OutlineSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (selected) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = "সিলেক্টেড",
                                                tint = CyberMint,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selected) CyberMint else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = "[${set.encode()}]",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onLoadProfile(name) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("load_profile_$name")
                                ) {
                                    Text("লোড")
                                }
                                Spacer(Modifier.width(4.dp))
                                IconButton(
                                    onClick = { onDeleteProfile(name) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_profile_$name")
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "মুছো",
                                        tint = CritRed
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareRow(cols: List<String>, header: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        cols.forEachIndexed { idx, s ->
            Text(
                text = s,
                style = if (header) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                fontFamily = if (!header && idx > 0) JetBrainsMonoFontFamily else MaterialTheme.typography.bodySmall.fontFamily,
                fontWeight = if (header || idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                color = if (header) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(if (idx == 0) 1.5f else 1f)
            )
        }
    }
}

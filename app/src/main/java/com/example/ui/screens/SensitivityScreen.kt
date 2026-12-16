package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.GameProfile
import com.example.engine.GameProfiles
import com.example.engine.PlayStyle
import com.example.engine.Scope
import com.example.model.fmt
import com.example.ui.components.HeroHudBanner
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoodGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.WarnAmber
import com.example.viewmodel.SensiProUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SensitivityScreen(
    state: SensiProUiState,
    onSelectGame: (GameProfile) -> Unit,
    onSelectStyle: (PlayStyle) -> Unit,
    onFullScan: () -> Unit,
    onOpenCalibrate: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hw = state.hardware
    val lv = state.live
    val rec = state.recommendation
    val deviceTitle = if (hw != null && lv != null) {
        "${hw.manufacturer} ${hw.model} • ${lv.display.densityDpi} DPI • ${fmt("%.0f", lv.display.refreshHz)}Hz"
    } else {
        "ডিভাইস তথ্য লোড হচ্ছে…"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            HeroHudBanner(
                deviceTitle = deviceTitle,
                readinessScore = state.report?.overall?.score,
                readinessStatus = state.report?.overall?.status,
                isBusy = state.isBusy
            )
        }

        item {
            Text(
                text = stringResource(R.string.app_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onFullScan,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sensi_full_scan_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberMint,
                        contentColor = Color(0xFF002920)
                    ),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_full_scan))
                }
                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("sensi_share_button"),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, OutlineSubtle)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "শেয়ার", tint = ElectricCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("শেয়ার", color = ElectricCyan)
                }
            }
        }

        // Game Profile & Play Style Selector
        item {
            TelemetryCard(
                title = "গেম ও খেলার ধরন",
                icon = Icons.Rounded.SportsEsports,
                accentColor = ElectricCyan
            ) {
                Text(
                    text = "Game profile",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GameProfiles.all.forEach { gp ->
                        val inst = lv?.games?.firstOrNull { it.profile.id == gp.id }
                        val selected = state.game.id == gp.id
                        val badge = when {
                            inst == null -> ""
                            inst.installed -> " ✓ ইনস্টল আছে"
                            else -> " (নেই)"
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectGame(gp) },
                            label = { Text("${gp.label}$badge") },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberMint.copy(alpha = 0.18f),
                                selectedLabelColor = CyberMint,
                                selectedLeadingIconColor = CyberMint
                            ),
                            modifier = Modifier.testTag("game_chip_${gp.id}")
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Play style (বদলালে ডিভাইস রিস্ক্যান হয় না)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlayStyle.values().forEach { ps ->
                        val selected = state.style == ps
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectStyle(ps) },
                            label = { Text(ps.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan.copy(alpha = 0.18f),
                                selectedLabelColor = ElectricCyan
                            ),
                            modifier = Modifier.testTag("style_chip_${ps.name.lowercase()}")
                        )
                    }
                }

                if (state.style == PlayStyle.CUSTOM && state.selectedProfileName == null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = WarnAmber.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, WarnAmber.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "কোনো কাস্টম প্রোফাইল সেভ/সিলেক্ট করা নেই — আপাতত Balanced ভিত্তি ধরা হয়েছে।",
                                style = MaterialTheme.typography.bodySmall,
                                color = WarnAmber,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onOpenCalibrate,
                                modifier = Modifier.testTag("go_calibrate_from_banner")
                            ) {
                                Text("সেভ করো", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // 6-Scope Sensitivity Matrix
        item {
            TelemetryCard(
                title = "প্রস্তাবিত শুরুর পয়েন্ট (০–${state.game.limits.max} স্লাইডার)",
                icon = Icons.Rounded.CenterFocusStrong,
                accentColor = CyberMint
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val cols = if (maxWidth >= 480.dp) 3 else 2
                    val scopes = Scope.values().toList()
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        scopes.chunked(cols).forEach { rowScopes ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowScopes.forEach { sc ->
                                    val valNum = rec.values[sc]
                                    val off = rec.feedbackOffsets.getValue(sc)
                                    ScopeDialTile(
                                        label = sc.label,
                                        value = valNum,
                                        max = state.game.limits.max,
                                        offset = off,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(cols - rowScopes.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "আত্মবিশ্বাস: ${rec.confidencePercent}%",
                        style = MaterialTheme.typography.titleSmall,
                        color = ElectricCyan
                    )
                    OutlinedButton(
                        onClick = onOpenCalibrate,
                        modifier = Modifier.testTag("open_calibrate_button")
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("টিউন করো")
                    }
                }
                Text(
                    text = "কতগুলো ইনপুট সত্যি পাওয়া গেছে তার ভিত্তিতে; হেডশট নির্ভুলতা নয়।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (rec.adjustments.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "ডিভাইস-ভিত্তিক সমন্বয় (General-এ পয়েন্ট):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    rec.adjustments.forEach { adj ->
                        val sign = if (adj.points >= 0) "+" else ""
                        Text(
                            text = "• ${adj.label}: $sign${fmt("%.1f", adj.points)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (rec.skipped.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "ডেটা না থাকায় বাদ: ${rec.skipped.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarnAmber
                    )
                }

                Spacer(Modifier.height(10.dp))
                Surface(
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "এগুলো প্রস্তাবিত শুরুর পয়েন্ট, গ্যারান্টিড হেডশট সেটিং নয়। স্লাইডার সীমা (০–${state.game.limits.max}) গেমের বর্তমান ভার্সনে যাচাই করে নিও। নিজের হাতের ফিডব্যাক দিয়ে ঠিক করো।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScopeDialTile(
    label: String,
    value: Int,
    max: Int,
    offset: Int,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
        border = BorderStroke(1.dp, OutlineSubtle)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.displaySmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = CyberMint
                )
                if (offset != 0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = AmberGold.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${if (offset > 0) "+" else ""}$offset",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (value.toFloat() / max.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = CyberMint,
                trackColor = Color(0xFF0E151E)
            )
        }
    }
}

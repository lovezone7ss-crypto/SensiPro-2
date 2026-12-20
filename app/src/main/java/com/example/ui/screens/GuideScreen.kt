package com.example.ui.screens
import com.example.R
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.WarnAmber

@Composable
fun GuideScreen(
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    fun openSettings(action: String, withPackage: Boolean = false) {
        try {
            val i = Intent(action)
            if (withPackage) i.data = Uri.parse("package:${context.packageName}")
            context.startActivity(i)
        } catch (_: Exception) {
            Toast.makeText(
                context,
                context.getString(R.string.error_settings_open),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TelemetryCard(
                title = "পারমিশন ও সেটিংস গাইড",
                icon = Icons.Rounded.LockOpen,
                accentColor = CyberMint
            ) {
                Text(
                    text = "SensiPro কোনো পারমিশন চায় না, তাই কোথাও 'Allow' করার কিছু নেই। নিচের সেটিংসগুলো ঠিক রাখলে স্ক্যান ও সেন্সি আরও নির্ভরযোগ্য হয়:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(14.dp))

                GuideSettingItem(
                    description = "• ব্যাটারি সেভার/পাওয়ার সেভিং: বন্ধ রাখো (চালু থাকলে CPU ও রিফ্রেশ রেট কমে যায়)।",
                    buttonLabel = "Battery Saver সেটিংস খোলো",
                    icon = Icons.Rounded.BatteryChargingFull,
                    tag = "guide_battery_saver_button"
                ) { openSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS) }

                Spacer(Modifier.height(12.dp))

                GuideSettingItem(
                    description = "• রিফ্রেশ রেট ও Display size/DPI: ডিসপ্লে সেটিংসে দেখো।",
                    buttonLabel = "Display সেটিংস খোলো",
                    icon = Icons.Rounded.DisplaySettings,
                    tag = "guide_display_settings_button"
                ) { openSettings(Settings.ACTION_DISPLAY_SETTINGS) }

                Spacer(Modifier.height(12.dp))

                GuideSettingItem(
                    description = "• Developer options: চালু থাকা মানেই DPI বদলানো নয়। না থাকলে: Settings > About phone > Build number ৭ বার ট্যাপ। SensiPro-র জন্য দরকার নেই।",
                    buttonLabel = "Developer options খোলো",
                    icon = Icons.Rounded.DeveloperMode,
                    tag = "guide_dev_options_button"
                ) { openSettings(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) }

                Spacer(Modifier.height(12.dp))

                GuideSettingItem(
                    description = "• Free Fire শনাক্তকরণ: পারমিশনে নয়, অ্যাপের manifest-এ প্যাকেজ নাম ঘোষণা করে হয় (queries)। ইনস্টল থাকলেও না দেখালে অ্যাপ আপডেট/রিইনস্টল করো।",
                    buttonLabel = "SensiPro App info (পারমিশন দেখো)",
                    icon = Icons.Rounded.Info,
                    tag = "guide_app_info_button"
                ) { openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, withPackage = true) }
            }
        }

        item {
            TelemetryCard(
                title = "যা কোনো সুইচ/পারমিশনে খোলে না",
                icon = Icons.Rounded.PrivacyTip,
                accentColor = WarnAmber
            ) {
                Surface(
                    color = WarnAmber.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, WarnAmber.copy(alpha = 0.3f))
                ) {
                    Text(
                        text = "অনেক ফোনে CPU লোড ও ফ্রিকোয়েন্সি, গেম চলাকালীন GPU লোড ও আসল FPS, টাচ স্যাম্পলিং রেটের সরাসরি মান, Free Fire-এর ভেতরের ডেটা — এগুলো Android সাধারণ অ্যাপকে দেয় না। রুট/ADB/সিস্টেম অ্যাক্সেস লাগে, যা SensiPro ইচ্ছে করেই ব্যবহার করে না। তাই এগুলো 'Android ব্লক করেছে' বা 'Not available' দেখায়, কখনও বানিয়ে দেখায় না।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        item {
            Button(
                onClick = onShare,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("guide_share_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyberMint,
                    contentColor = Color(0xFF002920)
                ),
                shape = MaterialTheme.shapes.small
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_share))
            }
        }
    }
}

@Composable
private fun GuideSettingItem(
    description: String,
    buttonLabel: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        color = SurfaceElevated,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag(tag),
                border = BorderStroke(1.dp, OutlineSubtle),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(icon, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = buttonLabel,
                    color = ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

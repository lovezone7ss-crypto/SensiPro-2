package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CritRed
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.WarnAmber

/**
 * Side panel card matching the reference image:
 *  - icon in a rounded tile at the top
 *  - title + subtitle
 *  - gradient PRIMARY button at the bottom ("Open >" or "Go Premium >")
 * Two colorways: SETTINGS (cyan accent) and PREMIUM (gold accent + glow).
 */
enum class SidePanelStyle { SETTINGS, PREMIUM }

@Composable
fun PremiumSidePanel(
    title: String,
    subtitle: String,
    ctaLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: SidePanelStyle = SidePanelStyle.SETTINGS,
    icon: ImageVector? = null
) {
    val accent: Color = when (style) {
        SidePanelStyle.SETTINGS -> ElectricCyan
        SidePanelStyle.PREMIUM -> Color(0xFFFFC24B)
    }
    val outerShape = RoundedCornerShape(20.dp)
    val glowAlpha = if (style == SidePanelStyle.PREMIUM) 0.65f else 0.25f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (style == SidePanelStyle.PREMIUM) 18.dp else 6.dp,
                shape = outerShape,
                ambientColor = accent.copy(alpha = glowAlpha),
                spotColor = ElectricCyan.copy(alpha = glowAlpha)
            )
            .clip(outerShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0D1721),
                        Color(0xFF070C12)
                    )
                ),
                outerShape
            )
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.75f),
                        OutlineSubtle.copy(alpha = 0.6f),
                        accent.copy(alpha = 0.35f)
                    )
                ),
                shape = outerShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Icon in circular tile
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                accent.copy(alpha = 0.25f),
                                Color.Transparent
                            )
                        ),
                        CircleShape
                    )
                    .border(1.5.dp, accent.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon ?: when (style) {
                        SidePanelStyle.SETTINGS -> Icons.Rounded.Settings
                        SidePanelStyle.PREMIUM -> Icons.Rounded.WorkspacePremium
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = title,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                color = Color(0xFF9AA7B8),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp
            )
            Spacer(Modifier.height(4.dp))
            // Gradient CTA pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(ElectricBlue, ElectricCyan, CyberMint)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$ctaLabel  ›",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

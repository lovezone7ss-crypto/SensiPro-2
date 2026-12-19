package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.StackedBarChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.engine.WeaponPreset
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SurfaceElevated

/**
 * Badge showing either a single weapon icon+name, or a multi-weapon stack icon with count.
 * Used inside the breakdown card and selection tiles to make selected state visually clear.
 */
@Composable
fun WeaponBadge(
    selected: List<WeaponPreset>,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    showLabel: Boolean = true
) {
    if (selected.isEmpty()) return
    val isMultiple = selected.size > 1
    val primary = selected.first()
    Surface(
        color = SurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (isMultiple) ElectricCyan.copy(alpha = 0.7f) else CyberMint.copy(alpha = 0.7f)
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isMultiple) ElectricCyan.copy(alpha = 0.15f)
                        else CyberMint.copy(alpha = 0.15f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isMultiple) {
                    Icon(
                        imageVector = Icons.Rounded.StackedBarChart,
                        contentDescription = "${selected.size} weapons combined",
                        tint = ElectricCyan,
                        modifier = Modifier.size(size * 0.55f)
                    )
                } else {
                    Image(
                        painter = painterResource(id = primary.iconRes),
                        contentDescription = primary.name,
                        modifier = Modifier.size(size * 0.72f)
                    )
                }
            }
            if (showLabel) {
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(
                        text = if (isMultiple) "${selected.size} Weapons Combined" else primary.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isMultiple) {
                            selected.joinToString(", ") { it.name }
                        } else {
                            primary.category.label
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isMultiple) ElectricCyan else CyberMint,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated

@Composable
fun PremiumSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val hapticClick = rememberHapticClick()
    val interactionSource = remember { MutableInteractionSource() }
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "premiumSwitchThumbOffset"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled && !checked -> Color(0xFF2E3A47).copy(alpha = 0.55f)
            !enabled && checked -> ElectricCyan.copy(alpha = 0.35f)
            checked -> ElectricCyan
            else -> Color(0xFF3A4856)
        },
        animationSpec = tween(200),
        label = "premiumSwitchBorder"
    )
    val trackAlpha = if (enabled) 1f else 0.55f
    val trackBrush = if (checked) {
        Brush.horizontalGradient(
            listOf(
                ElectricBlue.copy(alpha = trackAlpha),
                ElectricCyan.copy(alpha = trackAlpha),
                CyberMint.copy(alpha = trackAlpha)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFF232D38).copy(alpha = if (enabled) 1f else 0.55f),
                Color(0xFF141B24).copy(alpha = if (enabled) 1f else 0.55f)
            )
        )
    }
    val thumbBrush = when {
        !enabled && checked -> Brush.verticalGradient(
            listOf(Color(0xFFB6BCC4), Color(0xFF8C949E))
        )
        !enabled && !checked -> Brush.verticalGradient(
            listOf(Color(0xFFC7CDD4), Color(0xFF8B939D))
        )
        checked -> Brush.verticalGradient(
            listOf(Color(0xFF0D1B23), Color(0xFF03080C))
        )
        else -> Brush.verticalGradient(
            listOf(Color(0xFFFFFFFF), Color(0xFFE3E8EF))
        )
    }
    val thumbEdgeColor = when {
        !enabled -> Color.Transparent
        checked -> ElectricCyan.copy(alpha = 0.35f)
        else -> Color.White.copy(alpha = 0.65f)
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    hapticClick()
                    onCheckedChange(!checked)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(52.dp)
                .height(30.dp)
                .then(
                    if (checked && enabled) {
                        Modifier.shadow(
                            elevation = 14.dp,
                            shape = CircleShape,
                            ambientColor = ElectricBlue.copy(alpha = 0.75f),
                            spotColor = ElectricCyan.copy(alpha = 0.85f)
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(CircleShape)
                .background(trackBrush, CircleShape)
                .border(1.2.dp, borderColor, CircleShape)
                .padding(4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(22.dp)
                    .then(
                        if (enabled) {
                            Modifier.shadow(
                                elevation = 3.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.6f),
                                spotColor = Color.Black.copy(alpha = 0.75f)
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clip(CircleShape)
                    .background(thumbBrush, CircleShape)
                    .border(0.7.dp, thumbEdgeColor, CircleShape)
            )
        }
    }
}

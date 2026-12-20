package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CritRed
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated

enum class PremiumButtonVariant { PRIMARY, SECONDARY, GHOST, DESTRUCTIVE }

@Composable
fun PremiumButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: PremiumButtonVariant = PremiumButtonVariant.PRIMARY,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    height: Dp = 54.dp,
    shapeRadius: Dp = 18.dp,
    fullWidth: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp)
) {
    val interaction = remember { MutableInteractionSource() }
    val hapticClick = rememberHapticClick()
    val hapticConfirm = rememberHapticConfirm()
    val canClick = enabled && !loading
    val shape = RoundedCornerShape(shapeRadius)
    val bgAlpha = if (canClick) 1f else 0.35f
    val bgBrush: Brush = when (variant) {
        PremiumButtonVariant.PRIMARY -> Brush.horizontalGradient(
            listOf(
                ElectricBlue.copy(alpha = bgAlpha),
                ElectricCyan.copy(alpha = 0.95f * bgAlpha),
                CyberMint.copy(alpha = 0.90f * bgAlpha)
            )
        )
        PremiumButtonVariant.SECONDARY -> Brush.horizontalGradient(
            listOf(
                SurfaceElevated.copy(alpha = bgAlpha),
                SurfaceElevated.copy(alpha = 0.92f * bgAlpha)
            )
        )
        PremiumButtonVariant.DESTRUCTIVE -> Brush.horizontalGradient(
            listOf(
                CritRed.copy(alpha = 0.22f * bgAlpha),
                SurfaceElevated.copy(alpha = bgAlpha)
            )
        )
        PremiumButtonVariant.GHOST -> Brush.horizontalGradient(
            listOf(Color.Transparent, Color.Transparent)
        )
    }
    val textColor = when (variant) {
        PremiumButtonVariant.PRIMARY -> Color.White
        PremiumButtonVariant.SECONDARY -> CyberMint
        PremiumButtonVariant.DESTRUCTIVE -> CritRed
        PremiumButtonVariant.GHOST -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor by animateColorAsState(
        targetValue = when {
            !canClick -> OutlineSubtle.copy(alpha = 0.5f)
            variant == PremiumButtonVariant.PRIMARY -> Color.White.copy(alpha = 0.28f)
            variant == PremiumButtonVariant.SECONDARY -> CyberMint.copy(alpha = 0.65f)
            variant == PremiumButtonVariant.DESTRUCTIVE -> CritRed.copy(alpha = 0.72f)
            else -> OutlineSubtle
        },
        animationSpec = tween(220),
        label = "premiumBtnBorder"
    )
    val contentAlpha = when {
        loading -> 0.85f
        canClick -> 1f
        else -> 0.45f
    }
    val showPrimaryShadow = variant == PremiumButtonVariant.PRIMARY && canClick
    Box(
        modifier = modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .height(height)
            .then(
                if (showPrimaryShadow) {
                    Modifier.shadow(
                        elevation = 12.dp,
                        shape = shape,
                        ambientColor = ElectricBlue.copy(alpha = 0.55f),
                        spotColor = ElectricCyan.copy(alpha = 0.70f)
                    )
                } else Modifier
            )
            .clip(shape)
            .background(bgBrush, shape)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .premiumPressScale(enabled = canClick, interactionSource = interaction)
            .then(
                if (canClick) {
                    Modifier.premiumClickable(
                        enabled = true,
                        role = Role.Button,
                        interactionSource = interaction,
                        onClick = {
                            if (variant == PremiumButtonVariant.PRIMARY || variant == PremiumButtonVariant.DESTRUCTIVE) {
                                hapticConfirm()
                            } else {
                                hapticClick()
                            }
                            onClick()
                        }
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    color = textColor,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = textColor.copy(alpha = contentAlpha),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = textColor.copy(alpha = contentAlpha)
            )
        }
    }
}

@Composable
fun PremiumIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = CyberMint,
    size: Dp = 48.dp
) {
    val interaction = remember { MutableInteractionSource() }
    val hapticClick = rememberHapticClick()
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                if (enabled) SurfaceElevated else SurfaceElevated.copy(alpha = 0.4f),
                shape
            )
            .border(
                width = 1.dp,
                color = if (enabled) OutlineSubtle else OutlineSubtle.copy(alpha = 0.5f),
                shape = shape
            )
            .premiumPressScale(enabled = enabled, interactionSource = interaction)
            .then(
                if (enabled) {
                    Modifier.premiumClickable(
                        enabled = true,
                        role = Role.Button,
                        interactionSource = interaction,
                        onClick = {
                            hapticClick()
                            onClick()
                        }
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint.copy(alpha = if (enabled) 1f else 0.4f),
            modifier = Modifier.size(22.dp)
        )
    }
}

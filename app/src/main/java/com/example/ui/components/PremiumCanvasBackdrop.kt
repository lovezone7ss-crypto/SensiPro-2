package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan

/**
 * Wave-gradient dark backdrop matching the Premium Design System reference image.
 * Renders a deep slate base with two flowing blue->cyan->mint wave bands and a
 * faint cyan perimeter glow. Safe to use as a background box in any screen.
 */
@Composable
fun PremiumCanvasBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {}
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF050A0F))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Base deep slate gradient
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF04080D),
                        Color(0xFF071018),
                        Color(0xFF040A10)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )

            // Upper wave band (blue -> cyan)
            val wave1 = Path().apply {
                moveTo(0f, h * 0.55f)
                cubicTo(
                    w * 0.25f, h * 0.20f,
                    w * 0.55f, h * 0.85f,
                    w * 1.0f, h * 0.35f
                )
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = wave1,
                brush = Brush.linearGradient(
                    colors = listOf(
                        ElectricBlue.copy(alpha = 0.0f),
                        ElectricBlue.copy(alpha = 0.30f),
                        ElectricCyan.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    start = Offset(0f, h * 0.2f),
                    end = Offset(w, h)
                )
            )

            // Lower wave band (cyan -> mint, thinner & softer)
            val wave2 = Path().apply {
                moveTo(0f, h * 0.75f)
                cubicTo(
                    w * 0.30f, h * 0.55f,
                    w * 0.55f, h * 1.05f,
                    w * 1.0f, h * 0.65f
                )
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = wave2,
                brush = Brush.linearGradient(
                    colors = listOf(
                        ElectricCyan.copy(alpha = 0.0f),
                        ElectricCyan.copy(alpha = 0.25f),
                        CyberMint.copy(alpha = 0.20f),
                        Color.Transparent
                    ),
                    start = Offset(0f, h * 0.55f),
                    end = Offset(w, h)
                )
            )

            // Faint cyan rim stroke on top edge to give the glass feel
            drawPath(
                path = Path().apply {
                    moveTo(0f, h * 0.55f)
                    cubicTo(
                        w * 0.25f, h * 0.20f,
                        w * 0.55f, h * 0.85f,
                        w * 1.0f, h * 0.35f
                    )
                },
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        ElectricCyan.copy(alpha = 0.55f),
                        CyberMint.copy(alpha = 0.45f),
                        Color.Transparent
                    )
                ),
                style = Stroke(width = 2f)
            )
        }

        // Perimeter soft border
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            ElectricBlue.copy(alpha = 0.35f),
                            ElectricCyan.copy(alpha = 0.45f),
                            CyberMint.copy(alpha = 0.35f),
                            ElectricBlue.copy(alpha = 0.25f)
                        )
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
        )

        content()
    }
}

/**
 * Banner wrapper used inside PremiumCanvasBackdrop on the reference image.
 * Shows "Premium Design System" right-aligned, with subtitle.
 */
@Composable
fun PremiumDesignBanner(
    modifier: Modifier = Modifier,
    titleLine1: String = "Premium",
    titleLine2: String = "Design System",
    subtitle: String = "Smooth  •  Elegant  •  Professional"
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        contentAlignment = Alignment.BottomEnd
    ) {
        androidx.compose.foundation.layout.Column(
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = titleLine1,
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 26.sp,
                style = androidx.compose.ui.text.TextStyle(
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    letterSpacing = 0.5.sp
                )
            )
            Text(
                text = titleLine2,
                color = ElectricCyan,
                fontWeight = FontWeight.Black,
                fontSize = 30.sp,
                style = androidx.compose.ui.text.TextStyle(
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    letterSpacing = 0.5.sp
                )
            )
            androidx.compose.foundation.layout.Spacer(
                modifier = Modifier.height(6.dp)
            )
            Text(
                text = subtitle,
                color = Color(0xFF9AA7B8),
                fontSize = 13.sp,
                letterSpacing = 0.4.sp
            )
        }
    }
}

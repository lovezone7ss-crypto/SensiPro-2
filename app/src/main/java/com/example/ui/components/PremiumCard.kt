package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyberMint
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceGraphite

@Composable
fun PremiumCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    glowAccent: Color = CyberMint,
    showTopHighlight: Boolean = true,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.55f),
                spotColor = glowAccent.copy(alpha = 0.32f)
            )
            .clip(shape)
            .background(SurfaceGraphite, shape)
    ) {
        Surface(
            color = Color.Transparent,
            shape = shape,
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        glowAccent.copy(alpha = 0.55f),
                        OutlineSubtle,
                        OutlineSubtle
                    )
                )
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(contentPadding)) {
                if (showTopHighlight) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        glowAccent.copy(alpha = 0.0f),
                                        glowAccent.copy(alpha = 0.55f),
                                        glowAccent.copy(alpha = 0.0f)
                                    )
                                )
                            )
                            .padding(vertical = 0.5.dp)
                    ) {
                        Spacer(modifier = Modifier.fillMaxWidth().padding(top = 1.dp))
                    }
                }
                content()
            }
        }
    }
}

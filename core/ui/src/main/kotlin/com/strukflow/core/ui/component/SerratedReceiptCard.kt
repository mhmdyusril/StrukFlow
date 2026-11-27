package com.strukflow.core.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Thermal receipt card with a crisp serrated zigzag bottom edge.
 */
@Composable
fun SerratedReceiptCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(containerColor)
                .border(
                    width = 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                ),
            content = content
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
        ) {
            val toothWidth = 14.dp.toPx()
            val toothHeight = size.height
            val count = (size.width / toothWidth).toInt().coerceAtLeast(6)
            val actualStep = size.width / count

            val fillPath = Path().apply {
                moveTo(0f, 0f)
                var x = 0f
                for (i in 0 until count) {
                    lineTo(x + actualStep / 2f, toothHeight)
                    lineTo(x + actualStep, 0f)
                    x += actualStep
                }
                close()
            }
            drawPath(path = fillPath, color = containerColor)

            val strokePath = Path().apply {
                moveTo(0f, 0f)
                var x = 0f
                for (i in 0 until count) {
                    lineTo(x + actualStep / 2f, toothHeight)
                    lineTo(x + actualStep, 0f)
                    x += actualStep
                }
            }
            drawPath(path = strokePath, color = borderColor, style = Stroke(width = 1.dp.toPx()))
        }
    }
}

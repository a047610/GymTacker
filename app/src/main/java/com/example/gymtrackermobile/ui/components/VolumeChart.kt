package com.example.gymtrackermobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Gráfico de barras desenhado à mão no Canvas, sem biblioteca.
 * A barra mais alta toca na linha de cima; as outras são proporcionais.
 */
@Composable
fun VolumeChart(
    values: List<Double>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    description: String,
    modifier: Modifier = Modifier
) {
    val selectedColor = MaterialTheme.colorScheme.primary
    val barColor = selectedColor.copy(alpha = 0.5f)
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val currentOnSelect by rememberUpdatedState(onSelect)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp)
            .semantics { contentDescription = description }
            .pointerInput(values.size) {
                detectTapGestures { tap ->
                    if (values.isNotEmpty()) {
                        // Conta a faixa toda, não só a barra: é mais fácil de acertar
                        val slot = size.width.toFloat() / values.size
                        currentOnSelect((tap.x / slot).toInt().coerceIn(0, values.lastIndex))
                    }
                }
            }
    ) {
        val hairline = 1.dp.toPx()
        drawLine(lineColor, Offset(0f, 0f), Offset(size.width, 0f), hairline)

        val max = values.maxOrNull() ?: 0.0
        if (max > 0.0) {
            val slot = size.width / values.size
            val barWidth = minOf(24.dp.toPx(), slot - 2.dp.toPx())
            values.forEachIndexed { index, value ->
                val barHeight = (value / max).toFloat() * size.height
                val left = slot * index + (slot - barWidth) / 2
                val radius = minOf(4.dp.toPx(), barHeight)
                val bar = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = Rect(left, size.height - barHeight, left + barWidth, size.height),
                            topLeft = CornerRadius(radius),
                            topRight = CornerRadius(radius)
                        )
                    )
                }
                drawPath(bar, if (index == selectedIndex) selectedColor else barColor)
            }
        }

        drawLine(lineColor, Offset(0f, size.height), Offset(size.width, size.height), hairline)
    }
}

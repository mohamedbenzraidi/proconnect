package com.mohamedbenzraidi.proconnect.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Motif d'étoiles à huit branches (deux carrés superposés, l'un tourné de 45°), tracé en traits fins.
 * Seul élément décoratif de l'app : bandeau de la connexion et du profil.
 * À placer dans une `Box` avec `Modifier.matchParentSize()` pour couvrir tout le bandeau.
 */
@Composable
fun ZelligePattern(modifier: Modifier = Modifier, color: Color = Color.White.copy(alpha = 0.09f)) {
    Canvas(modifier.clipToBounds()) {
        val cell = 64.dp.toPx()
        val radius = cell * 0.36f
        val stroke = Stroke(width = 1.dp.toPx())
        val star = Path().apply {
            for (square in 0..1) {
                for (corner in 0..4) {
                    val angle = Math.toRadians(45.0 * square + 90.0 * corner + 45.0)
                    val x = (radius * cos(angle)).toFloat()
                    val y = (radius * sin(angle)).toFloat()
                    if (corner == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
        }
        var row = 0
        var y = 0f
        while (y < size.height + cell) {
            // Une rangée sur deux décalée d'une demi-cellule, comme un pavage.
            var x = if (row % 2 == 0) 0f else cell / 2
            while (x < size.width + cell) {
                val center = Offset(x, y)
                translate(center.x, center.y) { drawPath(star, color, style = stroke) }
                x += cell
            }
            y += cell / 2
            row++
        }
    }
}

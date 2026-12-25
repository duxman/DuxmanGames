package com.duxman.bingo.comun

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.duxman.bingo.core.Carton

/** Bola de bingo con volumen: color con brillo arriba a la izquierda y el número sobre blanco. */
@Composable
fun Bola(numero: Int, lado: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(lado).drawBehind {
            val base = colorDeBola(numero)
            val luz = Offset(size.width * 0.32f, size.height * 0.24f)
            drawCircle(Brush.radialGradient(0f to lerp(base, Color.White, 0.55f), 0.45f to base, 1f to lerp(base, Color.Black, 0.45f), center = luz, radius = size.minDimension * 0.85f))
            // El círculo blanco se aplana un poco hacia la luz para que parezca pintado en una esfera.
            val r = size.minDimension * 0.33f
            drawCircle(Brush.radialGradient(0f to Color.White, 0.7f to Color.White, 1f to Color(0xFFDCE0EC), center = luz, radius = size.minDimension * 0.75f), r)
        }
            .semantics(mergeDescendants = true) { contentDescription = "Bola $numero" },
        contentAlignment = Alignment.Center,
    ) {
        // El tamaño sigue a la bola, no al ajuste de letra del móvil, para que el número no se corte.
        val letra = with(LocalDensity.current) { (lado * 0.38f).toSp() }
        Text(
            "$numero", color = Color(0xFF1B2559), fontSize = letra, lineHeight = letra, fontWeight = FontWeight.Black,
            // Subrayados, el 6 y el 9 no se confunden.
            textDecoration = if (numero == 6 || numero == 9) TextDecoration.Underline else null,
        )
    }
}

/**
 * Cartón de 3 × 9, con los [marcados] en amarillo.
 */
@Composable
fun RejillaCarton(
    carton: Carton,
    marcados: Set<Int>,
    modifier: Modifier = Modifier,
    altoCelda: Dp = 44.dp,
    alTocar: ((Int) -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.outlineVariant).border(1.dp, c.outlineVariant, RoundedCornerShape(10.dp)),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        carton.filas.forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                fila.forEach { n ->
                    val marcado = n in marcados
                    val fondo = when { n == null -> c.surfaceVariant; marcado -> c.tertiary; else -> c.surfaceContainerLow }
                    var celda = Modifier.weight(1f).height(altoCelda).background(fondo)
                    if (n != null) {
                        if (alTocar != null) celda = celda.clickable { alTocar(n) }
                        celda = celda.semantics(mergeDescendants = true) { selected = marcado }
                    }
                    Box(celda, contentAlignment = Alignment.Center) {
                        if (n != null) {
                            val letra = with(LocalDensity.current) { 19.dp.toSp() }
                            Text("$n", fontSize = letra, fontWeight = FontWeight.Bold, color = if (marcado) c.onTertiary else c.onSurface, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** Tablero con los 90 números y los que ya han salido. */
@Composable
fun Tablero(salidas: Set<Int>, ultima: Int?, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        (1..90).chunked(10).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                fila.forEach { n ->
                    val salida = n in salidas
                    Box(
                        Modifier.weight(1f).height(27.dp).clip(RoundedCornerShape(6.dp))
                            .background(when { n == ultima -> c.tertiary; salida -> colorDeBola(n); else -> c.surfaceVariant })
                            .semantics(mergeDescendants = true) { selected = salida },
                        contentAlignment = Alignment.Center,
                    ) {
                        val letra = with(LocalDensity.current) { 14.dp.toSp() }
                        Text(
                            "$n", fontSize = letra, lineHeight = letra, fontWeight = if (salida) FontWeight.Bold else FontWeight.Normal,
                            color = when { n == ultima -> c.onTertiary; salida -> Color.White; else -> c.onSurfaceVariant },
                        )
                    }
                }
            }
        }
    }
}

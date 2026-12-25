package com.duxman.bingo.bombo

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.duxman.bingo.comun.Bola
import com.duxman.bingo.comun.colorDeBola
import com.duxman.bingo.core.Dinero
import com.duxman.bingo.core.Motes
import com.duxman.bingo.core.Partida
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun PantallaBombo(m: ModeloBombo, comprobar: () -> Unit) {
    val p = m.partida
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (val e = p.enJuego) {
                    null -> "Partida terminada"
                    else -> "${e.nombre()}: ${Dinero.texto(p.importeDe(e))}"
                },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            )
            Text("${p.bolas.size} de ${Partida.BOLAS}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val bola = p.ultimaBola
            if (m.girando || bola == null) {
                Bombo(m.girando, p.bolas.toSet(), min(maxWidth, maxHeight))
            } else {
                BolaGrande(bola, if (m.motes) Motes.de(bola) else null, min(maxWidth * 0.86f, maxHeight - 96.dp))
            }
        }

        // La que se ve en grande no se repite aquí.
        val previas = if (m.girando) p.bolas.takeLast(6) else p.bolas.dropLast(1).takeLast(6)
        Row(Modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            previas.reversed().forEach { Bola(it, 44.dp) }
        }

        if (p.puedeSacar || m.girando) {
            Button(
                onClick = { if (m.automatico) m.ponerAutomatico(false) else m.sacar() },
                enabled = m.automatico || !m.girando,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            ) {
                Text(
                    when { m.automatico -> "Parar"; else -> "Sacar bola" },
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                )
            }
        } else {
            Text(
                when {
                    p.terminada -> "Empieza otra partida en la pestaña Partida."
                    p.aspirantes.isNotEmpty() -> "Reparte el premio para seguir sacando bolas."
                    else -> "Ya han salido las 90 bolas."
                },
                Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { m.ponerAutomatico(true) }, enabled = p.puedeSacar && !m.automatico, modifier = Modifier.weight(1f)) { Text("Automático", maxLines = 1) }
            OutlinedButton(onClick = comprobar, enabled = !p.terminada, modifier = Modifier.weight(1f)) { Text(if (p.bolas.isEmpty()) "Registrar" else "Comprobar", maxLines = 1) }
        }
    }
}

/** La bola sale disparada del bombo, gira y se queda en grande con su mote debajo. */
@Composable
private fun BolaGrande(numero: Int, mote: String?, lado: Dp) {
    val salida = remember(numero) { Animatable(0f) }
    val rotulo = remember(numero) { Animatable(0f) }
    LaunchedEffect(numero) { salida.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessLow)) }
    LaunchedEffect(numero) { rotulo.animateTo(1f, tween(350, delayMillis = 450)) }
    Column(
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Bola(
            numero, lado,
            Modifier.graphicsLayer {
                val v = salida.value
                scaleX = 0.12f + 0.88f * v; scaleY = scaleX
                rotationZ = (1f - v) * -400f
                translationY = (1f - v) * size.height * 0.6f
            },
        )
        if (mote != null) Text(
            mote,
            Modifier.heightIn(min = 64.dp).graphicsLayer { alpha = rotulo.value; translationY = (1f - rotulo.value) * 30f },
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2,
        )
    }
}

/** Bombo de alambre con las bolas que quedan. Al girar, las bolas saltan dentro. */
@Composable
private fun Bombo(girando: Boolean, salidas: Set<Int>, lado: Dp) {
    val giro = remember { Animatable(0f) }
    LaunchedEffect(girando) {
        if (girando) { giro.snapTo(0f); giro.animateTo(1f, tween(ModeloBombo.GIRO_MS.toInt(), easing = LinearEasing)) } else giro.snapTo(0f)
    }
    // Unas cuantas de las que quedan, repartidas por colores.
    val dentro = remember(salidas) { ((1..90) - salidas).let { q -> q.filterIndexed { i, _ -> i % (q.size / 24 + 1) == 0 } } }
    val c = MaterialTheme.colorScheme
    Canvas(Modifier.size(lado).semantics { contentDescription = if (girando) "El bombo está girando" else "Bombo parado" }) {
        val r = size.minDimension * 0.38f
        val centro = Offset(size.width / 2, size.height * 0.44f)
        val t = giro.value
        // Arranca con ganas y frena al final.
        val vueltas = 3.2f * (1 - (1 - t) * (1 - t))
        val fuerza = if (girando) sin(PI.toFloat() * t).let { sqrt(it.coerceAtLeast(0f)) } else 0f

        // Patas y base
        val pie = size.height * 0.95f
        val grosor = r * 0.07f
        listOf(-1, 1).forEach { s ->
            drawLine(c.outline, centro, Offset(centro.x + s * r * 0.85f, pie), grosor, StrokeCap.Round)
        }
        drawRoundRect(c.outline, Offset(centro.x - r, pie - grosor / 2), Size(r * 2, grosor * 1.4f), CornerRadius(grosor))
        drawCircle(c.surfaceContainerLow, r, centro)

        val rb = r * 0.125f
        dentro.forEachIndexed { i, n ->
            // En reposo, montón al fondo por capas; en marcha, cada bola da tumbos a su aire.
            var capa = 0; var resto = i; var caben = 6
            while (resto >= caben) { resto -= caben; capa++; caben = 7 + capa / 2 }
            val yq = r * 0.80f - capa * rb * 1.75f
            val ancho = sqrt((r * r * 0.80f - yq * yq).coerceAtLeast(0f))
            val xq = if (caben == 1) 0f else -ancho + 2 * ancho * resto / (caben - 1)
            val fase = i * 2.399f
            val rad = r * (0.25f + 0.58f * abs(sin(t * 19f + fase * 1.7f)))
            val ang = fase + vueltas * 2 * PI.toFloat() * (0.8f + 0.4f * (i % 5) / 4f)
            val x = xq + (rad * cos(ang) - xq) * fuerza
            val y = yq + (rad * sin(ang) - yq) * fuerza
            drawCircle(colorDeBola(n), rb, centro + Offset(x, y))
            drawCircle(Color.White, rb * 0.55f, centro + Offset(x, y))
        }

        // Alambres: meridianos que giran, vistos de frente
        val trazo = Stroke(r * 0.018f)
        for (k in 0 until 6) {
            val a = cos(vueltas * 2 * PI.toFloat() + k * PI.toFloat() / 6)
            val medio = r * abs(a)
            drawOval(c.outline.copy(alpha = 0.75f), Offset(centro.x - medio, centro.y - r), Size(medio * 2, r * 2), style = trazo)
        }
        drawCircle(c.primary, r, centro, style = Stroke(r * 0.05f))
        // Manivela
        val am = vueltas * 2 * PI.toFloat() + 0.6f
        val mano = centro + Offset(cos(am), sin(am)) * (r * 0.42f)
        drawLine(c.primary, centro, mano, grosor, StrokeCap.Round)
        drawCircle(c.primary, grosor * 1.1f, centro)
        drawCircle(c.tertiary, grosor * 1.5f, mano)
    }
}

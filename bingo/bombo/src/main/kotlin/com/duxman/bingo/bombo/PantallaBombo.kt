package com.duxman.bingo.bombo

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.duxman.bingo.comun.Bola
import com.duxman.bingo.core.Dinero
import com.duxman.bingo.core.Motes
import com.duxman.bingo.core.Partida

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
                BolaGrande(bola, if (m.motes) Motes.de(bola) else null, min(maxWidth * 0.86f, maxHeight - 96.dp).coerceAtLeast(56.dp))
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

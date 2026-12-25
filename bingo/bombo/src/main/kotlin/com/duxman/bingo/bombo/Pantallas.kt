package com.duxman.bingo.bombo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.duxman.bingo.comun.Bola
import com.duxman.bingo.comun.Tablero
import com.duxman.bingo.core.Carton
import com.duxman.bingo.core.Dinero
import com.duxman.bingo.core.Partida
import com.duxman.bingo.core.Premio
import com.duxman.bingo.core.Reparto
import com.duxman.bingo.core.nombres
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
private fun Pagina(contenido: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp), content = contenido,
)

@Composable
private fun Bloque(titulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            contenido()
        }
    }
}

@Composable
private fun Dato(nombre: String, valor: String) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(nombre, Modifier.weight(1f))
    Text(valor, fontWeight = FontWeight.Bold)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaTablero(m: ModeloBombo, comprobar: () -> Unit) = Pagina {
    val p = m.partida
    Tablero(p.bolas.toSet(), p.ultimaBola)
    OutlinedButton(onClick = comprobar, enabled = p.bolas.isNotEmpty() && !p.terminada, modifier = Modifier.fillMaxWidth()) { Text("Comprobar un cartón") }
    Bloque("Bolas por orden de salida") {
        if (p.bolas.isEmpty()) Text("Aún no ha salido ninguna.")
        else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            p.bolas.forEach { Bola(it, 40.dp) }
        }
    }
}

@Composable
fun PantallaPremios(m: ModeloBombo, comprobar: () -> Unit) = Pagina {
    val p = m.partida
    val enJuego = p.enJuego
    if (enJuego != null && p.aspirantes.isNotEmpty()) Bloque("¡${enJuego.nombre()}! ${Dinero.texto(p.importeDe(enJuego))}") {
        p.aspirantes.forEachIndexed { i, g ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(g.nombre, fontWeight = FontWeight.Bold)
                    val carton = Carton.deClave(g.clave)
                    val bola = carton?.let(p::comprobar)
                    Text(
                        (carton?.codigo?.let { "Cartón $it" } ?: "Cartón de papel") + (bola?.let { ", hecho en la bola $it de ${p.bolas.size}" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { m.quitarAspirante(i) }) { Icon(Icons.Default.Close, "Quitar a ${g.nombre}") }
            }
        }
        val n = p.aspirantes.size
        val cada = Dinero.texto(p.importeDe(enJuego) / n)
        Text(if (n == 1) "Se lo lleva todo: $cada" else "$n cartones ganadores: $cada para cada uno", fontWeight = FontWeight.Bold)
        OutlinedButton(onClick = comprobar, modifier = Modifier.fillMaxWidth()) { Text("Añadir otro ganador") }
        Button(onClick = m::repartir, modifier = Modifier.fillMaxWidth()) { Text("Repartir ${enJuego.nombre().lowercase()}") }
    }

    Bloque("Premios de esta partida") {
        Premio.entries.forEach { premio ->
            val r = p.repartoDe(premio)
            if (r != null) FichaReparto(r)
            else Dato(premio.nombre() + if (premio == enJuego) " (en juego)" else "", Dinero.texto(p.importeDe(premio)))
        }
        if (p.puedeDeshacerReparto) TextButton(onClick = m::deshacerReparto) { Text("Corregir el último reparto") }
        else if (enJuego != null && p.aspirantes.isEmpty()) {
            OutlinedButton(onClick = comprobar, enabled = p.bolas.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Comprobar un cartón") }
        }
    }

    Bloque("Contador de premios") {
        val c = m.contador
        Dato("Líneas", "${c.lineas}")
        Dato("Bingos", "${c.bingos}")
        Dato("Dinero repartido", Dinero.texto(c.repartido))
        Dato("Partidas terminadas", "${c.partidas}")
    }

    if (m.anteriores.isNotEmpty()) Bloque("Partidas anteriores") {
        val fecha = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale("es", "ES")) }
        m.anteriores.take(50).forEachIndexed { i, a ->
            if (i > 0) HorizontalDivider()
            Text("${fecha.format(Date(a.inicio))} · ${a.cartonesVendidos} cartones · ${a.bolas.size} bolas", color = MaterialTheme.colorScheme.onSurfaceVariant)
            a.repartos.forEach { FichaReparto(it) }
        }
        var preguntar by remember { mutableStateOf(false) }
        TextButton(onClick = { preguntar = true }) { Text("Borrar historial") }
        if (preguntar) Pregunta(
            "¿Borrar las partidas anteriores?", "El contador de premios empezará de cero, salvo lo de la partida actual.", "Borrar",
            si = { m.borrarHistorial(); preguntar = false }, no = { preguntar = false },
        )
    }
}

@Composable
private fun FichaReparto(r: Reparto) = Column {
    Dato(r.premio.nombre(), Dinero.texto(r.importe))
    val quienes = r.ganadores.nombres().joinToString()
    Text(
        (if (r.ganadores.size == 1) quienes else "$quienes: ${Dinero.texto(r.porGanador)} por cartón") +
            (if (r.sobrante > 0) ". Céntimos sueltos: ${r.sobrante}" + (if (r.premio == Premio.LINEA) ", que pasan al bingo." else ".") else ""),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun PantallaPartida(m: ModeloBombo, registrar: () -> Unit) = Pagina {
    val p = m.partida
    var preguntar by remember { mutableStateOf(false) }
    Button(onClick = { if (p.bolas.isEmpty() || p.terminada) m.nuevaPartida() else preguntar = true }, modifier = Modifier.fillMaxWidth()) { Text("Nueva partida") }
    if (preguntar) Pregunta(
        "¿Empezar otra partida?", "La actual se queda como está y las bolas vuelven al bombo.", "Empezar otra",
        si = { m.nuevaPartida(); preguntar = false }, no = { preguntar = false },
    )

    Bloque("Dinero") {
        // La clave hace que los campos se vacíen al empezar otra partida.
        var precio by rememberSaveable(p.inicio) { mutableStateOf(Dinero.numero(p.precioCarton)) }
        var aparte by rememberSaveable(p.inicio) { mutableStateOf(p.cartonesAparte.takeIf { it > 0 }?.toString().orEmpty()) }
        OutlinedTextField(
            precio, { precio = it.take(7); Dinero.leer(it)?.let { c -> m.ponerDinero(precio = c) } },
            Modifier.fillMaxWidth(), enabled = p.dineroEditable, label = { Text("Precio del cartón") }, suffix = { Text("€") },
            isError = Dinero.leer(precio) == null, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
            aparte, { t -> aparte = t.filter { it.isDigit() }.take(4); m.ponerDinero(aparte = aparte.toIntOrNull() ?: 0) },
            Modifier.fillMaxWidth(), enabled = p.dineroEditable, label = { Text("Cartones vendidos sin registrar") },
            supportingText = { Text("Los registrados se suman solos.") },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Dato("Bote (${p.cartonesVendidos} cartones)", Dinero.texto(p.bote))
        Text("Línea ${p.porcentajeLinea} %, bingo ${100 - p.porcentajeLinea} %")
        Slider(
            p.porcentajeLinea.toFloat(), { m.ponerDinero(linea = (it / 5).roundToInt() * 5) },
            enabled = p.dineroEditable, valueRange = 5f..95f, steps = 17,
        )
        Dato("Línea", Dinero.texto(p.importeLinea))
        Dato("Bingo", Dinero.texto(p.importeBingo))
        if (!p.dineroEditable) Text("Ya hay un premio repartido: podrás cambiarlo en la próxima partida.", style = MaterialTheme.typography.bodyMedium)
        else if (p.porcentajeLinea != 50) TextButton(onClick = { m.ponerDinero(linea = 50) }) { Text("Repartir a partes iguales") }
    }

    Bloque("Jugadores y cartones registrados") {
        if (m.errorRed) {
            Text("No se ha podido abrir la conexión para los jugadores.", color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = m::abrirRed) { Text("Reintentar") }
        }
        if (p.jugadores.isEmpty()) Text("Comparte la wifi de este móvil (zona wifi) o usad todos la misma red. Quien entre en Bingo, «Cartones», desde su móvil aparecerá aquí.")
        p.jugadores.forEach { j ->
            val sinMovil = j.id.startsWith(ModeloBombo.SIN_MOVIL)
            val conectado = m.estaConectado(j.id)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(j.nombre, fontWeight = FontWeight.Bold)
                    val n = j.claves.size
                    Text(
                        "$n ${if (n == 1) "cartón" else "cartones"}, ${Dinero.texto(p.precioCarton * n)}" + when { sinMovil -> " · sin móvil"; conectado -> ""; else -> " · desconectado" },
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!conectado && p.bolas.isEmpty()) IconButton(onClick = { m.quitarJugador(j.id) }) { Icon(Icons.Default.Close, "Quitar a ${j.nombre}") }
            }
        }
        if (p.bolas.isEmpty()) OutlinedButton(onClick = registrar, modifier = Modifier.fillMaxWidth()) { Text("Registrar cartón con foto") }
        val esperan = m.conectados.values.filter { h -> p.jugadores.none { it.id == h.id } }
        if (esperan.isNotEmpty()) Text("Esperan a la próxima partida: ${esperan.joinToString { it.nombre }}")
    }

    Bloque("Sonido y ritmo") {
        Opcion("Cantar los números", m.voz, m::ponerVoz)
        Opcion("Motes graciosos", m.motes, m::ponerMotes)
        Opcion("Bombo y efectos", m.efectos, m::ponerEfectos)
        Text("En automático, ${m.pausa} segundos entre bolas")
        Slider(m.pausa.toFloat(), { m.ponerPausa(it.roundToInt()) }, valueRange = 2f..12f, steps = 9)
    }
}

@Composable
private fun Opcion(texto: String, valor: Boolean, cambiar: (Boolean) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(texto, Modifier.weight(1f))
    Switch(valor, cambiar)
}

@Composable
private fun Pregunta(titulo: String, texto: String, confirmar: String, si: () -> Unit, no: () -> Unit) = AlertDialog(
    onDismissRequest = no, title = { Text(titulo) }, text = { Text(texto) },
    confirmButton = { TextButton(onClick = si) { Text(confirmar) } }, dismissButton = { TextButton(onClick = no) { Text("Cancelar") } },
)

package com.duxman.bingo.bombo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.duxman.bingo.comun.EntradaCarton
import com.duxman.bingo.comun.RejillaCarton
import com.duxman.bingo.core.Carton
import com.duxman.bingo.core.Ganador
import com.duxman.bingo.core.Premio

/** Antes de la primera bola registra cartones; después comprueba si tienen premio. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaComprobar(m: ModeloBombo, cerrar: () -> Unit, alTerminar: (Pestana) -> Unit) {
    BackHandler(onBack = cerrar)
    val p = m.partida
    var nombre by rememberSaveable { mutableStateOf("") }
    var carton by remember { mutableStateOf<Carton?>(null) }
    val registrando = p.bolas.isEmpty()
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (registrando) "Registrar cartón" else "Comprobar " + (p.enJuego?.nombre()?.lowercase() ?: "cartón")) },
            navigationIcon = { IconButton(onClick = cerrar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
        )
    }) { margen ->
        Column(
            Modifier.fillMaxSize().padding(margen).consumeWindowInsets(margen).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EntradaCarton { carton = it }
            val c = carton ?: return@Column
            if (registrando) Registro(m, c, nombre, { nombre = it }) { alTerminar(Pestana.PARTIDA) }
            else Resultado(m, c, nombre, { nombre = it }) { alTerminar(Pestana.PREMIOS) }
        }
    }
}

@Composable
private fun CampoNombre(rotulo: String, nombre: String, cambiar: (String) -> Unit) = OutlinedTextField(
    nombre, { cambiar(it.take(24)) }, Modifier.fillMaxWidth(), label = { Text(rotulo) }, singleLine = true,
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
)

@Composable
private fun Registro(m: ModeloBombo, carton: Carton, nombre: String, cambiarNombre: (String) -> Unit, hecho: () -> Unit) {
    RejillaCarton(carton, emptySet())
    val dueno = m.partida.jugadorDe(carton.clave)
    if (dueno != null) { Text("Este cartón ya lo tiene ${dueno.nombre}."); return }
    CampoNombre("Nombre del jugador", nombre, cambiarNombre)
    Button(
        onClick = { if (m.registrar(nombre.trim(), carton.clave)) hecho() },
        enabled = nombre.isNotBlank(), modifier = Modifier.fillMaxWidth(),
    ) { Text("Registrar en esta partida") }
}

@Composable
private fun Resultado(m: ModeloBombo, carton: Carton, nombre: String, cambiarNombre: (String) -> Unit, alApuntar: () -> Unit) {
    val p = m.partida
    val salidas = p.bolas.toSet()
    val premio = p.enJuego ?: return
    val hecha = p.comprobar(carton)
    val jugador = p.jugadorDe(carton.clave)
    RejillaCarton(carton, carton.numeros intersect salidas)
    if (hecha == null) {
        val faltan = if (premio == Premio.LINEA) carton.filas.minOf { f -> f.count { it != null && it !in salidas } }
        else carton.numeros.count { it !in salidas }
        Text("No hay ${premio.nombre().lowercase()}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.error)
        Text(if (faltan == 1) "Falta 1 número." else "Faltan $faltan números.")
        return
    }
    Text("¡${premio.nombre()} correcta!".let { if (premio == Premio.BINGO) "¡Bingo correcto!" else it }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
    Text(
        if (hecha == p.bolas.size) "La ha completado con la última bola, la ${p.bolas.last()}."
        else "Lo tenía desde la bola ${p.bolas[hecha - 1]}. Después han salido ${p.bolas.size - hecha} más.",
    )
    if (jugador == null && p.jugadores.isNotEmpty()) Text("Este cartón no está registrado en la partida: comprueba que está pagado.")
    if (p.aspirantes.any { it.clave == carton.clave }) { Text("Este cartón ya está apuntado."); return }
    if (jugador == null) CampoNombre("Nombre de quien gana", nombre, cambiarNombre)
    Button(
        onClick = {
            m.apuntar(Ganador(jugador?.nombre ?: nombre.trim().ifEmpty { "Ganador ${p.aspirantes.size + 1}" }, carton.clave))
            alApuntar()
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(if (jugador != null) "Apuntar a ${jugador.nombre}" else "Apuntar ganador") }
}

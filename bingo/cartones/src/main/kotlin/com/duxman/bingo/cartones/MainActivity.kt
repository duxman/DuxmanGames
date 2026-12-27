package com.duxman.bingo.cartones

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.duxman.bingo.comun.Bola
import com.duxman.bingo.comun.EntradaCarton
import com.duxman.bingo.comun.RejillaCarton
import com.duxman.bingo.comun.TemaBingo
import com.duxman.bingo.core.Carton
import com.duxman.bingo.core.Dinero
import com.duxman.bingo.core.Motes
import com.duxman.bingo.core.Premio
import com.duxman.bingo.core.red.DeBombo

class MainActivity : ComponentActivity() {
    private val modelo: ModeloCartones by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { TemaBingo { AppCartones(modelo, salir = ::finish) } }
    }

    override fun onStart() { super.onStart(); modelo.alVerse(true) }
    override fun onStop() { super.onStop(); if (!isChangingConfigurations) modelo.alVerse(false) }
}

private fun Premio.nombre() = if (this == Premio.LINEA) "línea" else "bingo"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppCartones(m: ModeloCartones, salir: () -> Unit = {}) {
    var dePapel by rememberSaveable { mutableStateOf(false) }
    if (dePapel) { PantallaPapel(m) { dePapel = false }; return }
    val contexto = LocalContext.current
    val estado = m.estado
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mis cartones", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = salir) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                actions = {
                    if (m.cartones.isNotEmpty()) IconButton(onClick = { compartirPdf(contexto, m.cartones) }) { Icon(Icons.Default.Share, "Imprimir o compartir en PDF") }
                },
            )
        },
        bottomBar = { if (estado != null && m.inscrito) BarraCantar(m, estado) },
    ) { margen ->
        Column(Modifier.fillMaxSize().padding(margen).consumeWindowInsets(margen).imePadding()) {
        // Fija arriba, para no perder de vista la bola al bajar por los cartones.
        if (estado != null && estado.bolas.isNotEmpty()) UltimasBolas(estado)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Mientras se prepara la partida, la conexión va arriba; jugando, estorbaría.
            if (m.editable) { Eleccion(m) { dePapel = true }; Conexion(m) }
            m.cartones.forEachIndexed { i, c -> FichaCarton(m, c, i + 1) }
            if (m.datos.tachados.values.any { it.isNotEmpty() }) TextButton(onClick = m::borrarMarcas) { Text("Borrar mis marcas") }
            if (!m.editable) Conexion(m)
        }
        }
    }
    m.respuesta?.takeIf { !it.correcto }?.let { r ->
        AlertDialog(
            onDismissRequest = { m.respuesta = null }, title = { Text("Todavía no tienes ${r.premio.nombre()}") },
            text = { Text("El bombo ha revisado tus cartones y falta algún número por salir.") },
            confirmButton = { TextButton(onClick = { m.respuesta = null }) { Text("Seguir jugando") } },
        )
    }
}

@Composable
private fun Bloque(contenido: @Composable ColumnScope.() -> Unit) = Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = contenido)
}

@Composable
private fun Eleccion(m: ModeloCartones, foto: () -> Unit) = Bloque {
    var cuantos by rememberSaveable { mutableIntStateOf(m.cartones.size.coerceAtLeast(1)) }
    var preguntar by remember { mutableStateOf(false) }
    Text("¿Con cuántos cartones juegas?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        (1..Carton.MAXIMO).forEach { n ->
            SegmentedButton(n == cuantos, { cuantos = n }, SegmentedButtonDefaults.itemShape(n - 1, Carton.MAXIMO), icon = {}) { Text("$n") }
        }
    }
    Button(onClick = { if (m.cartones.isEmpty()) m.crear(cuantos) else preguntar = true }, modifier = Modifier.fillMaxWidth()) {
        Text(if (cuantos == 1) "Crear 1 cartón" else "Crear $cuantos cartones")
    }
    OutlinedButton(onClick = foto, enabled = m.cartones.size < Carton.MAXIMO, modifier = Modifier.fillMaxWidth()) { Text("Añadir uno de papel con foto") }
    if (preguntar) AlertDialog(
        onDismissRequest = { preguntar = false }, title = { Text("¿Cambiar tus cartones?") }, text = { Text("Los que tienes ahora se borran.") },
        confirmButton = { TextButton(onClick = { m.crear(cuantos); preguntar = false }) { Text("Crear nuevos") } },
        dismissButton = { TextButton(onClick = { preguntar = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun FichaCarton(m: ModeloCartones, c: Carton, posicion: Int) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val marcados = m.marcados(c)
    val lineas = c.filas.count { f -> f.all { it == null || it in marcados } }
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            c.codigo?.let { "Cartón $posicion · $it" } ?: "Cartón $posicion · de papel",
            Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
        )
        if (lineas > 0) Surface(color = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary, shape = MaterialTheme.shapes.small) {
            Text(when (lineas) { 3 -> "¡Bingo!"; 2 -> "2 líneas"; else -> "¡Línea!" }, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), fontWeight = FontWeight.Black)
        }
        if (m.editable) IconButton(onClick = { m.quitar(c) }) { Icon(Icons.Default.Close, "Quitar el cartón $posicion") }
    }
    RejillaCarton(c, marcados, altoCelda = 48.dp) { m.tocar(c, it) }
}

@Composable
private fun UltimasBolas(e: DeBombo.Estado) = Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
    val ultima = e.bolas.last()
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Bola(ultima, 80.dp)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(Motes.de(ultima), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                e.bolas.dropLast(1).takeLast(4).reversed().forEach { Bola(it, 30.dp) }
                Text("${e.bolas.size} de 90", Modifier.padding(start = 6.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Conexion(m: ModeloCartones) = Bloque {
    val e = m.estado
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Jugar por wifi", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Switch(m.datos.porWifi, m::ponerWifi)
    }
    OutlinedTextField(
        m.datos.nombre, m::ponerNombre, Modifier.fillMaxWidth(), label = { Text("Tu nombre") }, singleLine = true, enabled = m.editable,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
    )
    if (!m.datos.porWifi) { Text("Conéctate a la wifi del móvil que lleva el bombo y actívalo para recibir las bolas y cantar los premios."); return@Bloque }
    Text(
        when {
            e == null -> "Buscando el bombo… Comprueba que estás en su wifi y que tiene el bombo abierto."
            m.cartones.isEmpty() -> "Conectado. Elige tus cartones para entrar en la partida."
            m.inscrito -> "Dentro de la partida con ${e.misClaves.size} ${if (e.misClaves.size == 1) "cartón" else "cartones"}: ${Dinero.texto(e.precioCarton * e.misClaves.size)}."
            e.bolas.isNotEmpty() -> "Conectado. La partida ya ha empezado, así que entrarás en la próxima."
            else -> "El bombo no admite estos cartones porque alguno ya lo tiene otra persona. Cámbialos."
        },
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Marcar los números automáticamente", Modifier.weight(1f))
        Switch(m.datos.marcarSolo, m::ponerMarcarSolo)
    }
}

@Composable
private fun BarraCantar(m: ModeloCartones, e: DeBombo.Estado) = Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        e.repartos.lastOrNull()?.let { r ->
            val cada = Dinero.texto(r.porGanador)
            Text("${r.premio.nombre().replaceFirstChar { it.uppercase() }}: ${r.nombres.joinToString()}, $cada" + if (r.nombres.size > 1 || '(' in r.nombres.first()) " por cartón" else "", fontWeight = FontWeight.Bold)
        }
        val premio = e.enJuego
        when {
            premio == null -> Text("Partida terminada. Puedes cambiar de cartones para la próxima.")
            e.bolas.isEmpty() -> Text("Esperando la primera bola. Línea ${Dinero.texto(e.importeLinea)}, bingo ${Dinero.texto(e.importeBingo)}.")
            else -> {
                if (e.cantando.isNotEmpty()) Text("Ha cantado ${premio.nombre()}: ${e.cantando.joinToString()}")
                if (m.respuesta?.let { it.correcto && it.premio == premio } == true) Text("¡Tu ${premio.nombre()} es correct${if (premio == Premio.LINEA) "a" else "o"}! Espera al reparto.", fontWeight = FontWeight.Bold)
                else Button(onClick = m::cantar, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
                    val importe = if (premio == Premio.LINEA) e.importeLinea else e.importeBingo
                    Text("¡Cantar ${premio.nombre()}! ${Dinero.texto(importe)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PantallaPapel(m: ModeloCartones, cerrar: () -> Unit) {
    BackHandler(onBack = cerrar)
    var carton by remember { mutableStateOf<Carton?>(null) }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Cartón de papel") },
            navigationIcon = { IconButton(onClick = cerrar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
        )
    }) { margen ->
        Column(
            Modifier.fillMaxSize().padding(margen).consumeWindowInsets(margen).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EntradaCarton { carton = it }
            val c = carton ?: return@Column
            RejillaCarton(c, emptySet())
            if (c.clave in m.datos.claves) Text("Ya tienes este cartón.")
            else Button(onClick = { m.anadir(c); cerrar() }, enabled = m.editable, modifier = Modifier.fillMaxWidth()) { Text("Jugar con este cartón") }
        }
    }
}

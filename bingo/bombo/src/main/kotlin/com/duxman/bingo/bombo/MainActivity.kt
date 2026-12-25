package com.duxman.bingo.bombo

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.duxman.bingo.comun.TemaBingo
import com.duxman.bingo.core.Premio
import com.duxman.bingo.core.nombres

class MainActivity : ComponentActivity() {
    private val modelo: ModeloBombo by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            TemaBingo {
                AppBombo(modelo, salir = ::finish, misCartones = {
                    // Se abre encima: el bombo sigue conectado con los jugadores.
                    startActivity(Intent().setClassName(this, "com.duxman.bingo.cartones.MainActivity"))
                })
            }
        }
    }

    override fun onStart() { super.onStart(); modelo.abrirRed() }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) modelo.ponerAutomatico(false)
    }
}

enum class Pestana(val texto: String, val icono: ImageVector) {
    BOMBO("Bombo", Icons.Default.PlayArrow),
    @Suppress("DEPRECATION") TABLERO("Tablero", Icons.Default.List),
    PREMIOS("Premios", Icons.Default.Star),
    PARTIDA("Partida", Icons.Default.Settings),
}

fun Premio.nombre() = if (this == Premio.LINEA) "Línea" else "Bingo"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBombo(m: ModeloBombo, inicial: Pestana = Pestana.BOMBO, salir: () -> Unit = {}, misCartones: () -> Unit = {}) {
    var pestana by rememberSaveable { mutableStateOf(inicial) }
    var comprobando by rememberSaveable { mutableStateOf(false) }
    BackHandler(pestana != Pestana.BOMBO) { pestana = Pestana.BOMBO }

    if (comprobando) {
        PantallaComprobar(m, cerrar = { comprobando = false }, alTerminar = { comprobando = false; pestana = it })
        return
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bingo", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = salir) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver a los juegos") } },
                actions = { TextButton(onClick = misCartones) { Text("Mis cartones") } },
            )
        },
        bottomBar = {
            NavigationBar {
                Pestana.entries.forEach { p ->
                    NavigationBarItem(
                        selected = p == pestana, onClick = { pestana = p },
                        icon = { Icon(p.icono, null) }, label = { Text(p.texto, maxLines = 1) },
                    )
                }
            }
        },
    ) { margen ->
        Column(Modifier.fillMaxSize().padding(margen).consumeWindowInsets(margen).imePadding()) {
            if (m.partida.aspirantes.isNotEmpty() && pestana != Pestana.PREMIOS) AvisoCanto(m) { pestana = Pestana.PREMIOS }
            when (pestana) {
                Pestana.BOMBO -> PantallaBombo(m, comprobar = { m.ponerAutomatico(false); comprobando = true })
                Pestana.TABLERO -> PantallaTablero(m, comprobar = { m.ponerAutomatico(false); comprobando = true })
                Pestana.PREMIOS -> PantallaPremios(m, comprobar = { m.ponerAutomatico(false); comprobando = true })
                Pestana.PARTIDA -> PantallaPartida(m, registrar = { comprobando = true })
            }
        }
    }
}

/** Se ve en todas las pestañas mientras haya un premio cantado y sin repartir. */
@Composable
private fun AvisoCanto(m: ModeloBombo, ver: () -> Unit) {
    val premio = m.partida.enJuego ?: return
    val c = MaterialTheme.colorScheme
    Surface(color = c.tertiary, contentColor = c.onTertiary) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("¡${premio.nombre()}!", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                Text(m.partida.aspirantes.nombres().joinToString(), maxLines = 2)
            }
            Button(onClick = ver) { Text("Repartir premio") }
        }
    }
}

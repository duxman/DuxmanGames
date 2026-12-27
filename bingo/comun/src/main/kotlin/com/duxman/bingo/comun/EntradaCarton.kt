package com.duxman.bingo.comun

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.duxman.bingo.core.Carton
import com.duxman.bingo.core.Codigo
import com.duxman.bingo.core.LectorCarton
import com.duxman.bingo.core.LectorCarton.Lectura
import java.io.File

/** Pide un cartón con una foto, por su código o escribiendo sus filas. Avisa con null mientras no esté completo. */
@Composable
fun EntradaCarton(alCambiar: (Carton?) -> Unit) {
    val contexto = LocalContext.current
    var codigo by rememberSaveable { mutableStateOf("") }
    var filas by rememberSaveable { mutableStateOf(listOf("", "", "")) }
    var aviso by rememberSaveable { mutableStateOf<String?>(null) }
    var foto by rememberSaveable { mutableStateOf<String?>(null) }

    // Se guarda porque Android puede recrear la pantalla mientras se usa la cámara.
    var destino by rememberSaveable { mutableStateOf<String?>(null) }

    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { hecha ->
        if (hecha) foto = destino
    }

    LaunchedEffect(foto) {
        val uri = foto?.let(Uri::parse) ?: return@LaunchedEffect
        aviso = null
        when (val l = leerFoto(contexto, uri)) {
            is Lectura.ConCodigo -> { codigo = l.codigo.cifras; filas = listOf("", "", "") }
            is Lectura.Filas -> {
                codigo = ""
                filas = List(3) { l.filas.getOrNull(it)?.joinToString(" ").orEmpty() }
                aviso = "Compara los números con el cartón y corrige los que no coincidan."
            }
            Lectura.VariosCartones -> aviso = "En la foto sale más de un cartón. Acércate a uno solo."
            Lectura.Nada -> aviso = "No se leen los números. Prueba con más luz y el cartón entero, o escríbelos."
        }
        foto = null
    }

    val leido = Codigo.leer(codigo)
    val numeros = filas.map(LectorCarton::leerFila)
    val carton = leido?.let(Carton::desde) ?: if (codigo.isEmpty()) Carton.dePapel(numeros) else null
    LaunchedEffect(carton?.clave) { alCambiar(carton) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = {
                    val carpeta = File(contexto.cacheDir, "compartir").apply { mkdirs() }
                    val uri = FileProvider.getUriForFile(contexto, contexto.packageName + ".ficheros", File(carpeta, "carton.jpg"))
                    destino = uri.toString()
                    try { camara.launch(uri) } catch (_: ActivityNotFoundException) {
                        aviso = "Este móvil no tiene app de cámara."
                    }
                },
                enabled = foto == null, modifier = Modifier.fillMaxWidth(),
            ) { Text("Hacer foto al cartón") }
            if (foto != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp)); Text("Leyendo los números…")
            }
            aviso?.let { Text(it) }

            OutlinedTextField(
                codigo, { t -> codigo = t.filter { it.isDigit() }.take(Codigo.LARGO) }, Modifier.fillMaxWidth(),
                label = { Text("Código del cartón") }, singleLine = true,
                isError = codigo.length == Codigo.LARGO && leido == null,
                supportingText = { Text(if (codigo.length == Codigo.LARGO && leido == null) "Ese código no existe. Repásalo." else "Los 7 números que salen encima del cartón") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )

            if (codigo.isEmpty()) {
                Text("O escribe los 5 números de cada fila", style = MaterialTheme.typography.titleMedium)
                filas.forEachIndexed { i, f ->
                    OutlinedTextField(
                        f, { t -> filas = filas.toMutableList().also { it[i] = t.filter { c -> c.isDigit() || c in " .,-" }.take(24).replace(Regex("[.,-]"), " ") } },
                        Modifier.fillMaxWidth(), label = { Text("Fila ${i + 1}") }, singleLine = true,
                        isError = numeros[i].size >= 5 && !Carton.filaCorrecta(numeros[i]),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    )
                }
                if (carton == null && numeros.all(Carton::filaCorrecta)) Text("Hay un número repetido en dos filas.", color = MaterialTheme.colorScheme.error)
            }
    }
}

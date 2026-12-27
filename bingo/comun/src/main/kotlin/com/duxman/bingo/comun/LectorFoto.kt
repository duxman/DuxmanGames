package com.duxman.bingo.comun

import android.content.Context
import android.net.Uri
import com.duxman.bingo.core.LectorCarton
import com.duxman.bingo.core.Letra
import com.duxman.bingo.core.Trozo
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** Lee el texto de la foto dentro del propio móvil: la imagen no sale de él. */
suspend fun leerFoto(contexto: Context, uri: Uri): LectorCarton.Lectura {
    val imagen = withContext(Dispatchers.IO) {
        runCatching { InputImage.fromFilePath(contexto, uri) }.getOrNull()
    } ?: return LectorCarton.Lectura.Nada
    val lector = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    val trozos = suspendCancellableCoroutine { sigue ->
        lector.process(imagen)
            .addOnSuccessListener { texto ->
                sigue.resume(texto.textBlocks.flatMap { it.lines }.flatMap { linea ->
                    linea.elements.mapNotNull { e ->
                        e.boundingBox?.let { c ->
                            val letras = e.symbols.mapNotNull { l ->
                                l.boundingBox?.let { Letra(l.text, it.exactCenterX(), it.exactCenterY(), it.height().toFloat()) }
                            }
                            Trozo(e.text, c.exactCenterX(), c.exactCenterY(), c.height().toFloat(), linea.angle, letras)
                        }
                    }
                })
            }
            .addOnFailureListener { sigue.resume(emptyList()) }
    }
    lector.close()
    return LectorCarton.leer(trozos)
}

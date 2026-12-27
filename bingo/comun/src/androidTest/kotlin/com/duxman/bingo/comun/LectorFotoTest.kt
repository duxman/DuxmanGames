package com.duxman.bingo.comun

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.duxman.bingo.core.LectorCarton.Lectura
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Lee fotos de prueba con el reconocedor de verdad, dentro de un móvil. */
class LectorFotoTest {
    private val esperado = Lectura.Filas(listOf(listOf(12, 20, 30, 41, 80), listOf(9, 49, 60, 77, 85), listOf(13, 25, 39, 58, 68)))

    private fun leer(nombre: String): Lectura = runBlocking {
        val i = InstrumentationRegistry.getInstrumentation()
        val f = File(i.targetContext.cacheDir, nombre)
        i.context.assets.open(nombre).use { e -> f.outputStream().use(e::copyTo) }
        leerFoto(i.targetContext, Uri.fromFile(f))
    }

    @Test fun recta() = assertEquals(esperado, leer("recta.jpg"))
    @Test fun torcida() = assertEquals(esperado, leer("torcida.jpg"))
    @Test fun oscura() = assertEquals(esperado, leer("oscura.jpg"))
}

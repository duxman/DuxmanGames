package com.duxman.bingo.cartones

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.duxman.bingo.core.Carton
import java.io.File
import java.io.OutputStream

/** Hoja A4 con hasta cinco cartones para imprimir. */
fun escribirPdf(cartones: List<Carton>, salida: OutputStream) {
    val doc = PdfDocument()
    val hoja = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
    val margen = 36f; val celda = (595 - margen * 2) / 9; val alto = 41f; val bloque = 155f
    val raya = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 0.8f; color = Color.BLACK }
    val gris = Paint().apply { color = 0xFFD9DDEA.toInt() }
    val letra = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 23f; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    val pie = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f }
    cartones.forEachIndexed { i, c ->
        val y0 = margen + i * bloque
        c.codigo?.let { hoja.canvas.drawText("Cartón $it", margen, y0 + 9, pie) }
        c.filas.forEachIndexed { f, fila ->
            fila.forEachIndexed { k, n ->
                val x = margen + k * celda; val y = y0 + 14 + f * alto
                if (n == null) hoja.canvas.drawRect(x, y, x + celda, y + alto, gris)
                hoja.canvas.drawRect(x, y, x + celda, y + alto, raya)
                if (n != null) hoja.canvas.drawText("$n", x + celda / 2, y + alto / 2 + 8, letra)
            }
        }
    }
    doc.finishPage(hoja)
    doc.writeTo(salida)
    doc.close()
}

fun compartirPdf(contexto: Context, cartones: List<Carton>) {
    val fichero = File(File(contexto.cacheDir, "compartir").apply { mkdirs() }, "cartones-bingo.pdf")
    fichero.outputStream().use { escribirPdf(cartones, it) }
    val uri = FileProvider.getUriForFile(contexto, contexto.packageName + ".ficheros", fichero)
    val enviar = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // ClipData hace que el permiso de lectura llegue también a la app que se elija.
    enviar.clipData = android.content.ClipData.newRawUri(null, uri)
    contexto.startActivity(Intent.createChooser(enviar, null))
}

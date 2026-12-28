package com.duxman.bingo.bombo

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.duxman.bingo.comun.colorDeBola
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val VUELTA = 2 * PI.toFloat()

// El bombo es de latón y madera de verdad: no cambia con el tema claro u oscuro.
private val LatonSombra = Color(0xFF6E4310)
private val LatonFondo = Color(0xFF856137)
private val Laton = Color(0xFFD9A036)
private val LatonLuz = Color(0xFFFFF3C4)
private val MaderaLuz = Color(0xFFB9703A)
private val Madera = Color(0xFF8A4A22)
private val MaderaSombra = Color(0xFF4A230F)

/** Latón más o menos iluminado: 0 en sombra, 1 con el brillo de la lámpara. */
private fun laton(luz: Float) = if (luz < 0.6f) lerp(LatonSombra, Laton, luz / 0.6f) else lerp(Laton, LatonLuz, (luz - 0.6f) / 0.4f)

/**
 * Cámara: el bombo es una esfera de radio 1 que gira sobre un eje horizontal (x), vista un poco de lado
 * y desde arriba. En los puntos, y va hacia arriba y z hacia quien mira.
 */
private class Camara(private val centro: Offset, private val r: Float) {
    private val cl = cos(0.32f); private val sl = sin(0.32f)
    private val ca = cos(0.20f); private val sa = sin(0.20f)
    fun punto(x: Float, y: Float, z: Float): Offset {
        val fondo = x * sl + z * cl
        return Offset(centro.x + r * (x * cl - z * sl), centro.y - r * (y * ca - fondo * sa))
    }
    /** Positiva si el punto está en la mitad de delante. */
    fun cercania(x: Float, y: Float, z: Float) = (x * sl + z * cl) * ca + y * sa
}

/** Bombo de latón sobre peana de madera, con las bolas que quedan. Al girar, las bolas saltan dentro. */
@Composable
internal fun Bombo(girando: Boolean, salidas: Set<Int>, lado: Dp) {
    val giro = remember { Animatable(0f) }
    LaunchedEffect(girando) {
        if (girando) { giro.snapTo(0f); giro.animateTo(1f, tween(ModeloBombo.GIRO_MS.toInt(), easing = LinearEasing)) } else giro.snapTo(0f)
    }
    // Unas cuantas de las que quedan, repartidas por colores.
    val dentro = remember(salidas) { ((1..90) - salidas).let { q -> q.filterIndexed { i, _ -> i % (q.size / 24 + 1) == 0 } } }
    Canvas(Modifier.size(lado).semantics { contentDescription = if (girando) "El bombo está girando" else "Bombo parado" }) {
        dibujarBombo(giro.value, girando, dentro)
    }
}

internal fun DrawScope.dibujarBombo(t: Float, girando: Boolean, dentro: List<Int>) {
    val r = size.minDimension * 0.35f
    if (r < 1f) return // con el móvil tumbado puede no quedar sitio
    // Algo a la izquierda, para dejar sitio a la manivela.
    val centro = Offset(size.width * 0.46f, size.height * 0.395f)
    val camara = Camara(centro, r)
    // Arranca con ganas y frena al final.
    val vueltas = 3.2f * (1 - (1 - t) * (1 - t))
    val fuerza = if (girando) sqrt(sin(PI.toFloat() * t).coerceAtLeast(0f)) else 0f
    val angulo = vueltas * VUELTA

    // Resplandor cálido detrás, más vivo mientras gira.
    drawCircle(
        Brush.radialGradient(0.55f to Laton.copy(alpha = 0.22f + 0.20f * fuerza), 1f to Laton.copy(alpha = 0f), center = centro, radius = r * 1.38f),
        r * 1.38f, centro,
    )
    peana(centro, r)
    soporte(camara, -1.13f, centro.y + r * 1.24f, r)

    // Interior: hueco oscuro por abajo y claro por donde entra la luz.
    drawCircle(
        Brush.radialGradient(
            0f to Color(0x33FFF6DC), 0.6f to Color(0x409A7B4A), 1f to Color(0x805A3A16),
            center = centro + Offset(-r * 0.3f, -r * 0.4f), radius = r * 1.5f,
        ), r, centro,
    )
    alambres(camara, angulo, r, delante = false)
    bolas(centro, r, t, vueltas, fuerza, dentro)
    // La jaula da sombra a las bolas del borde y del fondo.
    drawCircle(
        Brush.radialGradient(0.62f to Color.Transparent, 1f to Color(0x66301A08), center = centro + Offset(-r * 0.08f, -r * 0.12f), radius = r * 1.14f),
        r, centro,
    )
    // Contorno: remata los alambres donde pasan de delante a atrás.
    drawCircle(Brush.linearGradient(listOf(Laton, LatonSombra), centro - Offset(r * 0.7f, r * 0.7f), centro + Offset(r * 0.7f, r * 0.7f)), r, centro, style = Stroke(r * 0.028f))
    alambres(camara, angulo, r, delante = true)
    // Reflejo de la lámpara.
    val brillo = centro + Offset(-r * 0.42f, -r * 0.50f)
    drawCircle(Brush.radialGradient(listOf(Color(0x59FFFFFF), Color(0x00FFFFFF)), brillo, r * 0.42f), r * 0.42f, brillo)
    tapa(camara.punto(0.985f, 0f, 0f), r)
    soporte(camara, 1.13f, centro.y + r * 1.30f, r)
    manivela(camara, angulo, r)
}

private fun DrawScope.bolas(centro: Offset, r: Float, t: Float, vueltas: Float, fuerza: Float, dentro: List<Int>) {
    val rb = r * 0.125f
    dentro.forEachIndexed { i, n ->
        // En reposo, montón al fondo por capas; en marcha, cada bola da tumbos a su aire.
        var capa = 0; var resto = i; var caben = 6
        while (resto >= caben) { resto -= caben; capa++; caben = 7 + capa / 2 }
        val yq = r * 0.80f - capa * rb * 1.75f
        val ancho = sqrt((r * r * 0.80f - yq * yq).coerceAtLeast(0f))
        val xq = -ancho + 2 * ancho * resto / (caben - 1)
        val fase = i * 2.399f
        val rad = r * (0.25f + 0.58f * abs(sin(t * 19f + fase * 1.7f)))
        val ang = fase + vueltas * VUELTA * (0.8f + 0.4f * (i % 5) / 4f)
        val x = xq + (rad * cos(ang) - xq) * fuerza
        val y = yq + (rad * sin(ang) - yq) * fuerza
        drawCircle(colorDeBola(n), rb, centro + Offset(x, y))
        drawCircle(Color.White, rb * 0.55f, centro + Offset(x, y))
    }
}

/** La jaula: alambres de polo a polo y aros alrededor del eje. Se pinta por tramos, cada uno con su luz. */
private fun DrawScope.alambres(camara: Camara, angulo: Float, r: Float, delante: Boolean) {
    fun tramos(cuantos: Int, grosor: Float, punto: (Float, (Float, Float, Float) -> Unit) -> Unit) {
        var antes = Offset.Zero
        for (i in 0..cuantos) punto(i.toFloat() / cuantos) { x, y, z ->
            val aqui = camara.punto(x, y, z)
            if (i > 0 && (camara.cercania(x, y, z) >= 0f) == delante) {
                val luz = (-0.45f * x + 0.68f * y + 0.58f * z).coerceIn(0f, 1f)
                if (delante) drawLine(laton(0.22f + 0.78f * luz * luz), antes, aqui, grosor, StrokeCap.Round)
                else drawLine(LatonFondo, antes, aqui, grosor * 0.7f, StrokeCap.Round)
            }
            antes = aqui
        }
    }
    for (k in 0 until 14) {
        val a = angulo + k * VUELTA / 14
        tramos(22, r * 0.024f) { s, usar ->
            val p = s * PI.toFloat()
            usar(-cos(p), sin(p) * cos(a), sin(p) * sin(a))
        }
    }
    for (x in floatArrayOf(-0.72f, -0.38f, 0f, 0.38f, 0.72f)) {
        val radio = sqrt(1 - x * x)
        tramos(48, r * if (x == 0f) 0.058f else 0.03f) { s, usar -> usar(x, radio * cos(s * VUELTA), radio * sin(s * VUELTA)) }
    }
    // Remaches del aro central: dejan ver que gira.
    for (k in 0 until 14) {
        val a = angulo + k * VUELTA / 14
        val y = cos(a); val z = sin(a)
        if (delante && camara.cercania(0f, y, z) > 0f) {
            val p = camara.punto(0f, y, z)
            drawCircle(LatonSombra, r * 0.040f, p)
            drawCircle(laton(0.55f + 0.45f * (0.68f * y + 0.58f * z).coerceIn(0f, 1f)), r * 0.028f, p)
        }
    }
}

/** Tapa redonda donde se juntan los alambres. */
private fun DrawScope.tapa(p: Offset, r: Float) {
    val ancho = r * 0.10f; val alto = r * 0.24f
    drawOval(LatonSombra, Offset(p.x - ancho / 2 - r * 0.012f, p.y - alto / 2 - r * 0.012f), Size(ancho + r * 0.024f, alto + r * 0.024f))
    drawOval(Brush.verticalGradient(listOf(LatonLuz, Laton, LatonSombra), p.y - alto / 2, p.y + alto / 2), Offset(p.x - ancho / 2, p.y - alto / 2), Size(ancho, alto))
}

/** Columna torneada que sujeta el eje, con su cojinete arriba y su pie en la peana. */
private fun DrawScope.soporte(camara: Camara, x: Float, pie: Float, r: Float) {
    val eje = camara.punto(x, 0f, 0f)
    val g = r * 0.10f
    fun pieza(ancho: Float, arriba: Float, abajo: Float, esquina: Float) = drawRoundRect(
        Brush.horizontalGradient(0f to LatonSombra, 0.32f to LatonLuz, 0.55f to Laton, 1f to LatonSombra, startX = eje.x - ancho / 2, endX = eje.x + ancho / 2),
        Offset(eje.x - ancho / 2, arriba), Size(ancho, abajo - arriba), CornerRadius(esquina),
    )
    pieza(g, eje.y, pie, g * 0.2f)
    pieza(g * 1.5f, eje.y + (pie - eje.y) * 0.45f, eje.y + (pie - eje.y) * 0.45f + g * 0.7f, g * 0.35f)
    pieza(g * 2.3f, pie - g * 0.8f, pie, g * 0.35f)
    drawCircle(LatonSombra, g * 1.02f, eje)
    drawCircle(Brush.radialGradient(listOf(LatonLuz, Laton, LatonSombra), eje + Offset(-g * 0.3f, -g * 0.35f), g * 1.3f), g * 0.9f, eje)
}

private fun DrawScope.manivela(camara: Camara, angulo: Float, r: Float) {
    // Parada queda colgando, un poco hacia delante.
    val a = angulo + 2.6f
    val eje = camara.punto(1.13f, 0f, 0f)
    val codo = camara.punto(1.24f, 0f, 0f)
    val y = 0.44f * cos(a); val z = 0.44f * sin(a)
    val punta = camara.punto(1.24f, y, z)
    val mango = camara.punto(1.44f, y, z)
    fun barra(de: Offset, hasta: Offset, grosor: Float, sombra: Color, color: Color, brillo: Color) {
        drawLine(sombra, de, hasta, grosor, StrokeCap.Round)
        drawLine(color, de, hasta, grosor * 0.74f, StrokeCap.Round)
        val alto = Offset(-grosor * 0.12f, -grosor * 0.14f)
        drawLine(brillo, de + alto, hasta + alto, grosor * 0.2f, StrokeCap.Round)
    }
    barra(eje, codo, r * 0.085f, LatonSombra, Laton, LatonLuz)
    barra(codo, punta, r * 0.085f, LatonSombra, Laton, LatonLuz)
    barra(punta, mango, r * 0.135f, Color(0xFF6B0F1A), Color(0xFFC62F3B), Color(0xFFFFB3B3))
}

/** Peana de madera con molduras de latón y la boca por la que sale la bola. */
private fun DrawScope.peana(centro: Offset, r: Float) {
    val izq = centro.x - r * 1.25f; val ancho = r * 2.5f
    val arriba = centro.y + r * 1.14f; val frente = centro.y + r * 1.30f; val suelo = centro.y + r * 1.62f
    // Sombra en la mesa
    val sombra = Size(ancho * 1.05f, r * 0.17f)
    val enSuelo = Offset(centro.x, suelo)
    drawOval(Color(0x40000000), Offset(enSuelo.x - sombra.width / 2, enSuelo.y - sombra.height * 0.42f), sombra)
    // Tablero de arriba, visto en escorzo, y sombra del bombo sobre él
    drawRoundRect(Brush.verticalGradient(listOf(Madera, MaderaLuz), arriba, frente), Offset(izq + r * 0.06f, arriba), Size(ancho - r * 0.12f, frente - arriba + r * 0.08f), CornerRadius(r * 0.10f))
    drawOval(
        Color(0x55200C02), Offset(centro.x - r * 0.75f, arriba + r * 0.015f), Size(r * 1.5f, (frente - arriba) * 0.8f),
    )
    // Frente
    drawRoundRect(Brush.verticalGradient(listOf(MaderaLuz, Madera, MaderaSombra), frente, suelo), Offset(izq, frente), Size(ancho, suelo - frente), CornerRadius(r * 0.06f))
    // Vetas
    for (i in 0 until 4) {
        val y = frente + (suelo - frente) * (0.26f + 0.17f * i)
        drawLine(MaderaSombra.copy(alpha = 0.28f), Offset(izq + r * (0.10f + 0.13f * (i % 3)), y), Offset(izq + ancho - r * (0.12f + 0.17f * ((i + 1) % 3)), y), r * 0.010f, StrokeCap.Round)
    }
    fun moldura(y: Float, alto: Float) = drawRoundRect(
        Brush.horizontalGradient(0f to LatonSombra, 0.25f to LatonLuz, 0.5f to Laton, 1f to LatonSombra, startX = izq, endX = izq + ancho),
        Offset(izq - r * 0.02f, y), Size(ancho + r * 0.04f, alto), CornerRadius(alto / 2),
    )
    moldura(frente - r * 0.01f, r * 0.045f)
    moldura(suelo - r * 0.05f, r * 0.06f)
    // Boca de salida
    val boca = Offset(centro.x, (frente + suelo) / 2)
    val rb = r * 0.135f
    drawCircle(Brush.linearGradient(listOf(LatonLuz, Laton, LatonSombra), boca - Offset(rb, rb), boca + Offset(rb, rb)), rb, boca)
    drawCircle(Brush.verticalGradient(listOf(Color(0xFF120703), Color(0xFF4A2B14)), boca.y - rb, boca.y + rb), rb * 0.76f, boca)
}

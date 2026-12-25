package com.duxman.bingo.bombo

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Bundle
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Efectos y voz. La voz es la del propio móvil, así que funciona sin internet. */
class Sonido(contexto: Context) {
    private val atributos = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private val efectos = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(atributos).build()
    private val giro = efectos.load(contexto, R.raw.giro, 1)
    private val salida = efectos.load(contexto, R.raw.salida, 1)
    private val premio = efectos.load(contexto, R.raw.premio, 1)
    private var vozLista = false
    private lateinit var voz: TextToSpeech

    init {
        voz = TextToSpeech(contexto) { estado ->
            if (estado == TextToSpeech.SUCCESS) {
                val castellano = voz.setLanguage(Locale("es", "ES"))
                vozLista = castellano >= TextToSpeech.LANG_AVAILABLE || voz.setLanguage(Locale("es")) >= TextToSpeech.LANG_AVAILABLE
            }
        }
    }

    fun giro() = sonar(giro)
    fun salida() = sonar(salida)
    fun premio() = sonar(premio)
    private fun sonar(id: Int) { efectos.play(id, 1f, 1f, 1, 0, 1f) }

    val hablando: Boolean get() = vozLista && voz.isSpeaking

    /** "El 22. Dos, dos. Los dos patitos". */
    fun decir(numero: Int, mote: String?) {
        if (!vozLista) return
        val cifras = if (numero > 9) " ${numero / 10}, ${numero % 10}." else ""
        voz.speak("El $numero.$cifras ${mote.orEmpty()}", TextToSpeech.QUEUE_FLUSH, Bundle(), "bola")
    }

    fun callar() { if (vozLista) voz.stop() }
    fun cerrar() { voz.shutdown(); efectos.release() }
}

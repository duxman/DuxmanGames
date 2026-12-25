package com.duxman.bingo.core

object Dinero {
    /** 1250 -> "12,50 €" */
    fun texto(centimos: Long): String = numero(centimos).let { if (',' in it) it else "$it,00" } + "\u00A0€"

    /** 1250 -> "12,50"; 200 -> "2" */
    fun numero(centimos: Long): String {
        val euros = (centimos / 100).toString().reversed().chunked(3).joinToString(".").reversed()
        val resto = (centimos % 100).toInt()
        return if (resto == 0) euros else euros + "," + resto.toString().padStart(2, '0')
    }

    /** Lee "1,5", "1.50" o "2" y lo pasa a céntimos. Null si no se entiende. */
    fun leer(texto: String): Long? {
        val m = Regex("""(\d{1,4})(?:[.,](\d{0,2}))?""").matchEntire(texto.trim()) ?: return null
        return m.groupValues[1].toLong() * 100 + m.groupValues[2].padEnd(2, '0').toLong()
    }
}

package com.duxman.bingo.core

/** Mote de cada número: los clásicos del bingo y, donde no hay, uno con rima o con guasa. */
object Motes {
    fun de(numero: Int): String = LISTA[numero - 1]

    private val LISTA = listOf(
        "El más chulo de la fila", "El patito", "Tres tristes tigres", "Las patas de la mesa", "¡Choca esos cinco!",
        "El barrigón", "La suerte de cara", "El muñeco de nieve", "El cabezón", "¡Sobresaliente!",
        "Los palillos", "La docena de huevos", "El gafe", "San Valentín", "La niña bonita",
        "La edad del pavo", "Diecisiete, saca el cohete", "Ya puede votar", "Diecinueve, ¡que se mueve!", "Veinte, hinca el diente",
        "Tres por siete", "Los dos patitos", "Veintitrés, otra vez del revés", "¡Nochebuena!", "¡Navidad!",
        "Las sobras de Navidad", "Veintisiete, ponte el chupete", "¡Inocente, inocente!", "El de los bisiestos", "Treinta, paga la cuenta",
        "Las uvas de Nochevieja", "La dentadura completa", "La edad de Cristo", "Treinta y cuatro, vámonos al teatro", "Treinta y cinco, pega un brinco",
        "Treinta y seis, ¿no lo veis?", "El termómetro, todo en orden", "Treinta y ocho, más chulo que un ocho", "Treinta y nueve, nadie se mueve", "Los ladrones de Alí Babá",
        "Cuarenta y uno, como ninguno", "La maratón", "Cuarenta y tres, te huelen los pies", "Las sillitas", "Cuarenta y cinco, ¡menudo respingo!",
        "El de la moto", "Cuarenta y siete, menudo zoquete", "Cuarenta y ocho, te veo pocho", "Cuarenta y nueve, ¿quién se atreve?", "Medio siglo, ¡y tan fresco!",
        "Cincuenta y uno, vamos al desayuno", "Las semanas del año", "Cincuenta y tres, cuenta hasta diez", "Cincuenta y cuatro, se rompió el plato", "La parejita",
        "Cincuenta y seis, no me empujéis", "Cincuenta y siete, ¡vaya juanete!", "Cincuenta y ocho, café y bizcocho", "Cincuenta y nueve, mañana llueve", "El minutero",
        "Sesenta y uno, no canta ninguno", "Sesenta y dos, me ha dado la tos", "Sesenta y tres, qué bien te ves", "El tablero de ajedrez", "La jubilación",
        "La ruta, con moto y chupa", "Sesenta y siete, otro que promete", "Sesenta y ocho, ¡menudo tocho!", "Vuelta y vuelta", "Setenta, y ni se da cuenta",
        "Setenta y uno, más fresco que ninguno", "Setenta y dos, que nos toque a los dos", "Setenta y tres, dilo en inglés", "Setenta y cuatro, ya falta poco rato", "Tres cuartos de siglo",
        "Setenta y seis, ¿me lo creéis?", "Los dos bastones", "Setenta y ocho, la dentadura en remojo", "Setenta y nueve, la cadera no se mueve", "La vuelta al mundo",
        "Ochenta y uno, con dientes, ninguno", "Ochenta y dos, ¡ay, madre de Dios!", "Ochenta y tres, con calma, ya lo ves", "Ochenta y cuatro, siesta para rato", "Ochenta y cinco, ya no pego brincos",
        "Ochenta y seis, ¿qué decís? ¡No os oigo!", "Ochenta y siete, dale al sonsonete", "Las cuatro rosquillas", "La penúltima, como siempre", "¡El abuelo!",
    )
}

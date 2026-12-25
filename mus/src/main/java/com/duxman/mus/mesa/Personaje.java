package com.duxman.mus.mesa;

import com.duxman.mus.ia.Temperamento;

/** La gente del pueblo que se sienta a jugar. El orden es el de sus caras en los gráficos. */
public enum Personaje {
    ALCALDE("Alcalde", Temperamento.FAROLERO,
        "¡Por orden de la alcaldía!", "Esto lo pago yo... con lo del pueblo", "¡Prometo que llevo!", "Eso lo vota el pleno"),
    BOTICARIO("Boticario", Temperamento.SEGURO,
        "Dosis exacta", "Según el prospecto, sí", "Tómese una tila", "Esto escuece un poco"),
    CURA("Cura", Temperamento.SEGURO,
        "Que Dios reparta suerte", "Y con tu espíritu", "Luego me confieso", "Amén"),
    GUARDIA("Guardia", Temperamento.ARRIESGADO,
        "¡Alto ahí!", "Documentación, por favor", "Queda usted avisado", "Aquí mando yo"),
    TABERNERA("Tabernera", Temperamento.ARRIESGADO,
        "¡Y otra ronda!", "Aquí no se fía", "¡Oído, cocina!", "El que pierde, paga"),
    PASTOR("Pastor", Temperamento.LOCO,
        "¡Beeee!", "Me lo ha dicho la oveja", "¡Al monte!", "Cuento ovejas y no me salen"),
    ABUELA("Abuela", Temperamento.FAROLERO,
        "Ay, si no veo ni las cartas", "¡A mis años!", "Come algo, que te veo flojo", "En mis tiempos se envidaba más"),
    INVENTOR("Inventor", Temperamento.LOCO,
        "¡Eureka!", "Mi máquina nunca falla... casi", "Sale humo, buena señal", "Cálculo hecho a ojo");

    public final String nombre;
    /** Cómo juega si no se le cambia. */
    public final Temperamento temperamento;
    final String[] frases;

    Personaje(String nombre, Temperamento temperamento, String... frases) {
        this.nombre = nombre;
        this.temperamento = temperamento;
        this.frases = frases;
    }
}

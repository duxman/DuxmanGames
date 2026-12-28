# Multijuego

Una sola app de Android (8.0 o superior) con un menú para elegir juego: diamantes, torres, células, mus y bingo.

- `menu`: el menú, `Catalogo` (la lista de juegos) y `Multijuego`, que abre y cierra cada juego.
- `base`: lo común: letra, pincel, ajuste de sonido y `Ficha`, lo que cada juego cuenta al menú.
- `diamantes` y `torres`: juegos en Java con libGDX. Solo hay uno cargado a la vez.
- `celulas`: conquista de células, también en Java con libGDX.
  - `motor/Partida`: las reglas, en pasos fijos y sin dibujar nada. Abrir un camino cuesta energía según su largo; al cortarlo, lo que queda del lado de la célula vuelve y el resto sale lanzado. Al llegar a 30 de energía una célula gana su segundo hueco para caminos y a 80 el tercero, y no los pierde aunque gaste. Contraatacar por el camino que te ataca es gratis, no ocupa hueco y lo aparta hasta la mitad. Desde el segundo 90 hay fiebre: los ataques hacen cada vez más daño.
  - `motor/Potenciador`: escudo, energía, hielo y furia. Salen de células con ficha, de las tres estrellas y de perder dos veces seguidas. Se guardan entre fases, pero los de las fichas solo se conservan si se gana.
  - `ia/Estratega`: prueba cada jugada en una copia de la partida, 20 segundos hacia delante. La usan los rivales, los consejos y los ensayos.
  - `ia/GeneradorFases`: crea seis mapas, los juega imitando a la persona y elige el más reñido de los que se pueden ganar. `ModeloJugador` sube o baja el nivel de los rivales según el resultado. Con poco nivel, los rivales también producen menos energía.
- `mus`: mus a cuatro, contra la máquina o por wifi, también en Java con libGDX.
  - `motor/Partida`: las reglas, sin tiempos ni dibujos. `Reglas` guarda lo que se pacta: 8 o 4 reyes, 8 o 4 pitos, tantos, juegos del coto, la real y las señas. Tras un «no quiero» del primero contesta su compañero. En el punto no querido se cobra solo el deje, como en el reglamento de Fournier.
  - `mesa/Mesa`: quién se sienta, el ritmo, las señas y los turnos de la máquina. `mesa/Foto` es lo que ve cada asiento, y lo único que reciben la pantalla, los otros móviles y la IA: las cartas ajenas no van dentro.
  - `ia/Inteligencia`: imagina repartos que cuadren con lo dicho y las señas, y cuenta cuántas veces ganaría. `Temperamento` tiene los números de cada carácter y `Memoria`, si cada jugador suele ir de farol. Al cambiar esos números, medir con `gradle :mus:test -Dcotos=12`.
  - `red`: la mesa se anuncia por multicast y difusión (UDP 45796) y cada invitado mantiene una conexión TCP (45795). Es como el bingo, con otros puertos. Si alguien se cae, juega la máquina y al volver recupera su sitio. `android/EnlaceWifi` ata las conexiones a la wifi.
- `bingo`: en Kotlin con Jetpack Compose. `bombo` y `cartones` son dos pantallas de Android que se abren encima del menú; `core` tiene las reglas y la conexión, y `comun` el aspecto y la lectura de fotos. Usa el mismo protocolo que las apps sueltas Bingo y Cartones.
- `android`: la app. `desktop`: ventana de prueba, sin el bingo, y pruebas que juegan solas (`PruebaMenu`, `PruebaDiamantes`, `PruebaTorres`, `PruebaCelulas`, `PruebaMus`; esta última también juega en red entre dos ventanas).
- `herramientas`: `generar_diamantes.py`, `generar_torres.py`, `generar_celulas.py` y `generar_mus.py` crean gráficos y sonidos; `generar_menu.py`, las portadas y el icono.
- `firma/`: clave del APK. No la pierdas ni la publiques: sin ella no se puede actualizar la app instalada.

## Añadir un juego

1. Crear su módulo, ponerlo en `settings.gradle` y en `menu/build.gradle`, y sus recursos en `assets/<juego>/`.
2. El juego es un `ApplicationListener` que recibe un `Anfitrion` y llama a `volverAlMenu()` para salir. Debe soltar todo en `dispose()`.
3. Añadir su `Ficha` en `Catalogo`. Si es una pantalla de Android, `FichaExterna`.
4. Dibujar su portada en `generar_menu.py` y ejecutarlo.

## Compilar

Con Android Studio, o con JDK 17 o posterior, Gradle 8.14 y `ANDROID_HOME` apuntando al SDK 36:

    gradle test
    gradle :android:assembleRelease        # con -Pemulador para un emulador x86_64
    gradle :desktop:run

La letra es Quicksand, con licencia SIL Open Font License.

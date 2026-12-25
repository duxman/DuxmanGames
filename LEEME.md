# Multijuego

Una sola app de Android (8.0 o superior) con un menú para elegir juego: diamantes, torres, células y bingo.

- `menu`: el menú, `Catalogo` (la lista de juegos) y `Multijuego`, que abre y cierra cada juego.
- `base`: lo común: letra, pincel, ajuste de sonido y `Ficha`, lo que cada juego cuenta al menú.
- `diamantes` y `torres`: juegos en Java con libGDX. Solo hay uno cargado a la vez.
- `celulas`: conquista de células, también en Java con libGDX.
  - `motor/Partida`: las reglas, en pasos fijos y sin dibujar nada. Abrir un camino cuesta energía según su largo; al cortarlo, lo que queda del lado de la célula vuelve y el resto sale lanzado. Con 30 de energía caben dos caminos y con 80, tres. Desde el segundo 90 hay fiebre: los ataques hacen cada vez más daño.
  - `ia/Estratega`: prueba cada jugada en una copia de la partida, 20 segundos hacia delante. La usan los rivales, los consejos y los ensayos.
  - `ia/GeneradorFases`: crea seis mapas, los juega imitando a la persona y elige el más reñido de los que se pueden ganar. `ModeloJugador` sube o baja el nivel de los rivales según el resultado. Con poco nivel, los rivales también producen menos energía.
- `bingo`: en Kotlin con Jetpack Compose. `bombo` y `cartones` son dos pantallas de Android que se abren encima del menú; `core` tiene las reglas y la conexión, y `comun` el aspecto y la lectura de fotos. Usa el mismo protocolo que las apps sueltas Bingo y Cartones.
- `android`: la app. `desktop`: ventana de prueba, sin el bingo, y pruebas que juegan solas (`PruebaMenu`, `PruebaDiamantes`, `PruebaTorres`, `PruebaCelulas`).
- `herramientas`: `generar_diamantes.py`, `generar_torres.py` y `generar_celulas.py` crean gráficos y sonidos; `generar_menu.py`, las portadas y el icono.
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

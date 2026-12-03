# Shenlong Launcher

Launcher de inicio para **Android TV, TV Box, proyectores Android, tablets y móviles** (Android 5.0+ / API 21).
Interfaz moderna en **Jetpack Compose**: cristal translúcido, bordes de **neón multicolor** animados y filas por categoría.

## Novedades de la v2.2
- **Video en bucle con ExoPlayer (Media3)**: reemplaza al MediaPlayer del sistema, que en algunos proyectores/TV boxes ignoraba el bucle y dejaba el video congelado.
- **Ajustes > Apoyar el proyecto**: muestra la imagen de donación y botones para copiar el número de cuenta y la CLABE SPEI.

## Novedades de la v2.1
- **Corrección del video de fondo**: en la versión Compose el video no arrancaba porque la vista de fondo se crea después de `onResume` y nunca se activaba. Ahora se activa/pausa sola según la visibilidad de la ventana (también para videos por URL).
- **Tamaño de las categorías** (Ajustes > Apariencia): **25 % (por defecto)**, 35 %, 50 % o Completo, en cualquier dispositivo (móvil horizontal incluido). Con menos de 100 % las filas van sin paneles, pegadas abajo, y los mosaicos se ajustan para que quepa una fila.
- Revisión general del código.
- **v2.1.1**: el video en bucle ahora se reinicia por software al terminar (proyectores/TV boxes que ignoraban el bucle automático y dejaban el video detenido).

## Interfaz (v2.0)
El fondo siempre se ve: sin velo oscuro, y las categorías son **paneles de cristal translúcido** encima.
- **Barra superior**: reloj con degradado, fecha, estado de red y botón *Ajustes* (en móvil vertical se reparte en dos líneas para que todo quepa).
- **Dos diseños de inicio** (Ajustes > Diseño de inicio):
  - **Filas**: Recientes · Favoritas · Juegos · Streaming · Herramientas · Todas las apps, cada una en su panel de cristal.
  - **Cajón de apps (drawer)**: pantalla limpia con solo el fondo y un **dock de cristal** con tus favoritas y el botón de cuadrícula multicolor. Tocar el botón, pulsar OK o **deslizar el dock hacia arriba** abre el cajón: rejilla de todas las apps sobre el fondo desenfocado (Android 12+), con **búsqueda** en móvil/tablet. Se cierra con Atrás, el botón *Cerrar* o deslizando hacia abajo.
- **Tamaño de categorías**: por defecto ocupan el **25 %** inferior de la pantalla (ajustable a 35 %, 50 % o Completo con paneles de cristal); el resto es fondo despejado. En pantallas muy bajas el mosaico tiene un tamaño mínimo, por lo que puede ocupar algo más.
- **Mosaicos**: usan el banner 16:9 de la app (Android TV) o su ícono sobre un degradado de cristal con su color. Tamaño adaptable (móvil vertical, horizontal, tablet, TV).
- **Neón multicolor**: cada app tiene su color (cian, magenta, lima, naranja, morado, azul, amarillo, verde, rosa). Al enfocar: zoom, halo y borde animado. En Ajustes puedes fijar un solo color.
- **Control remoto**: flechas para moverte, OK para abrir, **mantener OK** (o MENÚ, o pulsación larga con el dedo) abre el menú de la app: abrir, favorita, **mover**, información, ocultar, desinstalar. El menú se desplaza si no cabe en pantalla.
- **Mover apps**: elige *Mover*; con las flechas del control remoto (o los botones ◀ ▶ ▲ ▼ en pantalla) cambias su posición y confirmas con *Listo* u OK. El orden se guarda.

## Panel lateral de ajustes
Pulsa el botón **Ajustes** (arriba a la derecha). El panel **se desliza desde la derecha** y la pantalla se oscurece detrás. Dentro, la lista **se desplaza hacia arriba/abajo** con el D-pad (o con el dedo) y se cierra con **Atrás** o tocando fuera. Incluye: fondos, brillo del velo, color neón, reloj 12/24 h, restaurar apps ocultas, liberar memoria, definir launcher predeterminado, red y sistema.

## Fondos
Integrados en el APK (carpeta `app/src/main/res/raw`):
- **5 imágenes**: Nebulosa, Synthwave, Ciudad neón, Aurora, Energía.
- **5 videos en bucle (8 s, 720p, sin audio)**: Aurora, Synthwave drive, Lluvia neón, Túnel neón, Plasma.
- Además: **archivo del dispositivo** (selector del sistema), **URL** (jpg/png/mp4/webm/m3u8…) o degradado sin imagen.
- El video se pausa al salir del launcher para no gastar recursos.

### Añadir más fondos integrados
1. Copia el archivo a `app/src/main/res/raw/` (nombre en minúsculas, p. ej. `bg_vid_6.mp4`) y una miniatura 320×180 a `res/drawable-nodpi/` (`thumb_vid_6.jpg`).
2. Añade su nombre en `res/values/strings.xml` y `values-es/strings.xml`.
3. Agrégalo a la lista `images` o `videos` en `Builtin.kt`.
Recomendado para video: H.264/MP4 perfil Main, 1280×720, 24–30 fps, sin audio.

## Compilar y firmar en GitHub Actions
`.github/workflows/build.yml` compila con tu firma para que cada versión se instale **encima** de la anterior (misma firma + `versionCode` = número de ejecución, siempre sube).
1. Crea tu keystore una sola vez y **guárdalo bien**:
   `keytool -genkeypair -v -keystore shenlong.jks -alias shenlong -keyalg RSA -keysize 2048 -validity 10000`
2. Base64: `base64 -w0 shenlong.jks` (Mac: `base64 -i shenlong.jks`).
3. En GitHub, *Settings > Secrets and variables > Actions*: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
4. Push a `main` (APK en *Artifacts*) o tag `v1.0.0` (APK en *Releases*).

Compilar en local: abre la carpeta en Android Studio (Koala o superior) → *Build > Build APK(s)*.

## Instalar y fijar como launcher
- TV Box / proyector: instala el APK, pulsa HOME → "Shenlong Launcher" → "Siempre". Si no pregunta: Ajustes > Establecer como launcher predeterminado.
- ADB: `adb install -r ShenlongLauncher.apk`

## Logo
En `logo/`: ícono, logo con texto, banner de TV (1280×720) e ícono de Play Store. Ya integrados en `res` (mipmap, ícono adaptativo y banner de Android TV).

## Notas
- Muchos Android TV no traen selector de archivos: usa la opción de **URL** o los fondos integrados.
- Los videos usan ExoPlayer (`androidx.media3:media3-exoplayer`).

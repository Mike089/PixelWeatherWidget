# Pixel Weather Widget

App y widget de clima para Android construida con **Kotlin**, **Jetpack Glance** y **Jetpack Compose**, con estética pixel art procedural (dithering Bayer 4×4), animaciones en vivo y datos en tiempo real de [Open-Meteo](https://open-meteo.com/) sin necesidad de API keys.

---

## Características principales

- **3 tamaños de widget responsivos (`2x2`, `4x2` y `4x4`)**: redimensionables directamente en la pantalla de inicio.
- **8 estados climáticos dinámicos en pixel art**:
  - *Amanecer con niebla*, *Soleado*, *Nublado y ventoso*, *Lluvia*, *Tormenta eléctrica*, *Nieve*, *Atardecer* y *Noche despejada*.
- **4 escenas seleccionables**:
  - **Lugar icónico (automático por ciudad)**: Ángel de la Independencia (CDMX), Acueducto de Morelia, Volcán Paricutín (Uruapan), Pirámide Maya (Cancún/Mérida/Tulum), Torre Eiffel (París), Estatua de la Libertad (Nueva York), Big Ben (Londres), Monte Fuji y Pagoda (Tokio/Kioto), Coliseo Romano (Roma), Puerta de Alcalá (Madrid) y Cristo Redentor (Río), con respaldo automático a escena urbana.
  - **Costa y Faro**, **Montaña** y **Ciudad**.
- **Detalles astronómicos y estacionales**: fase lunar real en noches despejadas y acentos de vegetación según la estación del año.
- **Animaciones estilo retro**:
  - Dígitos de temperatura rodantes (estilo odómetro) con contorno oscuro y sombra.
  - Spinner pixel art y movimiento acelerado al actualizar manualmente.
  - Deslizamiento (*scrub*) sobre la gráfica de 24 horas para recorrer el día como *time-lapse*.
- **Métricas completas y pronóstico**:
  - Sensación térmica, humedad, probabilidad de lluvia, viento, **Índice UV**, **Calidad del aire (AQI)**, **avisos inteligentes** de lluvia/tormenta y **pronóstico extendido de 5 días**.
- **Múltiples ciudades favoritas**:
  - Ubicación automática por GPS (`ACCESS_COARSE_LOCATION`) o búsqueda manual de ciudades.
  - Desliza horizontalmente sobre la imagen principal en la app (o toca el nombre de la ciudad en el widget) para alternar entre GPS y tus favoritas con actualización automática.
- **Modo escritorio (`⛶ Escritorio`)**: reloj en vivo y escena pixel art animada a pantalla completa.
- **Idioma automático**: detecta automáticamente el idioma del dispositivo (español / inglés) incluyendo búsqueda de ciudades y etiquetas.

---

## Stack técnico

- **Lenguaje:** Kotlin `2.0.21` (JVM 17)
- **Android Gradle Plugin:** `8.7.3` · **Gradle:** `8.9`
- **SDK:** `minSdk = 26` (Android 8.0+) · `compileSdk = 35` · `targetSdk = 35`
- **UI y Widget:** Jetpack Glance `1.1.1`, Jetpack Compose (BOM `2024.12.01`), Material 3
- **Datos y Background:** `WorkManager` `2.10.0`, `DataStore Preferences` `1.1.1`, `Play Services Location` `21.3.0`, Open-Meteo Forecast / Geocoding / Air Quality APIs

---

## Estructura del proyecto

```text
app/src/main/java/com/pixelweather/widget/
├── art/       # Paletas, renderizado procedural pixel art (320×240 ×2) y dígitos rodantes
├── data/      # Modelos, cliente Open-Meteo, geocoding, ubicación/favoritas y WorkManager
├── ui/        # Widget Glance (2x2/4x2/4x4), acciones, pantalla de detalles y configuración
└── util/      # Detección de idioma (AppStrings) y política de animaciones del sistema
```

---

## Requisitos para compilar

1. **JDK 17 o 21** (por ejemplo, el JBR de Android Studio).
2. **Android Studio Ladybug (2024.2)+** o **Android SDK Platform 35**.
3. **Conexión a internet** en la primera sincronización para descargar dependencias de Gradle.

### Compilar desde Android Studio
1. Abre la carpeta raíz `PixelWeatherWidget` con **File → Open**.
2. Espera a que Gradle sincronice.
3. Usa **Run ▶** para instalar en tu dispositivo/emulador, o **Build → Build Bundle(s) / APK(s) → Build APK(s)** para generar `app/build/outputs/apk/debug/app-debug.apk`.

### Compilar desde terminal
```bash
# Windows
.\gradlew.bat assembleDebug

# macOS / Linux
./gradlew assembleDebug
```

# WiFi AutoConnect — prototipo 0.1

Aplicación Android nativa en Kotlin, preparada para Android 10 o superior y con objetivo Android 15.

## Qué hace este prototipo
- Solicita los permisos necesarios para escanear redes.
- Lee SSID, BSSID y nivel de señal de las redes que Android expone.
- Permite elegir una red y registrar una sugerencia de conexión en Android.
- Permite WPA2-PSK, WPA3-SAE y redes abiertas.
- Guarda localmente SSID y BSSID registrados (no guarda las contraseñas).

## Límites importantes
- Android limita los escaneos y puede entregar resultados almacenados en caché.
- Para escanear y leer BSSID, Android puede exigir que Ubicación esté activada y que se conceda el permiso de ubicación.
- Una app normal no puede leer las contraseñas Wi-Fi guardadas por Ajustes.
- `WifiNetworkSuggestion` entrega una sugerencia al sistema; no fuerza una conexión. Android puede pedir aprobación y decide cuándo conectarse.
- El usuario puede tener que aprobar las sugerencias de Wi-Fi de la aplicación en una notificación o ajuste del sistema.
- El prototipo no admite redes empresariales EAP ni WEP.
- La lista local indica qué redes se registraron desde esta app; no es una lectura de todas las redes guardadas por el teléfono.

## Compilar sin PC usando GitHub Actions
1. Crear un repositorio nuevo en GitHub desde el navegador del teléfono.
2. Subir el contenido de esta carpeta respetando las rutas (incluida `.github/workflows/build.yml`).
3. Abrir la pestaña **Actions** del repositorio.
4. Ejecutar **Build Android APK** con **Run workflow**, o esperar a que termine la compilación automática.
5. Abrir la ejecución terminada y descargar el artefacto `WiFi-AutoConnect-debug`.
6. Descomprimir el artefacto y abrir `app-debug.apk` en el Honor. Autorizar la instalación desde esa fuente si Android lo solicita.

## Requisitos de compilación
- JDK 17
- Gradle 8.9
- Android Gradle Plugin 8.7.3
- Android SDK Platform 35

Este es un prototipo inicial. La instalación y el comportamiento de las sugerencias deben probarse en el dispositivo real.

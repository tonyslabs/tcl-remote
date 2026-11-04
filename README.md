# TCL Pro

Control remoto **personal** para una TCL con Android TV, hecho para ir más allá del control físico: todas las teclas, apps, ajustes del sistema, captura de pantalla, consola shell y **botones personalizados con macros**.

## Cómo funciona

La app (Kotlin + Jetpack Compose) habla **ADB por red** (puerto 5555) directo con la TV usando [dadb](https://github.com/mobile-dev-inc/dadb). No necesita servidor intermedio ni instalar nada en la TV.

- Genera su propia llave ADB; la primera vez la TV pide autorizarla ("Permitir siempre").
- Busca la TV en la IP LAN, luego en la IP alterna (Tailscale, para usarla fuera de casa) y, si no está, **escanea la subred /24** y guarda la nueva IP (DHCP).
- Requisito: depuración ADB por red activa en la TV.

## Pestañas

| Pestaña | Qué hace |
|---|---|
| **Control** | Power (largo = standby), entrada, mute, ajustes; flechas con repetición al mantener, touchpad por gestos, numpad, teclado de texto; Atrás/Home(largo = todas las apps)/Menú; VOL/CH; multimedia y teclas de color |
| **Apps** | Lista las apps reales de la TV (leanback + launcher), búsqueda, abrir, forzar cierre, crear botón |
| **Botones** | Tus botones por páginas. Editor con acciones encadenadas: tecla / tecla larga / texto / app / shell / URL / espera. Probar, duplicar, reordenar, exportar/importar JSON por portapapeles |
| **Pro** | Entradas HDMI, paneles de ajustes del sistema, captura de pantalla, info del TV, cerrar app actual, liberar RAM, reiniciar, consola shell |
| **Ajustes** | IP LAN / Tailscale / puerto / MAC, Wake-on-LAN |

## Build

```bash
echo "sdk.dir=/ruta/al/android-sdk" > local.properties
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Requiere JDK 17+ y Android SDK 35.

## Datos

Los botones y ajustes viven en `config.json` dentro del almacenamiento privado de la app. Formato de un botón exportado:

```json
{ "label": "Modo cine", "emoji": "🍿", "page": "Macros",
  "actions": [ {"type":"app","pkg":"com.netflix.ninja"}, {"type":"delay","ms":800}, {"type":"key","code":23} ] }
```

## Límites conocidos

- `input text` solo admite ASCII.
- Con la TV en standby profundo el puerto 5555 no responde; Wake-on-LAN depende del modelo.
- Los keycodes `HDMI 1-4` dependen del firmware de la TV.

# TCL Pro

Control remoto para Smart TVs con Android TV y Google TV (probado en TCL), hecho en Android nativo con Kotlin y Jetpack Compose. Habla directo con el televisor por **ADB sobre TCP** (puerto 5555): sin servidores, sin nube y sin instalar apps en la TV (solo sube un agente temporal a `/data/local/tmp`).

- Todas las teclas del control físico, con latencia de milisegundos gracias a un agente residente en la TV.
- Volumen en lazo cerrado, tarjeta de reproducción con salto relativo y barra para sliders del sistema.
- Explorador de apps de la TV, botones personalizados con macros encadenadas (importar/exportar JSON).
- Atajos a entradas HDMI y a los ajustes del sistema, captura de pantalla remota, temporizador de sueño y consola shell.
- Funciona en red local, por VPN (por ejemplo Tailscale) y con Wake-on-LAN.

## Primeros pasos

1. **En la TV:** activa las *Opciones de desarrollador* (Ajustes > Acerca de > toca varias veces «Compilación») y enciende la *Depuración USB / por red* (ADB por red, puerto 5555).
2. **En el teléfono:** compila e instala el APK (ver [Compilación](#compilación-y-pruebas-del-proyecto-android)). Requiere Android 8.0 (API 26) o superior.
3. **Ajustes de la app:** escribe la IP de tu TV (y, si quieres, una IP alternativa por VPN y la MAC para Wake-on-LAN). Si dejas la IP vacía o falla, la app escanea tu subred `/24` para encontrar la TV (se conecta al primer dispositivo con el puerto 5555 abierto; si tienes varios con ADB en la red, escribe la IP a mano).
4. Acepta el diálogo de depuración que aparece la primera vez en la TV.

## Licencia

[MIT](LICENSE).

---

## Arquitectura

```
+-------------------------------------------------------------+
|                     Dispositivo Movil                       |
|                                                             |
|  [ Jetpack Compose UI ] <---> [ TvViewModel ]               |
|                                    |                        |
|             +----------------------+----------------------+ |
|             |                      |                      | |
|       [ keyQueue ]            [ Sondeo ]           [ dadb ] |
|     (lotes de teclas)      (volumen / media /      (ADB TCP)|
|             |                foco / slider)           |     |
+-------------|----------------------|------------------|-----+
              |                      |                  |
              |       Red Local / Tailscale             |
              v                      v                  v
+-------------------------------------------------------------+
|                     TCL Android TV                          |
|                                                             |
|  [ Agente Residente ]            [ Servicios del Sistema ]  |
|  /data/local/tmp/tclagent.dex    - dumpsys audio            |
|  app_process (uid shell)         - dumpsys media_session    |
|  IInputManager.injectInputEvent  - dumpsys window           |
|                                  - uiautomator dump         |
+-------------------------------------------------------------+
```

### 1. Conexión de red y descubrimiento (dadb)
La aplicación utiliza la biblioteca `dadb` para establecer una sesión ADB sobre TCP en el puerto configurado (predeterminado 5555).
- **Gestión de claves y seguridad**: Genera de forma local un par de claves criptográficas (`adbkey` y `adbkey.pub`) en el almacenamiento privado de la aplicación. La primera conexión despliega en el televisor el diálogo estándar del sistema operativo para autorizar la depuración. *Nota de seguridad*: la llave ADB reside en el almacenamiento privado de la aplicación (`filesDir`); al utilizar el APK debug, cualquier persona con acceso ADB al teléfono puede extraerla mediante `run-as com.tclpro.remote`. Para entornos donde esto represente un riesgo, se debe utilizar una compilación release (`assembleRelease`), la cual deshabilita `run-as`.
- **Estrategia de enlace**: Evalúa secuencialmente la IP primaria (red local LAN) y la IP secundaria (Tailscale, para operación remota fuera del hogar). Si ambas fallan, ejecuta un escaneo concurrente en la subred `/24` local para ubicar la nueva dirección asignada por DHCP y actualiza automáticamente la configuración.
- **Reconexión controlada**: Las operaciones que requieren restablecer el enlace ejecutan una sola reconexión a la vez (`reconnectOnce`), esperando si ya existe un intento en curso en lugar de lanzar reconexiones en cascada.
- **Wake-on-LAN**: Permite enviar paquetes mágicos a la dirección MAC de la placa de red del televisor para intentar despertarlo desde estados de suspensión.

### 2. Agente residente en el televisor (Agent.java)
El comando tradicional `input keyevent` arranca una instancia completa de la máquina virtual de Android por cada pulsación, lo que introduce una latencia de aproximadamente 1.2 segundos por tecla en televisores con procesadores modestos.

Para solucionar este cuello de botella:
- La aplicación transfiere el archivo precompilado `agent.dex` a `/data/local/tmp/tclagent.dex`.
- Inicia el proceso mediante `CLASSPATH=/data/local/tmp/tclagent.dex exec app_process /system/bin Agent`.
- Al arrancar, el agente mata al proceso del agente anterior utilizando un archivo de PID (`/data/local/tmp/tclagent.pid`) para no dejar procesos huérfanos en el televisor (por ejemplo, si se cayó la red sin cerrar la entrada estándar).
- El agente se ejecuta en segundo plano bajo el usuario `shell`, resolviendo por reflexión el servicio del sistema `android.hardware.input.IInputManager` y su método `injectInputEvent`.
- Recibe comandos a través de `stdin` e inyecta pulsaciones directamente en la cola de eventos del sistema, reduciendo la latencia de respuesta a milisegundos.
- Mientras el agente se inicializa o si la TV no logra cargarlo, la aplicación conmuta de forma transparente al comando `input` del sistema para evitar interrupciones.

#### Protocolo del agente
El canal entre la aplicación y el agente opera en texto plano, con un comando por línea. Ahora cada comando lleva un identificador numérico de secuencia y la respuesta lo repite; de esta manera, una respuesta tardía nunca se confunde con la del comando siguiente:

| Comando | Descripción | Respuesta |
|---|---|---|
| `<id> ping` | Verificación de disponibilidad de la JVM del agente | `pong <id>` |
| `<id> k <code1> <code2>...` | Pulsación normal (Down + Up) de una o varias teclas en orden | `ok <id>` |
| `<id> kl <code>` | Pulsación prolongada (Down, Down con repeat=1 y bandera `FLAG_LONG_PRESS`, retardo de 600 ms, Up) | `ok <id>` |
| `<id> kd <code>` | Evento de pulsación hacia abajo (Down) | `ok <id>` |
| `<id> ku <code>` | Evento de liberación hacia arriba (Up) | `ok <id>` |
| `quit` | Finalización controlada del agente residente (sin id) | Cierra el proceso |

Cada comando enviado mediante `send` espera la confirmación correspondiente a su identificador (`ok <id>` o `pong <id>`). Si la espera supera el tiempo límite (`TIMEOUT`), las teclas **no** se reenvían mediante `input` del sistema para evitar duplicar pulsaciones, dado que el agente ya recibió la línea y es probable que la haya ejecutado; el reintento vía `input` solo se ejecuta si falló la escritura en el canal (`FAILED`).

### 3. Cola de envío y agrupamiento por lotes
Todas las teclas emitidas por la interfaz convergen en un canal desacoplado (`Channel<KeyEntry>`) gestionado por un despachador monohilo (`Dispatchers.IO.limitedParallelism(1)`):
- **Estructura atómica por gesto**: Cada interacción del usuario genera una entrada (`KeyEntry`) que asocia su marca de tiempo y su lote de códigos de tecla (`codes`). Nunca se parte un lote al procesar o descartar eventos.
- **Lotes agrupados**: Toma la primera entrada y agrupa hasta 20 entradas pendientes adicionales que ya se encuentren esperando en la cola, enviándolas en una sola orden hacia el agente residente (`k ...`) o hacia el comando de respaldo (`input keyevent ...`).
- **Control de descarte por caducidad**: Solo se descartan entradas completas que acumulen más de 2.5 segundos de atraso (`System.currentTimeMillis() - e.at > 2500`), evitando respuestas desfasadas si la tasa de entrada supera el procesamiento de la TV.
- **Telemetría de latencia**: Registra el tiempo de viaje de las pulsaciones recientes (últimas 20 muestras) y publica la media móvil en milisegundos para diagnóstico en tiempo real.

### 4. Sondeo periódico del sistema
Mientras la pestaña de control permanece en primer plano, se ejecuta un ciclo de sondeo cada 2 segundos mediante una consulta unificada en shell:
- **Volumen**: Analiza la sección `- STREAM_MUSIC:` de `dumpsys audio` para obtener el nivel actual, escala máxima y estado de silencio (mute).
- **Multimedia**: Analiza `dumpsys media_session` extrayendo el paquete activo, estado de reproducción (`PlaybackState`), posición de reproducción y metadatos del contenido.
- **Foco de ventana**: Detecta el paquete en primer plano mediante `dumpsys window | grep -m1 mCurrentFocus`.
- **Sincronización temporal**: Lee `/proc/uptime` para extrapolar localmente la posición del medio en reproducción entre intervalos de sondeo sin saturar la red.
- **Protección de interactividad**: Si el usuario envía pulsaciones, el ciclo de sondeo se suspende temporalmente durante 2.5 segundos para no competir por los recursos de CPU del televisor.

### 5. Control de volumen en lazo cerrado
Dado que Android TV no siempre ofrece una llamada de shell para saltar directamente a un porcentaje de volumen en todos los fabricantes, la función `adjustVolume`:
1. Consulta el estado real del volumen en `dumpsys audio`.
2. Calcula la diferencia frente al porcentaje objetivo.
3. Envía un lote calculado de teclas `KEYCODE_VOLUME_UP` (24) o `KEYCODE_VOLUME_DOWN` (25).
4. Vuelve a consultar el volumen real tras un breve lapso, mide el desplazamiento obtenido por pulsación (`step`) adaptándose al firmware del televisor, y repite la corrección (hasta 8 iteraciones) hasta alcanzar el valor dentro del margen de tolerancia.
5. **Límites de protección y detección de salida fija**: Aplica un tope estricto de 60 pulsaciones en total por llamada para no saturar barras de sonido ni receptores externos; si tras enviar pulsaciones el nivel de volumen no responde (por ejemplo, en salidas de audio con volumen fijo o modo ARC/eARC), el proceso se detiene emitiendo un aviso de advertencia.

---

## Pestañas de la Aplicación

### 1. Control
Centro principal de mando del televisor:
- **Encabezado superior**: Tecla de encendido / apagado (pulsación corta: `KEYCODE_POWER` 26; pulsación prolongada: `KEYCODE_SLEEP` 223), selección de fuente de entrada (`KEYCODE_TV_INPUT` 178), alternar silencio (`KEYCODE_VOLUME_MUTE` 164) y acceso directo a configuración (`KEYCODE_SETTINGS` 176).
- **Tarjetas inteligentes contextuales**:
  - *Barra de volumen*: Indicador en tiempo real del porcentaje de audio con control deslizante de valor absoluto mediante lazo cerrado.
  - *Tarjeta de reproducción*: Información de la sesión activa (paquete o título), estado actual (reproduciendo / en pausa), posición temporal extrapolada, botones multimedia rápidos (retroceso 30 s, reproducir/pausa, avance 30 s) y un control deslizante arrastrable para efectuar saltos relativos de +/- 5 minutos en pasos de 10 segundos.
  - *Barra enfocada*: Cuando la ventana en foco corresponde a los ajustes del sistema (`com.android.tv.settings`), analiza la jerarquía UI con `uiautomator dump` e identifica controles deslizantes enfocados (`SeekBar`, `Slider`, `ProgressBar`), mostrando su etiqueta y valor numérico.
- **Modos de control de navegación**:
  - *Flechas*: Cruceta direccional (D-Pad) con soporte de repetición continua al mantener pulsado y botón central de confirmación (OK).
  - *Touchpad*: Área táctil para enviar gestos de navegación (deslices para arriba, abajo, izquierda y derecha; pulsación simple para OK).
  - *Números*: Teclado numérico del 0 al 9 con teclas de confirmación y borrado.
  - *Teclado*: Campo de texto para redactar en el móvil y transferir cadenas completas a campos de texto en pantalla mediante `input text`. Los espacios se codifican como `%s` y el resto del texto se protege entre comillas simples mediante `shQuote` (sin barras invertidas de escape, ya que `input text` no las interpreta); solo admite caracteres contenidos en el conjunto estándar ASCII.
  - *Barra (Modo relativo)*: Control deslizante con comportamiento de resorte o palanca (joystick); mientras se arrastra genera comandos relativos de izquierda (`KEYCODE_DPAD_LEFT` 21) o derecha (`KEYCODE_DPAD_RIGHT` 22) según la graduación del desplazamiento, y al soltarse retorna automáticamente a la posición central neutra.
- **Controles inferiores**: Fila de navegación estándar (Atrás, Inicio con soporte para listar aplicaciones recientes al mantener pulsado, Menú), bloque de control de volumen y canales, controles de transporte multimedia y teclas de colores (Rojo, Verde, Amarillo, Azul).

### 2. Apps
Explorador y gestor de aplicaciones instaladas en el televisor:
- **Detección exhaustiva**: Consulta actividades registradas con categoría `LEANBACK_LAUNCHER` y `LAUNCHER` mediante `cmd package query-activities`, con respaldo sobre `pm list packages -3`.
- **Filtro y caché**: Barra de búsqueda interactiva y persistencia local en `apps.json` para permitir acceso instantáneo sin consultar la red en cada apertura.
- **Acciones**: Lanzamiento directo mediante utilidades del sistema (`monkey`), creación de accesos directos personalizados en la pestaña de Botones, detención forzada del proceso remoto (`am force-stop`) con validación segura de paquetes y copia del nombre de paquete al portapapeles.

### 3. Botones
Panel de macros y disparadores automatizados organizados por páginas:
- **Organización**: Pestañas de agrupamiento configurables, reordenamiento ascendente y descendente de botones, duplicación y prueba individual inmediata desde el editor.
- **Acciones encadenadas**: Permite construir secuencias combinando los 9 tipos de acción soportados.
- **Portabilidad y seguridad**: Funcionalidad para exportar e importar la colección completa de botones mediante cadenas JSON transferibles por el portapapeles. Los nombres de paquete en acciones `app` y `wait_app` se validan estrictamente mediante `isSafePkg` (solo letras, números, punto y guion bajo; longitud máxima de 255 caracteres sin metacaracteres) tanto al importar como al ejecutarlos, descartando acciones que no cumplan el criterio. Además, al importar se advierte al usuario si existen botones con acciones `shell` para que revise los comandos antes de ejecutarlos.

### 4. Pro
Herramientas avanzadas, atajos técnicos y diagnóstico:
- **Entradas**: Selector de fuente (`KEYCODE_TV_INPUT`), comandos directos a `HDMI 1` (243), `HDMI 2` (244), `HDMI 3` (245), `HDMI 4` (246) y sintonizador de TV en vivo (`KEYCODE_TV` 170).
- **Ajustes directos del sistema**: Apertura sin pasos intermedios de los paneles nativos de Android TV (`am start -a android.settings.*`) para Red Wi-Fi, Bluetooth, Pantalla, Audio, Administrador de Aplicaciones, Almacenamiento, Accesibilidad, Fecha y Hora, Idioma y Opciones de Desarrollador.
- **Herramientas de mantenimiento**: Captura remota de pantalla (captura con `screencap` a archivo y descarga por ADB pull para evitar defectos de transmisión binaria), visualizador y guardado en galería, panel de información del sistema (modelo, versión de Android, nivel de parche, número de serie, tiempo de actividad, memoria disponible y uso de disco), cierre de la aplicación en primer plano (`killForeground`), liberación de memoria RAM en segundo plano (`am kill-all`), apagado rápido de panel y reinicio de la TV con confirmación.
- **Temporizador de sueño autónomo**: Temporizadores predefinidos (15, 30, 60 y 90 minutos) y cancelación. El conteo corre directamente en el propio televisor mediante un proceso desvinculado con PID registrado (`nohup sh -c 'echo $$ > /data/local/tmp/tclsleep.pid; sleep ...; input keyevent 223; rm -f /data/local/tmp/tclsleep.pid' &`). Al iniciar un temporizador nuevo, se cancela automáticamente cualquier temporizador anterior activo para evitar procesos concurrentes. La pantalla se apaga aun si el móvil se desconecta o la aplicación se cierra.
- **Monitor de rendimiento**: Informa el estado de operación del agente residente (activo o en modo de compatibilidad `input`) y la latencia promedio del envío de comandos.
- **Consola shell interactiva**: Terminal de comandos con historial de salida para ejecutar instrucciones arbitrarias sobre la TV con privilegios de usuario `shell`.

### 5. Ajustes
Parámetros de red y configuración del vínculo ADB:
- Dirección IP primaria (red local).
- Dirección IP secundaria o alternativa (servicios VPN como Tailscale).
- Puerto de depuración ADB (predeterminado 5555).
- Dirección MAC del adaptador de red para paquetes Wake-on-LAN.
- Acción manual para enviar paquete de encendido por red y forzar reintento de conexión.

---

## Formato JSON de Botones y Catálogo de Acciones

La configuración completa de la aplicación y los botones personalizados se almacenan dentro de `config.json` en el directorio de almacenamiento privado de la aplicación mediante `AtomicFile`, garantizando escrituras atómicas seguras ante cortes o fallos. Si al iniciar la aplicación el archivo `config.json` resulta ilegible o corrupto, se aparta renombrándolo como `config.json.bad` para permitir su recuperación manual sin sobrescribir los datos dañados, iniciándose una configuración limpia por defecto.

Los botones pueden exportarse e importarse como un arreglo JSON.

### Tipos de acción disponibles

| Tipo (`type`) | Descripción | Parámetros |
|---|---|---|
| `key` | Inyección de código de tecla numérico | `code` (Int), `long` (Boolean, opcional), `repeat` (Int, opcional) |
| `text` | Escritura de texto literal (solo ASCII, espacios como `%s` y protegido con `shQuote`) | `text` (String) |
| `app` | Lanzamiento de aplicación por paquete (validado con `isSafePkg`) | `pkg` (String) |
| `shell` | Ejecución de comando de terminal | `cmd` (String) |
| `url` | Apertura de URL o enlace profundo (deep link) | `url` (String) |
| `delay` | Pausa temporal en la secuencia | `ms` (Long) |
| `wait_app` | Espera activa hasta que una app esté al frente (validado con `isSafePkg`) | `pkg` (String), `timeoutMs` (Long, opcional, defecto 8000) |
| `volume_to` | Ajuste de volumen en lazo cerrado (tope de 60 pulsaciones, detección de salida fija) | `percent` (Int, 0 a 100) |
| `sleep_timer` | Programación de temporizador de sueño en la TV (cancela el anterior) | `minutes` (Int, 1 a 600) |

### Ejemplo de botón exportado

```json
[
  {
    "id": "e3b0c442-98fc-1c14-9afbf4c8996fb924",
    "label": "Cine Nocturno",
    "icon": "movie",
    "color": 6560290,
    "page": "Macros",
    "actions": [
      {
        "type": "app",
        "pkg": "com.netflix.ninja"
      },
      {
        "type": "wait_app",
        "pkg": "com.netflix.ninja",
        "timeoutMs": 10000
      },
      {
        "type": "volume_to",
        "percent": 18
      },
      {
        "type": "sleep_timer",
        "minutes": 90
      }
    ]
  }
]
```

### Catálogo de iconos admitidos (IconRegistry)

El campo `icon` utiliza identificadores textuales estables definidos en `IconRegistry.kt`. Si se procesa una configuración previa con emojis o un identificador no reconocido, el sistema recurre al icono `star` por defecto.

| Categoría | Identificadores disponibles (`icon`) |
|---|---|
| **Medios** | `play`, `pause`, `stop`, `next`, `prev`, `ff`, `rw`, `movie`, `theaters`, `music`, `live`, `subtitles` |
| **Sonido** | `volume_up`, `volume_down`, `volume_off`, `speaker`, `equalizer`, `bluetooth` |
| **Sistema** | `power`, `sleep`, `timer`, `settings`, `wifi`, `refresh`, `info`, `terminal` |
| **Navegación** | `home`, `back`, `menu`, `apps`, `search`, `input`, `keyboard` |
| **Otros** | `tv`, `cast`, `games`, `light`, `dark`, `bulb`, `bolt`, `fire`, `star`, `heart`, `camera` |

---

## Compilación del Agente Residente (agent.dex)

El código fuente del agente residente reside en `agent/src/Agent.java` y debe compilarse a formato DEX para que la aplicación pueda desplegarlo dentro de la TV.

### Requisitos previos
- JDK instalado con soporte para `javac --release 8`.
- Android SDK configurado con `platforms/android-35/android.jar` y la herramienta `d8` dentro de `build-tools`.

### Procedimiento
Defina la variable `ANDROID_SDK_ROOT` con la ruta de su Android SDK (el script la exige) y ejecute:

```bash
export ANDROID_SDK_ROOT=/ruta/a/tu/android-sdk
cd agent
./build.sh
```

El script ejecuta los siguientes pasos:
1. Compila `Agent.java` con `javac` generando bytecode compatible con Java 8.
2. Procesa las clases resultantes mediante `d8 --release --min-api 26` produciendo `out/classes.dex`.
3. Copia el archivo resultante a `app/src/main/assets/agent.dex` para ser empaquetado como activo en el APK.

---

## Compilación y Pruebas del Proyecto Android

### Requisitos de entorno
- JDK 17 o superior.
- Android SDK configurado para API nivel 35.
- Archivo `local.properties` en la raíz del repositorio apuntando al SDK:

```properties
sdk.dir=/ruta/a/tu/android-sdk
```

### Ejecución de pruebas unitarias
Las pruebas unitarias validan la serialización polimórfica, el escape de texto para terminal, el catálogo de iconos y los analizadores sintácticos de salida de ADB:

```bash
./gradlew testDebugUnitTest
```

### Generación del paquete de depuración
Para compilar el APK depurable:

```bash
./gradlew assembleDebug
```

El binario resultante se genera en:
`app/build/outputs/apk/debug/app-debug.apk`

Instalación directa en el dispositivo móvil:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Límites Conocidos y Consideraciones Técnicas

| Característica / Escenario | Comportamiento y limitaciones técnicas |
|---|---|
| **Menús de calibración de imagen TCL** | Los paneles nativos de configuración de imagen provistos por TCL (`com.tcl.tv`) no exponen su estructura de vistas al subsistema de accesibilidad ni a `uiautomator`. Debido a esto, la aplicación no puede extraer los valores numéricos absolutos de controles deslizantes (como brillo, contraste o color); para manipular estos parámetros debe emplearse el modo de control Barra relativo. |
| **Escritura de texto** | El mecanismo de entrada `input text` provisto por el sistema operativo Android subyacente únicamente procesa caracteres contenidos en el conjunto estándar ASCII. Los espacios se transfieren codificados como `%s` y la cadena restante se protege mediante `shQuote` (comillas simples). Caracteres acentuados, símbolos extendidos o caracteres especiales no son interpretados correctamente por la consola del televisor. |
| **Atajos directos de entrada HDMI** | Los códigos de tecla correspondientes a entradas físicas directas (`HDMI 1` al `HDMI 4`, keycodes 243 a 246) dependen de la implementación y versión de firmware del fabricante; en determinados modelos de TCL estos eventos son omitidos por la capa de hardware y se requiere abrir el selector general de entradas (`KEYCODE_TV_INPUT` 178). |
| **Arranque en televisores de baja memoria** | En televisores con 1 GB de memoria RAM o recursos de procesamiento reducidos, el arranque inicial de la JVM secundaria que ejecuta el agente residente a través de `app_process` puede demorar hasta 30 segundos. Durante esta ventana de inicio, la aplicación conmuta automáticamente al comando `input` del sistema para no bloquear la interacción. |
| **Iconografía de aplicaciones** | Con el propósito de mantener agilidad operativa y evitar transferencias pesadas de recursos gráficos sobre la sesión ADB, la aplicación no descarga los iconos visuales de los paquetes instalados en el televisor; en su lugar, genera elementos gráficos locales con la letra inicial y colores deterministas derivados del identificador de paquete. |
| **Suspensión profunda y conectividad** | Al entrar en reposo profundo (deep sleep), ciertos modelos de televisor apagan el controlador de red o terminan el proceso de depuración ADB en el puerto 5555. La eficacia del paquete de reactivación Wake-on-LAN está sujeta a si el hardware de red del televisor mantiene alimentación energética durante el modo de espera. |
| **Seguridad de la clave ADB** | El par de claves ADB se almacena en el directorio privado de la aplicación (`filesDir`). En compilaciones debug (`app-debug.apk`), cualquier usuario con acceso ADB al teléfono puede acceder a estos archivos mediante el comando `run-as com.tclpro.remote`. Para entornos donde la seguridad física o lógica del dispositivo móvil sea prioritaria, debe generarse e instalarse una compilación release (`assembleRelease`), la cual deshabilita `run-as`. |
| **Salidas de audio de volumen fijo / ARC** | Si el televisor tiene configurada una salida de volumen fijo o un sistema receptor de audio externo donde `dumpsys audio` no refleja cambios en el nivel de `STREAM_MUSIC`, el control de volumen en lazo cerrado detiene los envíos tras detectar falta de respuesta (o al alcanzar el tope de 60 pulsaciones) para evitar saturar el bus de audio. |

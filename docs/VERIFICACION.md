# Compilación y verificación

## Proyectos Android

Cada carpeta de la tabla es un proyecto Gradle independiente. Instala **Android SDK Platform 35**, usa **JDK 17** y selecciona **Gradle 8.9**. Los proyectos usan Android Gradle Plugin 8.7.3. Se pueden abrir por separado en Android Studio.

| Carpeta | Uso | Android mínimo |
| --- | --- | --- |
| `apps/resumen-reloj` | Aplicación de resúmenes de WhatsApp 0.2 | Android 11 |
| `apps/esferas-redmi` | Cargador experimental 0.5.0 | Android 12 |
| `experimentos/sonda-ble` | Exploración GATT 0.2 | Android 12 |
| `experimentos/notificaciones-simuladas` | Emisor de notificaciones de prueba para un emulador aislado | Android 9 |

Desde la raíz del repositorio, con Gradle en `PATH` y el SDK configurado en `ANDROID_HOME`:

```powershell
gradle -p apps/resumen-reloj assembleDebug lintDebug
gradle -p apps/esferas-redmi assembleDebug lintDebug
gradle -p experimentos/sonda-ble assembleDebug lintDebug
gradle -p experimentos/notificaciones-simuladas assembleDebug lintDebug
```

Gradle deja los APK de depuración en `build/outputs/apk/debug/` de cada módulo. **Esferas Redmi** genera `apps/esferas-redmi/build/outputs/apk/debug/EsferasRedmi-debug.apk`. **Resumen para reloj** genera `apps/resumen-reloj/app/build/outputs/apk/debug/app-debug.apk`. Las apps usan permisos de Android para notificaciones o dispositivos cercanos, según la función.

**Esferas Redmi** usa **Android SDK Build Tools 35.0.0**. Los demás proyectos usan las **Build Tools 34.0.0** predeterminadas por Android Gradle Plugin 8.7. Instálalas desde el SDK Manager si aún faltan. [Compatibilidad de Android Gradle Plugin 8.7](https://developer.android.com/build/releases/agp-8-7-0-release-notes#compatibility)

## Comprobar el resumen con mensajes sintéticos

Usa un **emulador aislado sin WhatsApp instalado**. El emisor de prueba usa el ID de paquete `com.whatsapp` para ejercitar el filtro real de la app. Instala los APK de **Resumen para reloj** y **notificaciones-simuladas** en ese emulador. Activa el acceso a las notificaciones para **Resumen para reloj** y permite publicar notificaciones al emisor y a **Resumen para reloj**. Abre el panel de notificaciones tras la pausa de agrupación.

```powershell
adb shell am broadcast -n com.whatsapp/cl.niar.fixture.PostFixture --ei stage 1
```

| `stage` | Caso cubierto |
| --- | --- |
| 1 | Grupo con dos remitentes, imagen, chat separado y resumen global de WhatsApp. |
| 2 | Mensajes nuevos en el mismo grupo. |
| 3 | Conversación que supera el límite de siete mensajes. |
| 4 | Líneas largas que superan el presupuesto de caracteres. |
| 0 | Retirada de la notificación de grupo para comprobar la retirada de su resumen. |

La prueba del emulador cubre la agrupación en Android. La recepción física se comprueba por separado activando el reenvío para **Resumen para reloj** en Mi Fitness.

## Comprobar el binario de Linterna Verde

```powershell
python -X utf8 herramientas/check_face.py esferas/linterna-verde/output/Linterna-Verde-10934.face --id 10934
Get-FileHash esferas/linterna-verde/output/Linterna-Verde-10934.face -Algorithm SHA256
Get-FileHash apps/esferas-redmi/src/main/assets/Linterna-Verde.face -Algorithm SHA256
```

El resultado esperado es **48 checksums correctos**, **5 vistas previas de 390 × 450** y **6 campos dinámicos**. Los dos archivos deben tener el mismo SHA-256. El binario histórico con ID 30934 se conserva en `esferas/linterna-verde/output/Linterna-Verde.face`.

## Ejecutar la transferencia simulada

Compila primero la variante debug de Esferas Redmi con el comando de arriba. Este ejemplo de PowerShell usa el JDK y `ANDROID_HOME` configurados. Si usas un directorio de datos de Gradle distinto del predeterminado, configura `GRADLE_USER_HOME`.

```powershell
$gradleHome = if ($env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME } else { "$env:USERPROFILE/.gradle" }
$bc = (Get-ChildItem "$gradleHome/caches/modules-2/files-2.1/org.bouncycastle/bcprov-jdk18on/1.78.1" -Filter '*.jar' -Recurse |
    Select-Object -First 1).FullName
$android = Join-Path $env:ANDROID_HOME 'platforms/android-35/android.jar'
$compiled = 'apps/esferas-redmi/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes'
$fixture = 'experimentos/transferencia-simulada'
$out = "$fixture/build/classes"
New-Item $out -ItemType Directory -Force | Out-Null
javac -encoding UTF-8 -cp "$compiled;$bc;$android" -d $out "$fixture/android/os/Build.java" "$fixture/cl/niar/esferasredmi/transport/ProtocolFixture.java"
if ($LASTEXITCODE -ne 0) { throw 'Falló la compilación de la prueba' }
java -cp "$out;$compiled;$bc;$android" cl.niar.esferasredmi.transport.ProtocolFixture esferas/linterna-verde/output/Linterna-Verde-10934.face
java -cp "$out;$compiled;$bc;$android" cl.niar.esferasredmi.transport.ProtocolFixture esferas/linterna-verde/output/Linterna-Verde.face 10935 6543
```

La primera ejecución verifica los **435.261 bytes** del paquete con ID **10934**. La segunda convierte una copia al ID **10935**, comprueba que el ID de origen se conserva y verifica la transferencia desde el desplazamiento **6543**. Ambas comprueban autenticación y activación. El reloj simulado usa una clave de prueba y sus respuestas están programadas. Consulta [la bitácora](BITACORA.md) para el resultado del Redmi físico.

## Cargador en el reloj físico

Para ejecutar la prueba con el reloj, sigue los pasos de instalación y libera el canal Bluetooth durante el envío. [Guía de instalación de Linterna Verde](INSTALAR-ESFERA.md)

El **Redmi Watch 6 Active Global 3.230.201** recibió el binario con ID **10934**, devolvió **3 (`INSTALL_USED`)** y lo confirmó como activo. La retransmisión anterior de Capybara se conserva como control de diagnóstico y requiere el archivo exacto del catálogo. [Prueba física](BITACORA.md#linterna-verde-con-id-10934)

En la prueba de **Esferas Redmi 0.6.0** en el Samsung, el importador abrió el archivo histórico con ID **30934** y habilitó su instalación al convertirlo a **10935**. El archivo exportado pasó el validador de Linterna Verde con sus 48 sumas correctas. La app también importó la clave desde el ZIP local de Mi Fitness, conservó la copia cifrada después de cerrar la app y autenticó el enlace con el Redmi. Para esa comprobación Bluetooth se pausaron ambas apps mediante ADB y se restauraron luego.

### Pausa automática con Shizuku

Prueba en Samsung con **Android 17**, **Shizuku 13.6.0** iniciado por USB y **Esferas Redmi 0.6.0** autorizada.

| Prueba | Resultado observado en Android |
| --- | --- |
| Pulsar **Instalar en el Redmi** con Linterna Verde ya instalada | Esferas Redmi cambió ambos paquetes de `enabled=0` (estado predeterminado) a `enabled=3` (desactivados para el usuario). El reloj informó que ya tenía el ID **10934** y Esferas Redmi restauró ambos a `enabled=0`. El flujo se detuvo antes de transferir la esfera. |
| Forzar el cierre de Esferas Redmi con las dos apps pausadas | El servicio restauró ambos paquetes al estado predeterminado. Al reabrir Esferas Redmi, **Restaurar apps** permite cerrar el registro de la interrupción. |

### Linterna Verde Reactor

EasyFace 4.51 compiló el proyecto del perfil `66590` con la fuente de calorías activas `823`. El validador comprobó el ID `10935`, 48 sumas, cinco vistas previas de 390 × 450 y los siete campos dinámicos, incluida la fuente compilada `109`. La simulación confirmó los **488.551 bytes** y la activación.

El Redmi físico devolvió el código `7` cuando el selector estaba lleno. Tras liberar un cupo y volver a intentar, confirmó el ID **10935 activo**. La instalación tardó **8 min 22 s** desde el inicio de la conexión Bluetooth hasta la confirmación, alrededor de **0,97 kB/s** de extremo a extremo. Durante el envío ambos paquetes estuvieron en `enabled=3` y la pausa automática los devolvió a `enabled=0` al terminar. El usuario comprobó visualmente que el panel de calorías mostraba un valor en el reloj y confirmó que se reanudó la sincronización.

Una compilación de prueba redujo las cinco miniaturas del selector de 390 × 450 a 195 × 225. El paquete pasó de **488.551 a 239.036 bytes**. El fondo y los dígitos de la esfera activa coincidieron byte por byte. Falta probar esa compilación en el reloj.

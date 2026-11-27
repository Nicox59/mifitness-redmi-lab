# Compilación y verificación

## Proyectos Android

Cada carpeta de la tabla es un proyecto Gradle independiente. Instala **Android SDK Platform 35**, usa **JDK 17 o superior** y selecciona **Gradle 8.9**. Los proyectos usan Android Gradle Plugin 8.7.3. Se pueden abrir por separado en Android Studio.

| Carpeta | Uso | Android mínimo |
| --- | --- | --- |
| `apps/resumen-reloj` | Aplicación de resúmenes de WhatsApp 0.2 | Android 11 |
| `apps/esferas-redmi` | Cargador experimental 0.4.2 | Android 12 |
| `experimentos/sonda-ble` | Exploración GATT 0.2 | Android 12 |
| `experimentos/notificaciones-simuladas` | Emisor de notificaciones de prueba para un emulador aislado | Android 9 |

Desde la raíz del repositorio, con Gradle en `PATH` y el SDK configurado en `ANDROID_HOME`:

```powershell
gradle -p apps/resumen-reloj assembleDebug lintDebug
gradle -p apps/esferas-redmi assembleDebug lintDebug
gradle -p experimentos/sonda-ble assembleDebug lintDebug
gradle -p experimentos/notificaciones-simuladas assembleDebug lintDebug
```

Gradle deja los APK de depuración en `build/outputs/apk/debug/` de cada módulo. En **Resumen para reloj**, el módulo está en `apps/resumen-reloj/app`. Las apps usan permisos de Android para notificaciones o dispositivos cercanos, según la función.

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
python -X utf8 herramientas/check_face.py esferas/linterna-verde/output/Linterna-Verde.face
Get-FileHash esferas/linterna-verde/output/Linterna-Verde.face -Algorithm SHA256
Get-FileHash apps/esferas-redmi/src/main/assets/Linterna-Verde.face -Algorithm SHA256
```

El resultado esperado es **48 checksums correctos**, **5 vistas previas de 390 × 450** y **6 campos dinámicos**. Los dos archivos deben tener el mismo SHA-256. Si se vuelve a compilar la esfera en EasyFace, comprueba ambas copias antes de probar el APK.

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
java -cp "$out;$compiled;$bc;$android" cl.niar.esferasredmi.transport.ProtocolFixture esferas/linterna-verde/output/Linterna-Verde.face
```

El resultado esperado confirma autenticación, **435.261 bytes** y activación del ID **30934**. El reloj simulado usa una clave de prueba y sus respuestas están programadas. Consulta [la bitácora](BITACORA.md) para el resultado del Redmi físico.

## Cargador en el reloj físico

**Esferas Redmi** necesita un Redmi compatible, un vínculo existente y la clave de ese vínculo introducida en el Samsung. Mi Fitness o Notify pueden estar ocupando la conexión mientras sincronizan. Para la prueba histórica se liberó temporalmente el enlace y se devolvieron los permisos habituales después. La opción de transferencia de Capybara es un control de diagnóstico de la variante debug y requiere el archivo exacto del catálogo que ya se verificó durante las pruebas.

En el firmware 3.230.201, el resultado observado para **Linterna Verde** fue el código 6 antes de transferir. El control con **Capybara** confirmó el transporte de una esfera oficial previamente instalada en ese mismo reloj.

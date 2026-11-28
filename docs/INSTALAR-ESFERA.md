# Instalar Linterna Verde

La instalación se comprobó en un **REDMI Watch 6 Active Global** (`miwear.watch.q65agl`) con firmware **3.230.201**, vinculado a un Samsung mediante Mi Fitness. El reloj recibió **435.261 bytes**, devolvió **3 (`INSTALL_USED`)** y confirmó que **Linterna Verde**, ID **10934**, era la esfera activa. La guía parte de ese modelo y ese firmware. [Bitácora de la prueba física](BITACORA.md#linterna-verde-con-id-10934)

## Requisitos

- Un teléfono con **Android 12 o superior**, Bluetooth activo y el reloj ya vinculado. Conserva ese vínculo durante toda la prueba.
- La **clave de autenticación Bluetooth de 32 dígitos hexadecimales** del vínculo actual. La prueba usó la clave del vínculo existente de Mi Fitness. Obtén la de tu propio reloj antes de interrumpir la conexión. El método depende de la versión de Mi Fitness y del dispositivo. Busca el apartado **Mi Fitness / Mi Health / Xiaomi Wear**. [Referencia de vinculación de Xiaomi en Gadgetbridge](https://gadgetbridge.org/basics/pairing/huami-xiaomi-server/)
- Para compilar en el PC, instala **JDK 17**, **Gradle 8.9**, **Android SDK Platform 35** y **Build Tools 35.0.0**. Instala **Platform Tools** si vas a usar ADB. [SDK Manager de Android Studio](https://developer.android.com/studio/intro/update#sdk-manager)

## Compilar e instalar el APK

Con `gradle` en `PATH` y `ANDROID_HOME` apuntando al SDK, ejecuta desde un directorio de trabajo:

```powershell
git clone https://github.com/Nicox59/mifitness-redmi-lab.git
cd mifitness-redmi-lab
gradle -p apps/esferas-redmi assembleDebug lintDebug
```

El APK queda en `apps/esferas-redmi/build/outputs/apk/debug/EsferasRedmi-debug.apk`. Para instalarlo por USB, activa la depuración USB en Android, conecta el teléfono y autoriza el PC cuando aparezca la solicitud. Usa `adb devices` para confirmar que el teléfono aparece con estado `device`. [Guía de ADB](https://developer.android.com/tools/adb#Enabling)

```powershell
adb devices
adb install -r apps/esferas-redmi/build/outputs/apk/debug/EsferasRedmi-debug.apk
```

Para compilar desde Android Studio, abre `apps/esferas-redmi` como proyecto y ejecuta la variante `debug` en el teléfono.

## Enviar la esfera al reloj

1. Abre **Esferas Redmi** y concede **Dispositivos cercanos**. Comprueba que la pantalla muestre **ID 10934**.
2. Cierra Mi Fitness y, si la usas, Notify for Xiaomi. Ambas pueden volver a ocupar el enlace Bluetooth en segundo plano. Si ocurre, libera el enlace como se indica más abajo.
3. Pulsa **Instalar en el Redmi** e introduce la clave directamente en el teléfono. Esferas Redmi la usa durante esa sesión.
4. Espera a que termine el porcentaje de envío y aparezca el resultado. En el Samsung de la prueba, el envío tardó varios minutos.
5. Si aparece **El reloj confirmó Linterna Verde como esfera activa**, la instalación y la activación están confirmadas. Si la app dice que está en la lista, selecciona **Linterna Verde** en el selector de esferas del reloj. Después reabre Mi Fitness y Notify.

### Si Mi Fitness vuelve a ocupar Bluetooth

En la prueba física, Mi Fitness intentó abrir el mismo canal RFCOMM después de que el reloj aceptara la preparación, y Android cerró el enlace del cargador. La instalación se completó con Mi Fitness y Notify desactivados temporalmente, manteniendo Bluetooth encendido y el vínculo existente.

Si Android ofrece **Desactivar** en **Ajustes → Aplicaciones**, úsalo durante la transferencia y vuelve a habilitar la aplicación cuando termine. La prueba del Samsung usó ADB en el usuario principal (`0`). Las órdenes de restauración suponen que las apps partieron del estado predeterminado (`enabled=0`). Puedes comprobarlo en la línea del usuario `0` de `adb shell dumpsys package com.xiaomi.wearable` y, si la usas, de `adb shell dumpsys package com.mc.xiaomi1`. Usa las líneas de Notify solo si esa app está instalada.

```powershell
adb shell pm disable-user --user 0 com.xiaomi.wearable
adb shell pm disable-user --user 0 com.mc.xiaomi1
```

Tras recibir el resultado de la transferencia, restaura las apps y ábrelas desde sus iconos:

```powershell
adb shell pm default-state --user 0 com.xiaomi.wearable
adb shell pm default-state --user 0 com.mc.xiaomi1
```

## Qué significa cada resultado

| Etapa o mensaje | Qué indica y qué revisar |
| --- | --- |
| Android indica `unauthorized` en `adb devices` | Desbloquea el teléfono y acepta la autorización de depuración USB. |
| `adb install -r` devuelve `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Android detectó una firma distinta en la versión instalada. Para actualizarla, usa una compilación con la misma clave de firma. |
| Esferas Redmi indica que no encuentra el reloj vinculado | Revisa Bluetooth, **Dispositivos cercanos** y el vínculo existente en Android. |
| «La clave de este reloj no coincide» | Comprueba los 32 dígitos y usa la clave correspondiente al vínculo actual de ese reloj. |
| El reloj ya tiene una esfera con el mismo ID | La app conserva la esfera que ocupa el ID. Si Linterna Verde ya está instalada, selecciónala desde el reloj. |
| El enlace se cierra durante el envío | Revisa si Mi Fitness o Notify se reconectaron. En la prueba, el registro de Android confirmó una segunda conexión al mismo canal. |
| Preparación `4/4` · código `0` | El reloj acepta la solicitud para iniciar la transferencia. |
| Preparación `4/4` · código `6` (`OP_NOT_SUPPORT`) | En el firmware probado, `30934` se rechazó antes de enviar el archivo. Comprueba que el cargador incluya la variante `10934`. |
| Resultado final `4/5` · código `0` o `1` | El reloj informa un fallo de verificación o instalación después del envío. Comprueba el binario incluido, su ID y sus sumas. |
| Resultado final `4/5` · código `2` o `3` | El firmware confirmó la instalación. La app consulta la lista del reloj para comprobar si también quedó activa. |

El número se interpreta según la etapa. Preparación `0` equivale a `READY`, mientras que resultado final `0` equivale a `VERIFY_FAILED`. [Esquema de esferas](https://raw.githubusercontent.com/AstralSightStudios/AstroBox-NG-Module-Pb/main/protos/xiaomi/wear_watch_face.proto) · [Estados de preparación](https://raw.githubusercontent.com/AstralSightStudios/AstroBox-NG-Module-Pb/main/protos/xiaomi/wear_common.proto)

## La diferencia entre los dos archivos

| Archivo | ID | Uso |
| --- | --- | --- |
| [Linterna-Verde-10934.face](../esferas/linterna-verde/output/Linterna-Verde-10934.face) | `10934` | Copia que se instaló en el Redmi físico y se incluye en Esferas Redmi 0.5.0. |
| [Linterna-Verde.face](../esferas/linterna-verde/output/Linterna-Verde.face) | `30934` | Compilación histórica de EasyFace que recibió el código 6. |
| [Linterna-Verde.fprj](../esferas/linterna-verde/Linterna-Verde.fprj) | Perfil `66590` | Proyecto editable para EasyFace 4.51. Ábrelo junto a la carpeta `images/`. |

Con el mismo tamaño declarado, el reloj aceptó el ID oficial `10246` de Wabi-sabi y rechazó `30934`. El análisis del firmware encontró el intervalo numérico **10000–11002** para la preparación. La variante `10934` ajusta el ID de la cabecera `lqsw` y el de `resource.bin`, con sus sumas actualizadas. EasyFace designa otro intervalo al volver a compilar para este perfil. [Comparación y análisis](BITACORA.md#comparación-del-identificador-en-el-redmi-físico)

El cargador incluye una sola esfera. El archivo que usa está en `apps/esferas-redmi/src/main/assets/Linterna-Verde.face`. Al regenerar ese archivo, mantén coherentes el ID que envía el cargador, los dos ID del binario y las sumas. El validador comprueba esos datos, las vistas previas y los campos dinámicos de Linterna Verde. [Validación y transferencia simulada](VERIFICACION.md)

## Cómo se comprobó

- **Reloj físico.** El APK de diagnóstico envió la esfera `10934`, recibió `INSTALL_USED` y leyó el ID como activo en la lista del reloj.
- **Versión publicada.** Esferas Redmi 0.5.0 incorpora el mismo archivo y el flujo que comprueba el resultado final antes de verificar la activación. Pasaron la compilación, lint y la simulación.
- **Simulador.** Comprueba la autenticación, los bytes originales, el orden de los mensajes y la activación con respuestas programadas. [Reproducir la simulación](VERIFICACION.md#ejecutar-la-transferencia-simulada)

Para reportar un problema, indica el modelo exacto, el firmware, la versión de Android y Esferas Redmi, y el mensaje o código de la etapa en que ocurre. Conserva la clave y las exportaciones completas en tu dispositivo. [Issues del repositorio](https://github.com/Nicox59/mifitness-redmi-lab/issues)

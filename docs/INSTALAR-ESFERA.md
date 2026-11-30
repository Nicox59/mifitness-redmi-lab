# Instalar esferas en el REDMI Watch 6 Active

La instalación se comprobó en un **REDMI Watch 6 Active Global** (`miwear.watch.q65agl`) con firmware **3.230.201**, vinculado a un Samsung mediante Mi Fitness. El reloj recibió **435.261 bytes**, devolvió **3 (`INSTALL_USED`)** y confirmó que **Linterna Verde**, ID **10934**, era la esfera activa. La guía parte de ese modelo y ese firmware. [Bitácora de la prueba física](BITACORA.md#linterna-verde-con-id-10934)

## Requisitos

- Un teléfono con **Android 12 o superior**, Bluetooth activo y el reloj ya vinculado. Conserva ese vínculo durante toda la prueba.
- La **clave de autenticación Bluetooth de 32 dígitos hexadecimales** del vínculo actual. Puedes importarla desde una exportación de Mi Fitness o ingresarla manualmente.
- Para que la app pause Mi Fitness y Notify durante la instalación, inicia **Shizuku 13 o posterior** en el perfil principal de Android. También puedes gestionar la pausa desde Ajustes o ADB. [Guía de configuración de Shizuku](https://shizuku.rikka.app/guide/setup/)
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

## Obtener y guardar la clave

1. Sincroniza el reloj en Mi Fitness. En **Perfil → Acerca de la aplicación**, toca el logo varias veces hasta que Mi Fitness confirme que guardó los registros. El ZIP suele estar en **Descargas → wearablelog**. [Guía de exportación de Notify](https://forum.mibandnotify.com/discussion/20139/how-to-get-your-xiaomi-auth-key-code)
2. En Esferas Redmi, pulsa **Obtener clave de Mi Fitness** y **Elegir ZIP y guardar clave**. Selecciona el archivo generado. La app busca la clave por la dirección del reloj que Android tiene vinculado. Si Mi Fitness oculta parte de la dirección, exige que coincidan el sufijo y el modelo Global. Realiza toda la lectura en el teléfono.
3. Si ya conoces la clave, usa **Guardar clave manualmente**. Las siguientes instalaciones la reutilizan desde el almacenamiento privado cifrado con Android Keystore. Si vuelves a vincular el reloj y cambia la clave, vuelve a importarla o reemplázala. **Olvidar clave guardada** borra la copia de Esferas Redmi.

Algunas versiones exportan registros sin la clave o con varias claves del mismo reloj. La app muestra el motivo si no puede elegir una. Puedes generar una exportación reciente después de sincronizar, o usar la opción manual. Conserva el ZIP en tu dispositivo. [Referencia del formato de registro](https://github.com/gdincu/MiBandKey)

## Abrir y convertir un archivo .face

1. Pulsa **Abrir archivo .face** y selecciona una esfera para **REDMI Watch 6 Active**. El importador admite la estructura `lqsw` v7 con recursos `wfxm` que usa el perfil EasyFace del proyecto. Comprueba el directorio, las sumas CRC y una imagen de 390 × 450 en el mapa de recursos.
2. Si el ID original queda fuera de **10000–11002**, pulsa **Convertir ID** y elige un ID libre de ese intervalo. Si el reloj ya tiene una esfera con el mismo ID, la app detiene el proceso antes de preparar el envío. Puedes volver a convertirla a otro ID.
3. Pulsa **Guardar archivo .face** si quieres conservar la copia convertida. El original permanece en su ubicación. Usa **Usar Linterna Verde** para volver a la esfera incluida, ID `10934`.

La validación cubre la estructura del paquete y la compatibilidad básica con el perfil. La instalación la confirma el reloj. Otras variantes de `.face`, incluidos paquetes del catálogo que usan un directorio distinto, pueden fallar la validación.

## Enviar la esfera al reloj

1. Concede **Dispositivos cercanos** y prepara el enlace Bluetooth. Para hacerlo automáticamente, entra a **Pausar Mi Fitness y Notify → Pausar durante cada instalación** con Shizuku activo y concede el permiso.
2. Pulsa **Instalar en el Redmi**. Si aún no guardaste la clave, la app la pide y ofrece recordarla tras una operación correcta.
3. Espera la confirmación del reloj. Si el mensaje indica que la esfera aparece en su lista, puedes activarla en el selector del reloj. La app muestra cuánto tardó la operación desde la apertura de Bluetooth hasta la comprobación final.

Esferas Redmi reduce las copias de datos y las lecturas pequeñas en el teléfono, y conserva el tamaño de bloque negociado y la confirmación del reloj por bloque. El tiempo total depende del enlace y del firmware. La transferencia de referencia tomó varios minutos.

### Si Mi Fitness vuelve a ocupar Bluetooth

En la prueba física, Mi Fitness intentó abrir el mismo canal RFCOMM después de que el reloj aceptara la preparación, y Android cerró el enlace del cargador. La instalación se completó con Mi Fitness y Notify desactivados temporalmente, manteniendo Bluetooth encendido y el vínculo existente.

Con Shizuku, Esferas Redmi pausa las aplicaciones habilitadas al comenzar la instalación y restaura su estado al terminar. Si queda una restauración pendiente, activa Shizuku y pulsa **Restaurar apps**. Puedes volver a abrirlas desde sus iconos para recuperar la sincronización de inmediato. Sin Shizuku, el menú **Pausar Mi Fitness y Notify** permite abrir la ficha de cada aplicación.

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
| Preparación `4/4` · código `6` (`OP_NOT_SUPPORT`) | En el firmware probado, `30934` se rechazó antes de enviar el archivo. Comprueba el ID del archivo seleccionado. |
| Preparación `4/4` · código `7` (`EXCEED_QUANTITY_LIMIT`) | El reloj llegó al límite de esferas guardadas. Elimina una esfera prescindible desde el reloj y vuelve a intentar. |
| Resultado final `4/5` · código `0` o `1` | El reloj informa un fallo de verificación o instalación después del envío. Comprueba que el archivo sea del perfil del reloj y vuelve a validar sus recursos. |
| Resultado final `4/5` · código `2` o `3` | El firmware confirmó la instalación. La app consulta la lista del reloj para comprobar si también quedó activa. |

El número se interpreta según la etapa. Preparación `0` equivale a `READY`, mientras que resultado final `0` equivale a `VERIFY_FAILED`. [Esquema de esferas](https://raw.githubusercontent.com/AstralSightStudios/AstroBox-NG-Module-Pb/main/protos/xiaomi/wear_watch_face.proto) · [Estados de preparación](https://raw.githubusercontent.com/AstralSightStudios/AstroBox-NG-Module-Pb/main/protos/xiaomi/wear_common.proto)

## La diferencia entre los dos archivos

| Archivo | ID | Uso |
| --- | --- | --- |
| [Linterna-Verde-10934.face](../esferas/linterna-verde/output/Linterna-Verde-10934.face) | `10934` | Copia que se instaló en el Redmi físico y se incluye en Esferas Redmi. |
| [Linterna-Verde.face](../esferas/linterna-verde/output/Linterna-Verde.face) | `30934` | Compilación histórica de EasyFace que recibió el código 6. |
| [Linterna-Verde.fprj](../esferas/linterna-verde/Linterna-Verde.fprj) | Perfil `66590` | Proyecto editable para EasyFace 4.51. Ábrelo junto a la carpeta `images/`. |

Con el mismo tamaño declarado, el reloj aceptó el ID oficial `10246` de Wabi-sabi y rechazó `30934`. El análisis del firmware encontró el intervalo numérico **10000–11002** para la preparación. La variante `10934` ajusta el ID de la cabecera `lqsw` y el de `resource.bin`, con sus sumas actualizadas. EasyFace designa otro intervalo al volver a compilar para este perfil. [Comparación y análisis](BITACORA.md#comparación-del-identificador-en-el-redmi-físico)

La esfera incluida en el cargador está en `apps/esferas-redmi/src/main/assets/Linterna-Verde.face`. Al regenerar ese archivo, mantén coherentes los dos ID del binario y las sumas. El cargador lee el ID del archivo validado. El validador comprueba esos datos, las vistas previas y los campos dinámicos de Linterna Verde. [Validación y transferencia simulada](VERIFICACION.md)

## Cómo se comprobó

- **Reloj físico.** El APK de diagnóstico envió la esfera `10934`, recibió `INSTALL_USED` y leyó el ID como activo en la lista del reloj.
- **Versión 0.5.0.** Esferas Redmi incorpora el mismo archivo y el flujo que comprueba el resultado final antes de verificar la activación. Pasaron la compilación, lint y la simulación.
- **Simulador.** Comprueba la autenticación, la transferencia completa, la conversión a un ID alternativo y la reanudación desde un desplazamiento con respuestas programadas. [Reproducir la simulación](VERIFICACION.md#ejecutar-la-transferencia-simulada)

Para reportar un problema, indica el modelo exacto, el firmware, la versión de Android y Esferas Redmi, y el mensaje o código de la etapa en que ocurre. Conserva la clave y las exportaciones completas en tu dispositivo. [Issues del repositorio](https://github.com/Nicox59/mifitness-redmi-lab/issues)

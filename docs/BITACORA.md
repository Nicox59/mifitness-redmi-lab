# Bitácora de Mi Fitness y Redmi Watch 6 Active

Registro de trabajo al 27 de noviembre de 2026. Las pruebas físicas se hicieron en un **Redmi Watch 6 Active Global**, firmware **3.230.201**, vinculado a un Samsung. Mi Fitness oficial **3.60.0i** (`versionCode 360000`) sirvió como referencia. El mod evaluado fue **m0tral 2.2**, basado en Mi Fitness **3.52.0i**, build **137**.

## Punto de partida

El objetivo era complementar Mi Fitness. El problema inicial era que el Redmi mostraba cada mensaje de WhatsApp por separado. La referencia visual de Galaxy mostraba el nombre del chat, varios mensajes recientes y, en grupos, los nombres de los remitentes. La segunda línea de trabajo buscó llevar al reloj un diseño propio con aura de Linterna Verde y conservar los indicadores dinámicos.

Calculadora nativa, respuestas rápidas de WhatsApp desde el reloj, teclado, dictado, control IoT y acciones multimedia quedaron como ideas. Se consideró el soporte de Android para respuestas de notificación y la opción de SMS predefinidos al rechazar llamadas del reloj, pero faltó comprobar una acción equivalente para WhatsApp en este firmware.

## Resumen para reloj

| Etapa | Avance y evidencia |
| --- | --- |
| 0.1 | Primer prototipo Android para convertir varias notificaciones de WhatsApp del mismo chat en un resumen reenviable. |
| 0.2 | Lee mensajes de WhatsApp y WhatsApp Business con `NotificationListenerService`. Usa el identificador de conversación cuando está disponible, deduplica mensajes y conserva hasta siete líneas de mensaje con un límite de 320 caracteres para el cuerpo. Incluye remitentes en grupos y etiquetas de medios cuando Android entrega el tipo de contenido. |
| Prueba Android | Se usó un emisor de notificaciones sintéticas en un emulador aislado para probar lotes de mensajes, conversaciones separadas, una imagen y recortes de texto. |
| Prueba física | Al principio el Redmi no recibió el resumen. En Mi Fitness estaba deshabilitado el reenvío de **Resumen para reloj**. Al habilitarlo, el usuario confirmó que llegó al reloj. |

La app espera 2,5 s de pausa en el chat, con un máximo de 8 s de agrupación. Mantiene el resumen en memoria y lo retira cuando desaparece la notificación de origen. Filtra notificaciones ocultas por la política de Android cuando el sistema expone esa información. Android permite abrir el chat desde el resumen en el teléfono. La cantidad de texto visible en la muñeca depende de cómo lo muestren Mi Fitness y el reloj.

## Linterna Verde

- Diseño de **390 × 450 px** con fondo negro y un aura verde estática. Hora en 24 h, día, mes, pasos y batería son seis campos dinámicos del reloj.
- La primera edición se compiló con EasyFace **4.50**. La edición conservada aquí se compiló con **4.51**, perfil `66590` del Redmi Watch 6 Active.
- El proyecto incluye el archivo editable `.fprj`, la carpeta de bitmaps, la vista previa y el `.face` nativo. El contenedor `lqsw` v7 tiene ID interno **30934**, tamaño **435.261 bytes** y **48 recursos** comprobados con el validador local.
- SHA-256 de la edición 4.51: `bb4707ca235c1e606b4f1a19e6700cf9a4f048c0115084891ff8689768f69b77`.
- La variante con foto personalizada de Mi Fitness se consideró como alternativa para usar el fondo. La plantilla del catálogo fija la posición y selección de indicadores en ese flujo.

[EasyFace 4.51](https://github.com/m0tral/EasyFace/releases/tag/v4.51) · [Ayuda oficial del Redmi Watch 6 Active](https://www.mi.com/global/support/faq/details/KA-728115/)

## Importación con Mi Fitness y Notify

| Vía | Resultado en las pruebas |
| --- | --- |
| Mi Fitness oficial | Las esferas del catálogo aplicaron en el mismo Redmi. Capybara quedó como control positivo. |
| Catálogo online del mod | Fallaron las aplicaciones de esferas, incluso tras reiniciar el reloj. Se observaron errores en Capybara y Liquid Crystal. El creador del mod mencionó en Telegram que había usado IDs de China y agregado manejo del lado del servidor para Global. Era una pista sobre los IDs y el empaquetado en esa versión. |
| Cargador local del mod | Mostró `Failed to get device capabilities` y luego `Failed to decompress the file`. El ZIP armado con el binario nativo y la selección directa del `.face` no resolvieron la importación. El flujo del mod esperaba el paquete exportado por su editor, con metadatos y recursos propios. |
| Abrir el archivo con Mi Fitness oficial | El intento por la acción genérica de Android entró al flujo de pistas GPX. Quedó sin comprobar un selector de `.face` local en esa APK. |
| Entrega desde Esferas Redmi 0.1 a Notify | Notify recibió el archivo mediante una URI `content://` de solo lectura. Su importador rechazó el formato como no válido o no soportado antes de iniciar la transferencia. |
| Vinculación de Notify | El usuario importó en el Samsung la exportación local de Mi Fitness y confirmó que Notify quedó conectado. La clave de vinculación se introdujo después en Esferas Redmi directamente en el teléfono. |

El análisis con REA y JADX permitió comparar cómo la APK oficial y el mod preparaban e interpretaban una instalación. En una prueba del catálogo modificado, el identificador pedido para Capybara era `10245` y el del binario era `20445`. El reloj devolvió `VERIFY_FAILED` con valor 0 en la fase final, mientras que la interfaz mostró 255 (`UNKNOWN`). El 255 por sí solo no identifica el motivo de un fallo. Liquid Crystal fue rechazada en la preparación con código 6 en otra prueba.

## Cargador independiente

| Etapa | Qué se comprobó |
| --- | --- |
| Sonda BLE | Android detectó el reloj emparejado. La conexión GATT terminó con estado 147 (`GATT_CONNECTION_TIMEOUT`). Fue una exploración aparte del transporte que funcionó después. |
| Esferas Redmi 0.2 | El reloj respondió por Bluetooth clásico RFCOMM/SPP. Con la clave de la vinculación existente se pudo iniciar sesión, consultar las esferas y solicitar la preparación de Linterna Verde, que devolvió código 6. |
| Esferas Redmi 0.3 | Se ajustaron los campos de preparación según la APK oficial. Se comprobó que solo una app debía mantener el enlace mientras se probaba. El reloj volvió a devolver 6 para Linterna Verde antes de enviar el archivo. |
| Control previo a 0.4.2 | Capybara con ID `10245` ya estaba instalada. El reloj devolvió 0 a la preparación y 0 al abrir el canal clásico. En ese punto se había confirmado la negociación. |
| Esferas Redmi 0.4.2 | Se enviaron los **372.064 bytes** de Capybara original. El reloj devolvió **3** (`INSTALL_USED`) en la fase final, la app confirmó «Capybara instalada» y se verificó la restauración de la esfera anterior. |
| Prueba simulada de 0.4.2 | Un reloj simulado verificó la autenticación, recibió los **435.261 bytes** de Linterna Verde y confirmó el ID **30934**. La aceptación del simulador depende de sus respuestas programadas. |

La APK oficial prepara la instalación con el comando de esferas 4/4 y recibe el resultado 4/5. El cargador independiente utiliza el canal clásico 22/0 para enviar los datos. El control de Capybara exigía conservar juntos el ID del catálogo, sus metadatos y los bytes originales. El archivo de ese control tenía SHA-256 `73e95c6cfc4cb298f51cf5900dbb3475759b5a5e427d5f0e0a59198742750828` y se retiró del almacenamiento de diagnóstico después de la prueba.

Los códigos dependen de la etapa. En preparación y apertura del canal, 0 indicó aceptación. En el resultado final de la APK oficial, 0 correspondió a `VERIFY_FAILED` y 3 confirmó la instalación de Capybara. El 6 de Linterna Verde es un rechazo previo al envío. Sigue sin confirmarse qué condición concreta provocó ese rechazo.

## Estado al cierre del 27 de noviembre

- **Resúmenes de WhatsApp.** El usuario confirmó que llegaron al Redmi con Mi Fitness. La app original del fabricante sigue disponible para el reloj y el catálogo oficial.
- **Ruta de transferencia.** Validada con el binario original de una esfera oficial ya instalada. Falta un control con una esfera oficial que nunca se haya instalado en ese reloj para evaluar si la autorización previa del identificador influyó.
- **Linterna Verde.** Se conservan el diseño editable y el archivo dinámico verificado localmente. Conseguir que el firmware acepte y muestre esta esfera en el reloj físico sigue pendiente.
- **Contenido del repositorio.** Se conserva el código vigente, las sondas reproducibles, la esfera propia y este registro. Las APK de terceros, los respaldos de vinculación, las capturas privadas y los binarios del catálogo quedan fuera. Esferas Redmi conserva su [licencia y aviso de procedencia](../apps/esferas-redmi/NOTICE.md).

[Protocolo Xiaomi en Gadgetbridge](https://gadgetbridge.org/basics/topics/xiaomi-protobuf/) · [Proyecto watchface-installer](https://github.com/calinhoria/watchface-installer/tree/7f22ace)

## Revisión del 28 de noviembre de 2026

- El Samsung tenía **Mi Fitness 3.60.0i** y **Esferas Redmi 0.4.2**. Se comprobó que la esfera incorporada en Esferas Redmi coincide byte a byte con la edición 4.51 del repositorio y pasa los 48 checksums. El archivo que estaba suelto en Descargas conserva el mismo ID y tamaño, pero tiene otro SHA-256. El cargador usa su copia incorporada.
- REA confirmó que la APK de Mi Fitness incluye `FaceDesignerFragment`. El módulo abre un selector de ZIP del editor y consulta las capacidades por modelo y firmware. Las comprobaciones de capacidades y firma están activadas por defecto en el código de ese módulo. No se confirmó el acceso al importador desde la interfaz de la edición instalada.
- `FaceDesignerFragment.getPushErrorMsg` interpreta el **0** como `VERIFY_FAILED` en el resultado final. REA confirmó que `FaceInstallBleImpl.preInstall` procesa dos formatos de respuesta de preparación y propaga el estado del reloj. El **6** de Linterna Verde se recibió en esa preparación, antes de transferir el archivo. En el [esquema de AstroBox](https://raw.githubusercontent.com/AstralSightStudios/AstroBox-NG-Module-Pb/main/protos/xiaomi/wear_common.proto), el 6 de `PrepareStatus` es **`OP_NOT_SUPPORT`**. El mismo esquema distingue almacenamiento insuficiente (3) y límite de esferas (7). La condición del firmware Global que produce el 6 sigue sin identificarse.
- `FaceInfoBleFragment` usa la licencia y firma devueltas al descargar una esfera del catálogo. La preparación también lleva ID, versión y tamaño. El importador de diseño local de Mi Fitness genera un ID con prefijo `L` y solicita la licencia en el flujo directo con validación de firma habilitada. Falta comprobar qué ruta de diseño admite este modelo Global.
- Se verificó con el codificador del proyecto que las dos solicitudes de Esferas Redmi tenían 25 bytes sin cifrar, sin campo de versión y con licencia y firma vacías. Cambiaban el ID y tamaño. Capybara, ID `10245` con 372.064 bytes, ya estaba instalada y recibió preparación 0. Linterna Verde, ID `30934` con 435.261 bytes, recibió 6. El MD5 y el binario llegan en etapas posteriores. Por ello el rechazo observado no puede venir de una comprobación de los recursos dentro del `.face` enviado.
- En la caché de Mi Fitness, el paquete oficial **10070** también tiene cabecera `lqsw` v7 y 48 entradas. La coincidencia de estructura externa no acredita la aceptación de Linterna Verde. No se estableció si el ID 10070 se había instalado previamente, así que todavía no sirve como control de primera instalación.

### Control de primera instalación con Wabi-sabi

- El usuario confirmó que nunca había aplicado **Wabi-sabi** en ese Redmi. La ficha oficial de Mi Fitness identifica a Xiaomi como autor. El registro de la ficha dio el ID **10246** y **432.840 bytes**.
- Se instaló en el Samsung un diagnóstico temporal separado de Esferas Redmi. Consulta la lista de esferas y, si el ID no figura, envía solo la preparación 4/4 con el ID y tamaño oficiales y con licencia y firma vacías, igual que en la prueba de Linterna Verde. La simulación verificó que el diagnóstico se detiene sin solicitar transferencia con respuestas 0 y 6.
- **Prueba física.** El Redmi confirmó que **10246** no figuraba en su lista y respondió **0 (`READY`)** en el formato simple a la preparación de Wabi-sabi. El diagnóstico cerró el enlace sin enviar el `.face`. Se volvió a iniciar Mi Fitness.
- El firmware acepta preparar al menos un ID oficial nuevo con licencia y firma vacías. Linterna Verde quedó rechazada antes de enviar los recursos. Falta identificar qué distingue la solicitud para el **30934** y verificar qué ocurre en la fase final si el reloj admite su preparación.

### Comparación del identificador en el Redmi físico

Se usó el mismo comando de preparación y el mismo bloque vacío de licencia y firma. Cada consulta abrió su propia sesión. Ninguna solicitó transferir el archivo.

| Solicitud | Tamaño declarado | Respuesta |
| --- | ---: | --- |
| Wabi-sabi `10246` | 432.840 bytes | `0` (`READY`) |
| Linterna Verde `30934` | 432.840 bytes | `6` (`OP_NOT_SUPPORT`) |
| ID de diseñador `L00000000001` | 435.261 bytes | `0` (`READY`) |

La consulta con `30934` y 435.261 bytes no obtuvo respuesta en esta sesión porque falló la apertura Bluetooth. Ese par ya había devuelto 6 en la prueba histórica. El control de igual tamaño aísla el ID como diferencia determinante en la respuesta de preparación. El resultado del ID de diseñador prueba que el reloj admite esa solicitud. Se reiniciaron Mi Fitness y Notify después de las pruebas.

### Regla de preparación encontrada en el firmware Global

- Se descargó del CDN de Xiaomi el paquete que Mi Fitness informó para `miwear.watch.q65agl` y la versión visible **3.230.201**. Su manifiesto interno identifica la compilación `3.230_2610131715` y la placa `q65a_power_dvb`. El SHA-256 del paquete fue `b2ac4708014a401e937cb1cf02cb2892d0a0b83fc97105db2eb1eda557f98d8b`. Las sumas del contenedor exterior, los componentes y el contenedor interior coincidieron.
- El `app.bin` interno tiene SHA-256 `b42ef0331b452a5de66192227a0e464985fb78c4202eb869876fb7afac052dd9`. En el manejador 4/4, desde `0x1006454e`, el firmware convierte el ID de texto a un número en base diez y llama a la comprobación en `0x101cf7dc`. Esa comprobación admite **10.000–11.002** inclusive y trata **0** como caso especial. Al fallar, el manejador escribe **6** en `prepare_status` en `0x1006455c`. Esta rama explica las respuestas físicas de `10246` y `30934`.
- El identificador de diseñador con prefijo `L` alcanzó el caso numérico **0** en la preparación. En el análisis estático de la recepción clásica, la rama de ID cero en `0x10065b18` envía el resultado final **1 (`INSTALL_FAILED`)**. La prueba física se detuvo en la preparación y esta fase final no se ejecutó.

### Linterna Verde con ID 10934

- EasyFace 4.51 asigna IDs de **30000–30999** al compilar para este perfil. Al solicitar `10934`, el compilador generó una referencia con ID `30955`. Se reprodujo esa referencia byte a byte a partir de la esfera propia, cambiando los dos campos de ID y recalculando las sumas del directorio y de `resource.bin`.
- Con el mismo procedimiento se generó [Linterna-Verde-10934.face](../esferas/linterna-verde/output/Linterna-Verde-10934.face). Tiene **435.261 bytes** y SHA-256 `bb26e6e0efc9bf2258488063e1e7439c0d9c03613c3a82268935c11be8c4c50d`. El validador confirmó los 48 recursos, las cinco vistas previas y los seis campos dinámicos. Usar `python -X utf8 herramientas/check_face.py esferas/linterna-verde/output/Linterna-Verde-10934.face --id 10934`.
- El APK temporal de prueba consulta si el **10934** ya existe en el reloj y, si está libre, registra la preparación, el envío, el resultado final y la aparición del ID en la lista. El simulador recibió los 435.261 bytes y confirmó la activación con sus respuestas programadas.
- **Instalación física confirmada.** El firmware 3.230.201 aceptó preparar el ID `10934` con código **0**, recibió los **435.261 bytes** y devolvió **3 (`INSTALL_USED`)**. La consulta posterior devolvió `10934` con `active=true`.
- En los dos primeros intentos, Mi Fitness abrió el mismo canal RFCOMM en segundo plano y Android cerró el enlace de transferencia. La instalación se completó con Mi Fitness y Notify desactivados temporalmente. Luego se restauró y verificó el estado original de ambas aplicaciones.
- Esferas Redmi **0.5.0** incorpora el mismo binario validado y verifica la respuesta final del reloj antes de comprobar la activación.

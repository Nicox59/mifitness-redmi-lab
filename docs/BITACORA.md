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

## Estado al cierre

- **Resúmenes de WhatsApp.** El usuario confirmó que llegaron al Redmi con Mi Fitness. La app original del fabricante sigue disponible para el reloj y el catálogo oficial.
- **Ruta de transferencia.** Validada con el binario original de una esfera oficial ya instalada. Falta un control con una esfera oficial que nunca se haya instalado en ese reloj para evaluar si la autorización previa del identificador influyó.
- **Linterna Verde.** Se conservan el diseño editable y el archivo dinámico verificado localmente. Conseguir que el firmware acepte y muestre esta esfera en el reloj físico sigue pendiente.
- **Contenido del repositorio.** Se conserva el código vigente, las sondas reproducibles, la esfera propia y este registro. Las APK de terceros, los respaldos de vinculación, las capturas privadas y los binarios del catálogo quedan fuera. Esferas Redmi conserva su [licencia y aviso de procedencia](../apps/esferas-redmi/NOTICE.md).

[Protocolo Xiaomi en Gadgetbridge](https://gadgetbridge.org/basics/topics/xiaomi-protobuf/) · [Proyecto watchface-installer](https://github.com/calinhoria/watchface-installer/tree/7f22ace)

# Mi Fitness y Redmi Watch 6 Active

Complementos Android y una esfera editable para el **Redmi Watch 6 Active Global**. El reloj de las pruebas físicas usaba el firmware **3.230.201** y estaba vinculado a un Samsung.

| Componente | Estado |
| --- | --- |
| [Resumen para reloj 0.2](apps/resumen-reloj/) | Los resúmenes de WhatsApp llegaron al reloj por Mi Fitness después de habilitar el reenvío para la app. |
| [Linterna Verde](esferas/linterna-verde/) | Proyecto EasyFace 4.51 y esfera dinámica compilada. El reloj rechazó la preparación de esta esfera con código 6. |
| [Esferas Redmi 0.4.2](apps/esferas-redmi/) | Cargador experimental. Se confirmó en el reloj la retransmisión de Capybara, una esfera oficial previamente instalada. |

La [bitácora completa](docs/BITACORA.md) reúne la cronología, versiones, resultados, códigos de error y pruebas pendientes. Los [pasos de compilación y verificación](docs/VERIFICACION.md) permiten retomar las pruebas.

## Activar los resúmenes en el reloj

1. Instala **Resumen para reloj** en el Samsung. Dentro de la app, concede acceso a las notificaciones de Android y permite que publique notificaciones.
2. En Mi Fitness, entra al Redmi en **Dispositivo → Notificaciones de aplicaciones** y activa **Resumen para reloj**. El nombre o la ubicación del menú puede variar con la versión de Mi Fitness.
3. Envía varios mensajes a un mismo chat en una ráfaga y abre el resumen en el reloj. Para evitar recibir también cada mensaje individual, desactiva el reenvío de **WhatsApp** en Mi Fitness. Mantén habilitadas las notificaciones de WhatsApp en Android para que el resumen pueda leerlas.

## Esfera editable

![Vista previa de la esfera Linterna Verde](esferas/linterna-verde/preview.png)

Abre [Linterna-Verde.fprj](esferas/linterna-verde/Linterna-Verde.fprj) en EasyFace 4.51 con `images/` en la misma carpeta. La [esfera compilada](esferas/linterna-verde/output/Linterna-Verde.face) mide 390 × 450 px e incluye hora, fecha, pasos y batería. La vista previa usa valores de ejemplo. [EasyFace 4.51](https://github.com/m0tral/EasyFace/releases/tag/v4.51)

El [aviso de Esferas Redmi](apps/esferas-redmi/NOTICE.md) documenta las adaptaciones de software de terceros y su licencia AGPL v3.

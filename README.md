# Mi Fitness y Redmi Watch 6 Active

Complementos Android y una esfera editable para el **Redmi Watch 6 Active Global**. El reloj de las pruebas físicas usaba el firmware **3.230.201** y estaba vinculado a un Samsung.

| Componente | Estado |
| --- | --- |
| [Resumen para reloj 0.2](apps/resumen-reloj/) | Los resúmenes de WhatsApp llegaron al reloj por Mi Fitness después de habilitar el reenvío para la app. |
| [Linterna Verde](esferas/linterna-verde/) | Esfera dinámica propia con ID `10934`. El reloj confirmó su instalación y activación. |
| [Esferas Redmi 0.5.0](apps/esferas-redmi/) | Cargador experimental para Android 12 o superior. Incluye la esfera validada en el Redmi físico. |

## Instalar Linterna Verde

La guía cubre desde compilar el APK hasta confirmar que la esfera quedó activa. Incluye cómo usar la clave de tu vínculo existente, liberar el canal Bluetooth e interpretar la respuesta del reloj. [Guía de instalación](docs/INSTALAR-ESFERA.md)

El firmware **3.230.201** rechazaba el ID original `30934` con código **6** al preparar la instalación. La variante `10934` se transfirió y quedó activa en el Redmi físico. [Análisis del firmware y resultados](docs/BITACORA.md#regla-de-preparación-encontrada-en-el-firmware-global)

## Activar los resúmenes en el reloj

1. Compila e instala **Resumen para reloj** en un teléfono con Android 11 o superior. Dentro de la app, concede acceso a las notificaciones y permite que publique notificaciones. [Compilación de los proyectos Android](docs/VERIFICACION.md#proyectos-android)
2. En Mi Fitness, entra al Redmi en **Dispositivo → Notificaciones de aplicaciones** y activa **Resumen para reloj**. El nombre o la ubicación del menú puede variar con la versión de Mi Fitness.
3. Envía varios mensajes a un mismo chat en una ráfaga y abre el resumen en el reloj. Para evitar recibir también cada mensaje individual, desactiva el reenvío de **WhatsApp** en Mi Fitness. Mantén habilitadas las notificaciones de WhatsApp en Android para que el resumen pueda leerlas.

## Esfera editable

![Vista previa de la esfera Linterna Verde](esferas/linterna-verde/preview.png)

Abre [Linterna-Verde.fprj](esferas/linterna-verde/Linterna-Verde.fprj) en EasyFace 4.51 con `images/` en la misma carpeta. La [esfera validada con ID 10934](esferas/linterna-verde/output/Linterna-Verde-10934.face) mide 390 × 450 px e incluye hora, fecha, pasos y batería. La vista previa usa valores de ejemplo. EasyFace asigna un ID del rango 30000–30999 al volver a compilar para este perfil. [EasyFace 4.51](https://github.com/m0tral/EasyFace/releases/tag/v4.51)

El [aviso de Esferas Redmi](apps/esferas-redmi/NOTICE.md) documenta las adaptaciones de software de terceros y su licencia AGPL v3.

## Verificar el proyecto

- Compila las apps Android, valida la esfera y ejecuta las pruebas de notificaciones y transferencia. [Compilación y verificación](docs/VERIFICACION.md)
- Consulta los resultados físicos, los controles con Capybara y Wabi-sabi y el origen del código 6. [Bitácora](docs/BITACORA.md)

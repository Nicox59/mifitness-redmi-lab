# Mi Fitness y Redmi Watch 6 Active

Complementos Android y una esfera editable para el **Redmi Watch 6 Active Global**. El reloj de las pruebas físicas usaba el firmware **3.230.201** y estaba vinculado a un Samsung.

| Componente | Estado |
| --- | --- |
| [Resumen para reloj 0.2](apps/resumen-reloj/) | Los resúmenes de WhatsApp llegaron al reloj por Mi Fitness después de habilitar el reenvío para la app. |
| [Linterna Verde](esferas/linterna-verde/) | Esfera dinámica propia con ID `10934`. El reloj confirmó su instalación y activación. |
| [Esferas Redmi 0.5.0](apps/esferas-redmi/) | Cargador experimental para Android 12 o superior. Incluye la esfera validada en el Redmi físico. |

La [bitácora completa](docs/BITACORA.md) reúne la cronología, versiones, resultados, códigos de error y pruebas pendientes. Los [pasos de compilación y verificación](docs/VERIFICACION.md) permiten retomar las pruebas.

## Instalar Linterna Verde

1. Compila e instala **Esferas Redmi** en un teléfono Android ya vinculado al reloj. [Compilación y prueba física](docs/VERIFICACION.md#cargador-en-el-reloj-físico)
2. Libera temporalmente el enlace Bluetooth de Mi Fitness y Notify. Abre **Esferas Redmi**, pulsa **Instalar en el Redmi** e introduce en el teléfono la clave de 32 dígitos hexadecimales de tu vínculo existente.
3. Espera la confirmación del reloj antes de reabrir las apps de sincronización. En la prueba física, el archivo de 435.261 bytes tardó varios minutos.

El ID original `30934` devolvía el código **6** al preparar la instalación. El firmware Global estudiado admite IDs numéricos del **10000 al 11002** en esa etapa. La copia `10934` pasó la preparación y quedó activa. La prueba cubre el **Redmi Watch 6 Active Global 3.230.201**. [Resultados y análisis del firmware](docs/BITACORA.md#regla-de-preparación-encontrada-en-el-firmware-global)

## Activar los resúmenes en el reloj

1. Instala **Resumen para reloj** en el Samsung. Dentro de la app, concede acceso a las notificaciones de Android y permite que publique notificaciones.
2. En Mi Fitness, entra al Redmi en **Dispositivo → Notificaciones de aplicaciones** y activa **Resumen para reloj**. El nombre o la ubicación del menú puede variar con la versión de Mi Fitness.
3. Envía varios mensajes a un mismo chat en una ráfaga y abre el resumen en el reloj. Para evitar recibir también cada mensaje individual, desactiva el reenvío de **WhatsApp** en Mi Fitness. Mantén habilitadas las notificaciones de WhatsApp en Android para que el resumen pueda leerlas.

## Esfera editable

![Vista previa de la esfera Linterna Verde](esferas/linterna-verde/preview.png)

Abre [Linterna-Verde.fprj](esferas/linterna-verde/Linterna-Verde.fprj) en EasyFace 4.51 con `images/` en la misma carpeta. La [esfera validada con ID 10934](esferas/linterna-verde/output/Linterna-Verde-10934.face) mide 390 × 450 px e incluye hora, fecha, pasos y batería. La vista previa usa valores de ejemplo. EasyFace asigna un ID del rango 30000–30999 al volver a compilar para este perfil. [EasyFace 4.51](https://github.com/m0tral/EasyFace/releases/tag/v4.51)

El [aviso de Esferas Redmi](apps/esferas-redmi/NOTICE.md) documenta las adaptaciones de software de terceros y su licencia AGPL v3.

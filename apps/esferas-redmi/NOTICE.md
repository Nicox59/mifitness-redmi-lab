# Esferas Redmi 0.5.0

Aplicación Android para instalar la esfera Linterna Verde mediante un vínculo existente con un REDMI Watch 6 Active. Requiere Android 12 o superior. Usa la clave de vinculación en memoria durante la sesión, sin acceso a Internet.

El transporte incluye adaptaciones de [watchface-installer](https://github.com/calinhoria/watchface-installer/tree/7f22ace), derivado de [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge). La aplicación se distribuye bajo la GNU AGPL v3. El código incluye el transporte SPP, la autenticación y el protocolo de esferas. El APK usa Bouncy Castle bajo su licencia de distribución.

Para compilar, abre esta carpeta en Android Studio con Android SDK 35, Build Tools 35.0.0, JDK 17 y Gradle 8.9. Ejecuta `gradle assembleDebug lintDebug`. [Guía de instalación y resultados](../../docs/INSTALAR-ESFERA.md)

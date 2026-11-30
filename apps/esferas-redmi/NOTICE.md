# Esferas Redmi 0.6.0

Aplicación Android para instalar Linterna Verde y esferas .face compatibles mediante un vínculo existente con un REDMI Watch 6 Active. Requiere Android 12 o superior. El APK funciona sin acceso a Internet. Puedes guardar la clave de forma local con Android Keystore.

El transporte incluye adaptaciones de [watchface-installer](https://github.com/calinhoria/watchface-installer/tree/7f22ace), derivado de [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge). La aplicación se distribuye bajo la GNU AGPL v3. El código incluye el transporte SPP, la autenticación y el protocolo de esferas. El APK usa Bouncy Castle bajo su licencia de distribución. La pausa automática usa la [API de Shizuku](https://github.com/RikkaApps/Shizuku-API), distribuida bajo licencia MIT.

Para compilar, abre esta carpeta en Android Studio con Android SDK 35, Build Tools 35.0.0, JDK 17 y Gradle 8.9. Ejecuta `gradle assembleDebug lintDebug`. [Guía de instalación y resultados](../../docs/INSTALAR-ESFERA.md)

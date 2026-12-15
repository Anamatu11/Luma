# MindSpore Lite

La app usa MindSpore Lite **2.9.0**, la misma versión con la que se convirtió `assets/luma.ms`.
Cada integrante descarga el `.aar` una vez en su equipo. Sin él, la app no compila.

1. Descargar el paquete oficial (página: https://www.mindspore.cn/lite/docs/en/master/use/downloads.html,
   sección 2.9.0, Android-aarch64):

   https://ms-release.obs.cn-north-4.myhuaweicloud.com/2.9.0/MindSporeLite/lite/release/android/gpu/mindspore-lite-2.9.0-android-aarch64.tar.gz

2. Verificar que el SHA-256 sea
   `2bf05e02a5dcb9d8bc497c47a6b928e5f002ac5830de047fff543fa875aba7f5`.
   En PowerShell: `Get-FileHash .\mindspore-lite-2.9.0-android-aarch64.tar.gz -Algorithm SHA256`

3. Descomprimir (`tar -xzf mindspore-lite-2.9.0-android-aarch64.tar.gz`) y copiar solo
   `mindspore-lite-2.9.0-android-aarch64/mindspore-lite-2.9.0.aar` a esta carpeta
   (`android/app/libs/`).

Si se cambia la versión del modelo convertido, descargar la versión de MindSpore Lite que
corresponda y actualizar esta guía. El paquete solo trae librerías ARM: la inferencia funciona en
celulares y emuladores ARM, no en emuladores x86.

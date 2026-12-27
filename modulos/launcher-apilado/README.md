# Launcher con Recientes apilado

Usa el launcher de Xiaomi 6.01.03, que trae las apps recientes apiladas, en HyperOS 2 con Android 14. Son dos partes que van juntas:

- **`launcher_apilado`** (KernelSU): monta el launcher nuevo encima del original.
- **`ArregloApilado.apk`** (Vector, para **Pantalla de inicio**): corrige lo que no es compatible con Android 14.

## Instalar

El APK es de Xiaomi y no se reparte aquí. Necesitas `MiuiHome` **6.01.03.1924** con su firma original.

1. Instala y activa `ArregloApilado.apk` en Vector.
2. Abre `launcher_apilado.zip` con 7-Zip y añade el APK exactamente en esta ruta:
   ```text
   system/product/priv-app/MiuiHome/MiuiHome.apk
   ```
3. Instala el zip desde KernelSU Next > Módulos y reinicia.

Sin ese APK el módulo no hace nada.

`service.sh` apaga además el medidor de fluidez de Android (`interaction_jank_monitor`), que cerraba este launcher porque no conoce sus tipos de animación. El sistema lo vuelve a encender tras cada arranque, así que lo revisa cada minuto durante la primera media hora y luego cada 30 minutos.

## Apagar

Desactiva `launcher_apilado` en KernelSU Next y reinicia: vuelve el launcher original.

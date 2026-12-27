# Arreglo del lector QR de Wi-Fi

En Ajustes > Wi-Fi, el lector de QR mostraba la cámara pero no leía ningún código. Complemento de Vector (LSPosed) para **Ajustes**.

**Causa:** el lector elige una imagen de 2400×1080 y en `ingres` la cámara la entrega deformada a ese tamaño. Xiaomi ya lo corrige para otros modelos, pero no para este.

**Arreglo:** fuerza 1440×1080, la proporción del sensor.

## Opciones

Se aplican al volver a abrir el lector:

```sh
setprop persist.qrfix.w 1440   # 0 = no forzar
setprop persist.qrfix.h 1080
logcat -s QrFix
```

## Apagar

```sh
su -c '/data/adb/modules/zygisk_vector/cli modules disable com.esteban.qrwifi; am force-stop com.android.settings'
```

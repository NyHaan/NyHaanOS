# Portada en la tarjeta de música

Dibuja la portada de la canción en la tarjeta de música en vez de los círculos de color de Xiaomi. Complemento de Vector (LSPosed) para **Interfaz del sistema**.

<img src="../../img/bloqueo-musica.png" width="220" alt="Tarjeta de música con la portada">

Si algo falla, se ve la tarjeta original.

## Apagar

```sh
su -c '/data/adb/modules/zygisk_vector/cli modules disable com.esteban.portadamusica; killall com.android.systemui'
```

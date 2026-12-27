# Arreglo de red para Pinterest y X

Evita que Pinterest y X se cierren solos. Complemento de Vector (LSPosed) para **Pinterest** y **X**.

**Causa:** los anuncios de Google que llevan dentro usan el Cronet antiguo de Android (`libcronet.114`), que cierra un descriptor que no es suyo. En el registro sale como `fdsan: attempted to close file descriptor 0` o `udp_socket_posix.cc: Bad file descriptor`. Es el mismo fallo que [XiaomiPlayStoreFix](https://github.com/leapdragon/XiaomiPlayStoreFix) corrige en Play Store.

**Arreglo:** `HttpEngineNativeProvider.createBuilder()` devuelve el motor Java que ya traen las apps.

## Comprobar

```sh
logcat -s RedApps   # "anuncios pasados al motor Java"
```

Si sale `OJO, usa HttpEngine`, una actualización de la app ha cambiado el camino y hay que revisar el módulo.

## Apagar

```sh
su -c '/data/adb/modules/zygisk_vector/cli modules disable com.esteban.redapps'
```

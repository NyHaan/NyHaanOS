# NyHaanOS

Isla dinámica, animación de carga y "Acerca del teléfono". Complemento de Vector (LSPosed) para **Ajustes**, **Interfaz del sistema** y **Reloj**.

<img src="../../img/isla-musica.png" width="220" alt="Isla expandida con música"> <img src="../../img/carga.png" width="220" alt="Animación de carga"> <img src="../../img/acerca.png" width="220" alt="Acerca del teléfono">

## Isla

Música, llamadas, carga, temporizador, cronómetro, grabadora, grabación de pantalla, notas de voz, mapas, descargas, linterna, audífonos, silencio y batería baja.

| Gesto | Qué hace |
|---|---|
| Tocar | Abre la app (o los controles, en la linterna y la grabación de pantalla) |
| Mantener pulsado | La expande |
| Deslizar arriba | La cierra |
| Deslizar de lado | La esconde |

## Ajustes

| Ajuste (`settings put secure …`) | Valores |
|---|---|
| `nyhaan_isla` | `1` encendida, `0` apagada |
| `nyhaan_carga` | `1` corazón, `2` rosa, `0` la de Xiaomi |
| `nyhaan_luz` | Intensidad de la linterna, de 10 a 100 |

## Acerca del teléfono

Solo cambia lo que se ve en pantalla, no las propiedades del sistema. Los textos son constantes de `Hook.java`: `VERSION`, `AUTOR`, `MODELO` y `CPU`. "Snapdragon 8 Gen 1+" es un adorno; el chip real es el 8 Gen 1. El logo se genera con `logo.py`.

## Notas técnicas

- Los avisos nuevos llegan a `MiuiNotificationListener`, no a `NotificationListener`.
- `NotificationEntry` no tiene `getSbn()` en esta ROM: se lee el campo `mSbn`.
- La cámara solo da un nivel de linterna, así que la intensidad se escribe en `/sys/class/leds/led:torch_0` y `torch_1` y se activa con `led:switch_2`, que hay que volver a poner a 0 al apagar.
- Al llegar un aviso flotante la isla se recoge (`HeadsUpManager.setEntryPinned`).
- Al descartar una grabación de pantalla solo se borra el vídeo si coincide exactamente uno por su hora de inicio.

Probar sin llamadas ni grabaciones reales (`llamada`, `mapa`, `bajada`, `pantalla`, `nota`, `cascos`, `pila`; `fin` lo quita):

```sh
am broadcast -a com.esteban.nyhaanos.PRUEBA -p com.android.systemui --es que llamada
logcat -s NyHaanIsla
```

## Apagar

```sh
su -c '/data/adb/modules/zygisk_vector/cli modules disable com.esteban.nyhaanos; killall com.android.systemui'
```

Tras actualizarlo, cierra Ajustes por completo o seguirá saliendo el logo de Xiaomi.

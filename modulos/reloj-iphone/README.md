# Reloj del bloqueo

Hora y fecha al estilo iPhone, notificaciones en cascada y linterna en el botón izquierdo. Complemento de Vector (LSPosed) para **Interfaz del sistema**.

<img src="../../img/bloqueo.png" width="220" alt="Reloj normal"> <img src="../../img/bloqueo-alta.png" width="230" alt="Números altos con el búho delante">

Usa el diseño oculto `classic_plus` de MIUI y redibuja la hora y la fecha. Ese diseño lo activa el ajuste `constant_lockscreen_info` de [`rom/ajustes.sh`](../../rom/ajustes.sh). Elegir otro diseño en el editor de bloqueo quita este reloj.

## Ajustes

| Ajuste (`settings put secure …`) | Valores |
|---|---|
| `reloj_iphone_alto` | `0` hora normal, `1` números altos. Si no existe, salen los altos |
| `reloj_iphone_notis` | `0` quita la cascada de notificaciones |
| `reloj_iphone_linterna` | `0` devuelve el botón de Xiaomi |
| `reloj_iphone_atajos` | `1` devuelve la página de atajos al deslizar a la derecha |
| `reloj_iphone_fondo` | Número del fondo de bloqueo al que corresponde el recorte |

`assets/mascara.png` hace que el búho tape los números altos y solo vale para esa foto. Con otro fondo el reloj sale entero.

## Cómo está hecho

| Archivo | Qué hace |
|---|---|
| `Hook.java` | Engancha `MiuiTextGlassView` (hora) y `ClassicTextAreaView` (fecha) |
| `Digits.java` | Dibuja los números |
| `Cascade.java` | Notificaciones que siguen al dedo. `OMEGA` es la rapidez y `ZETA` el rebote |
| `Torch.java` | Botón de linterna |
| `glifos.py` | Saca los números altos de la letra Inter |

Si el dibujo falla 6 veces seguidas, vuelve solo el reloj normal. La cascada hace lo mismo.

## Apagar

[`quitar.sh`](quitar.sh) desactiva el complemento y repone un reloj clásico de MIUI:

```sh
adb shell "su -c sh" < quitar.sh
```

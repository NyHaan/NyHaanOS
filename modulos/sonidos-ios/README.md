# Sonidos del sistema

Pone tus propios sonidos encima de los de MIUI sin tocar `/product`. Módulo de KernelSU (`sonidos_ios`).

**Los audios no van incluidos.** Crea una carpeta `ui` junto a `module.prop` con los `.ogg` que quieras cambiar:

| | |
|---|---|
| Teclado | `KeypressStandard` `KeypressDelete` `KeypressReturn` `KeypressSpacebar` `Effect_Tick` |
| Bloqueo y energía | `Lock` `Unlock` `LowBattery` `charging` `charge_wireless` |
| Cámara y captura | `camera_click` `camera_focus` `VideoRecord` `VideoStop` `screenshot` |
| Mensajes y llamadas | `MessageSent` `MessageSendOut` `InCallNotification` |

`KeypressStandard.ogg` es obligatorio: el módulo lo usa para comprobar que los sonidos están puestos. Después comprime el contenido de esta carpeta (con `module.prop` en la raíz del zip) e instálalo desde KernelSU Next > Módulos.

Los tonos de llamada, avisos y alarma se eligen en Ajustes > Sonido.

## Apagar

Desactívalo en KernelSU Next y reinicia.

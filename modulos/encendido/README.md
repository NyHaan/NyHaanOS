# Encendido

Ruido de cinta vieja y un casete dibujado a mano que gira y rebobina hasta que el teléfono arranca. Módulo de KernelSU (`nyhaan_encendido`).

<img src="../../img/encendido.png" width="220" alt="Casete del encendido">

La animación (`encendido.zip`) va en la [Release](https://github.com/NyHaan/NyHaanOS/releases/latest). Para generarla hacen falta Python 3 y Pillow:

```sh
python casete.py 0 238
python empaquetar.py boot_casete 24
```

`boot.py` dibuja la alternativa del corazón roto: `python boot.py 0 240` y `python empaquetar.py boot 30`.

El zip va sin comprimir, y la parte que se repite va 40 veces con `p 1` para no gastar memoria.

## Apagar

KernelSU Next > Módulos > **Encendido NyHaanOS** > desactivar y reiniciar. No toca `/product`: vuelve la animación original.

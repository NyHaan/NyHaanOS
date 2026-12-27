<p align="center"><img src="img/portada.jpg" alt="NyHaanOS" width="100%"></p>

<p align="center">
  <b>HyperOS con otra cara para el Redmi K50 Gaming.</b><br>
  Un casete, un corazón roto, trazos a mano y un búho.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/NyHaanOS-1.0.1-f4a6e0?style=for-the-badge&labelColor=0b060a" alt="NyHaanOS 1.0.1">
  <img src="https://img.shields.io/badge/HyperOS-2.0.8.0-f4a6e0?style=for-the-badge&labelColor=0b060a" alt="HyperOS 2.0.8.0">
  <img src="https://img.shields.io/badge/Android-14-f4a6e0?style=for-the-badge&labelColor=0b060a" alt="Android 14">
  <img src="https://img.shields.io/badge/ingres-Redmi_K50_Gaming-f4a6e0?style=for-the-badge&labelColor=0b060a" alt="ingres">
  <img src="https://img.shields.io/badge/licencia-MIT-f4a6e0?style=for-the-badge&labelColor=0b060a" alt="Licencia MIT">
</p>

<p align="center">
  <a href="https://github.com/NyHaan/NyHaanOS/releases/latest"><b>Descargar</b></a> ·
  <a href="docs/INSTALACION.md"><b>Instalar</b></a> ·
  <a href="#qué-trae"><b>Módulos</b></a> ·
  <a href="CHANGELOG.md"><b>Cambios</b></a>
</p>

NyHaanOS es un conjunto de módulos propios que cambian el aspecto y arreglan fallos de HyperOS 2 sobre la ROM de [xiaomi.eu](https://xiaomi.eu). No modifica las particiones del sistema: cada módulo se puede apagar por separado y todo vuelve a como estaba.

## Cómo se ve

| Encendido | Bloqueo | Carga |
|:---:|:---:|:---:|
| <img src="img/encendido.png" width="250" alt="Casete girando al encender"> | <img src="img/bloqueo.png" width="250" alt="Pantalla de bloqueo con la hora y el búho"> | <img src="img/carga.png" width="250" alt="Corazón roto que se llena al cargar"> |
| Un casete que gira y rebobina hasta que arranca | Hora como la del iPhone, linterna y cámara | Un corazón roto que se llena y se cose |

| Música en la isla | Llamada y música a la vez | Mapa en la isla |
|:---:|:---:|:---:|
| <img src="img/isla-musica.png" width="250" alt="Isla expandida con la carátula completa"> | <img src="img/isla-llamada.png" width="250" alt="Isla con una llamada en curso y la música en un círculo"> | <img src="img/isla-mapa.png" width="250" alt="Isla con los metros, el giro y el tiempo de la ruta"> |
| Mantener pulsado la expande | La segunda sale en un círculo | Metros al giro, minutos y llegada |

| Temporizador | Música en el bloqueo | Acerca del teléfono |
|:---:|:---:|:---:|
| <img src="img/isla-temporizador.png" width="250" alt="Isla con el temporizador, pausar y cancelar"> | <img src="img/bloqueo-musica.png" width="250" alt="Tarjeta de música con la portada del disco en el bloqueo"> | <img src="img/acerca.png" width="250" alt="Acerca del teléfono con NyHaanOS"> |
| Pausar y cancelar sin abrir la app | La portada del disco llena la tarjeta | Con su nombre y su firma |

<sub>La llamada y la ruta de las capturas son de prueba.</sub>

## Qué trae

**Aspecto**

| Módulo | Qué hace |
|---|---|
| [`nyhaanos`](modulos/nyhaanos) | Isla dinámica, animación de carga y "Acerca del teléfono" |
| [`encendido`](modulos/encendido) | Animación de encendido |
| [`reloj-iphone`](modulos/reloj-iphone) | Reloj del bloqueo, notificaciones en cascada y linterna |
| [`portada-en-tarjeta`](modulos/portada-en-tarjeta) | La portada del disco en la tarjeta de música |
| [`mis-widgets`](modulos/mis-widgets) | Widgets de pasos, actividad y tiempo de uso |
| [`sonidos-ios`](modulos/sonidos-ios) | Cambia los sonidos del sistema por los tuyos (los audios no van incluidos) |

**Arreglos y mantenimiento**

| Módulo | Qué hace |
|---|---|
| [`launcher-apilado`](modulos/launcher-apilado) | Hace compatible el launcher con Recientes apilado |
| [`arreglo-qr-wifi`](modulos/arreglo-qr-wifi) | Arregla el lector QR de Ajustes > Wi-Fi |
| [`arreglo-red-apps`](modulos/arreglo-red-apps) | Evita que Pinterest y X se cierren solos |
| [`integridad-auto`](modulos/integridad-auto) | Mantiene la configuración de Tricky Store |
| [`aviso-waenhancer`](modulos/aviso-waenhancer) | Avisa cuando hay versión nueva de WaEnhancer |

### La isla

La isla muestra música, llamadas, carga, temporizador, cronómetro, grabaciones de audio y de pantalla, navegación, descargas, linterna, audífonos y modo silencio. Tocar abre la app, mantener pulsado la expande, deslizar hacia arriba la cierra y deslizar de lado la esconde. Si pasan dos cosas a la vez, la segunda sale en un círculo a la derecha.

La linterna tiene su propio control: tocar la isla abre un botón de encender y apagar y una barra de intensidad del 10 al 100 %. No molestar y silencio salen en la isla en vez de la franja de Xiaomi que tapaba la barra. En horizontal la isla se esconde.

Cuando llega un aviso flotante la isla se recoge, y si hay uno que no se puede apartar, como un temporizador sonando, no se abre hasta cerrarlo. Al grabar la pantalla, la isla trae dos botones: guardar el vídeo o descartarlo.

## Instalar

> [!WARNING]
> Está hecho y probado solo en **un** Redmi K50 Gaming / POCO F4 GT (`ingres`) con HyperOS 2.0.8.0 de xiaomi.eu y root. En otro modelo o versión puede fallar o dejar la interfaz reiniciándose. Úsalo bajo tu responsabilidad y con copia de tus datos.

1. Baja los archivos de la [última versión](https://github.com/NyHaan/NyHaanOS/releases/latest).
2. Sigue **[la guía de instalación](docs/INSTALACION.md)**. Sirve tanto si ya tienes xiaomi.eu con root como si empiezas desde cero.

Este repo no incluye la ROM, el launcher de Xiaomi ni audios de terceros.

## Compilar

Hace falta Windows, JDK 17 y el SDK 34 de Android, colocados así:

```text
modulos/tools/jdk/<carpeta del JDK 17>
modulos/tools/sdk/build-tools/34.0.0
modulos/tools/sdk/platforms/android-34
```

```powershell
$env:NYOS_CLAVE = 'tu clave de firma'
powershell -ExecutionPolicy Bypass -File modulos\nyhaanos\build.ps1
```

La primera vez se crea una clave de firma en la carpeta del módulo. Guárdala: Android solo actualiza una app si va firmada con la misma. Un APK tuyo no se instala encima del de la Release; hay que desinstalar antes el otro.

## Créditos y licencia

El código y los dibujos de NyHaanOS se publican con licencia [MIT](LICENSE). No cubre lo que es de otros:

- La base es [xiaomi.eu](https://xiaomi.eu) sobre HyperOS, de Xiaomi.
- El root y los complementos usan [KernelSU Next](https://github.com/KernelSU-Next/KernelSU-Next), [NeoZygisk](https://github.com/JingMatrix/NeoZygisk) y [Vector](https://github.com/JingMatrix/Vector).
- La letra de los números altos del reloj es [Inter](https://github.com/rsms/inter), con licencia [OFL](modulos/reloj-iphone/Inter-licencia-OFL.txt).
- El fondo del búho, la portada del disco y los iconos de las capturas son de sus autores.

Proyecto personal, sin relación con Xiaomi, xiaomi.eu ni Apple.

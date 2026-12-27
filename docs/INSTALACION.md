# Instalar NyHaanOS

Solo para el **Redmi K50 Gaming / POCO F4 GT (`ingres`)** con el **bootloader desbloqueado**.

- ¿Ya tienes xiaomi.eu OS2.0.8.0 con KernelSU Next, NeoZygisk y Vector? Ve directo al [paso 5](#5-módulos-de-nyhaanos).
- ¿Empiezas desde cero? Sigue todos los pasos. **Se borra todo el teléfono**: fotos, chats y apps.

> [!CAUTION]
> No uses nunca `flash_all_lock.bat` ni bloquees el bootloader con esta ROM: el teléfono dejaría de encender.

## 1. Descargar

Pon todo en una carpeta corta, por ejemplo `C:\ROM`:

| Archivo | De dónde |
|---|---|
| `xiaomi.eu_INGRES_OS2.0.8.0.ULJCNXM_14.zip` | [xiaomi.eu](https://xiaomi.eu) |
| Firmware chino de fastboot para `ingres` (`.tgz`) | Xiaomi |
| KernelSU Next | [KernelSU-Next](https://github.com/KernelSU-Next/KernelSU-Next/releases) |
| NeoZygisk | [NeoZygisk](https://github.com/JingMatrix/NeoZygisk/releases) |
| Vector | [Vector](https://github.com/JingMatrix/Vector/releases) |
| Los módulos de NyHaanOS | [Última versión](https://github.com/NyHaan/NyHaanOS/releases/latest) |
| La carpeta [`rom`](../rom) de este repo | Botón **Code > Download ZIP** |

Las sumas SHA-256 de la ROM y del firmware con los que se probó están en [`rom/SUMAS.txt`](../rom/SUMAS.txt). Para ver la de un archivo: `Get-FileHash archivo`.

Descomprime el firmware chino (con 7-Zip, dos veces) y la ROM de xiaomi.eu en una carpeta `xiaomi_eu`.

## 2. Firmware chino

1. Apaga el teléfono y enciéndelo con **bajar volumen + encendido** hasta ver FASTBOOT. Conéctalo por cable.
2. En la carpeta del firmware chino ejecuta **`flash_all.bat`**.
3. Cuando termine, vuelve a entrar en FASTBOOT.

## 3. xiaomi.eu

El instalador normal de xiaomi.eu no arrancó en este teléfono después del firmware chino. `flash_sys_only.bat` instala solo el sistema y envía antes las listas CRC que pide el bootloader.

1. Copia `flash_sys_only.bat` dentro de `xiaomi_eu`, y `crclist_sys.txt` y `sparsecrclist.txt` dentro de `xiaomi_eu\images`.
2. Ejecuta `flash_sys_only.bat`. El primer arranque tarda varios minutos.

> [!NOTE]
> Las listas CRC valen solo para esa versión exacta de la ROM.

## 4. Root

1. Parchea con KernelSU Next el `boot.img` de `xiaomi_eu\images` y copia el resultado al PC como `boot_parcheado.img`.
2. El bootloader rechaza un `boot` que no esté en su lista. Genera la tuya con [Python 3](https://www.python.org):
   ```bat
   python rom\crc_boot.py boot_parcheado.img
   ```
3. En FASTBOOT:
   ```bat
   fastboot flash crclist crclist_boot.txt
   fastboot flash boot_ab boot_parcheado.img
   fastboot reboot
   ```
4. Instala la app de KernelSU Next. En su apartado **Módulos** instala NeoZygisk y Vector, y reinicia.

### Opcional: Play Store e integridad

| Módulo | Para qué |
|---|---|
| [XiaomiPlayStoreFix](https://github.com/leapdragon/XiaomiPlayStoreFix) | Play Store se cierra sola en esta ROM; esto lo arregla |
| [Play Integrity Fork](https://github.com/osm0sis/PlayIntegrityFork) | Integridad de Google Play |
| [Tricky Store](https://github.com/5ec1cff/TrickyStore) | Certificación con el chip seguro del propio teléfono. Lo necesita `integridad-auto` |

## 5. Módulos de NyHaanOS

### Apps y complementos (`.apk`)

Instala los que quieras. Los de Vector se activan además en Vector, marcando estas apps:

| APK | Activar en Vector para |
|---|---|
| `NyHaanOS.apk` | Ajustes, Interfaz del sistema y Reloj |
| `RelojIphone.apk` | Interfaz del sistema |
| `PortadaMusica.apk` | Interfaz del sistema |
| `QrWifi.apk` | Ajustes |
| `RedApps.apk` | Pinterest y X |
| `ArregloApilado.apk` | Pantalla de inicio (`com.miui.home`). Solo junto con `launcher_apilado` |
| `MisWidgets.apk` | No usa Vector: es una app normal |
| `Actualizador.apk` | No usa Vector. Solo junto con `waenhancer_aviso` |

### Módulos de KernelSU (`.zip`)

Instálalos desde KernelSU Next > **Módulos**:

| Zip | Antes de instalarlo |
|---|---|
| `nyhaan_encendido.zip` | Nada |
| `integridad_auto.zip` | Necesita Tricky Store |
| `waenhancer_aviso.zip` | Necesita WaEnhancer y `Actualizador.apk` |
| `launcher_apilado.zip` | Hay que añadir el APK de Xiaomi: [cómo hacerlo](../modulos/launcher-apilado) |

Los sonidos se preparan con tus propios audios: [`sonidos-ios`](../modulos/sonidos-ios).

### Ajustes y reinicio

1. Opcional: [`rom/ajustes.sh`](../rom/ajustes.sh) deja el teléfono como el de las capturas. **Léelo antes**: también cambia el DNS, la hora a 12 h y las animaciones. Desde Git Bash o Linux:
   ```sh
   adb shell "su -c sh" < rom/ajustes.sh
   ```
2. Reinicia. Si sale el casete al encender, ya está.

## Si algo falla

- **La interfaz se reinicia sin parar:** desactiva en Vector el último módulo que activaste.
- **No arranca:** justo después de la primera pantalla, pulsa y suelta **bajar volumen** más de tres veces seguidas (sin mantenerlo). Así entras en el [modo seguro de KernelSU](https://kernelsu.org/guide/rescue-from-bootloop.html), que desactiva los módulos.
- Cada módulo explica en su carpeta cómo apagarlo.

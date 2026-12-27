#!/system/bin/sh
# Al quitar el modulo: borrar la cache para que Android vuelva a leer el launcher original
rm -f /data/system/package_cache/*/MiuiHome-* 2>/dev/null

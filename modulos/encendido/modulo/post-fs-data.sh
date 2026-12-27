#!/system/bin/sh
# Pone la animacion de encendido encima de la original (sin tocar /product)
D=${0%/*}; T=/product/media/bootanimation.zip
[ -f "$D/encendido.zip" ] && [ -f "$T" ] || exit 0
chown 0:0 "$D/encendido.zip"; chmod 644 "$D/encendido.zip"; chcon u:object_r:system_file:s0 "$D/encendido.zip"
mount --bind "$D/encendido.zip" "$T"; echo "$(date) rc=$?" > "$D/ultimo_montaje.log"

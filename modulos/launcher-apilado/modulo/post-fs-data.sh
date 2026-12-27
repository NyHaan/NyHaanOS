#!/system/bin/sh
# Monta el launcher oficial 6.01.03 encima del original (sin tocar /product)
MODDIR=${0%/*}
NEW=$MODDIR/system/product/priv-app/MiuiHome/MiuiHome.apk
[ -f "$NEW" ] || exit 0
# Android guarda en cache la info del launcher; se borra para que lea siempre el APK real
rm -f /data/system/package_cache/*/MiuiHome-* 2>/dev/null
mount --bind "$NEW" /product/priv-app/MiuiHome/MiuiHome.apk
echo "$(date) bind rc=$?" > $MODDIR/ultimo_montaje.log

#!/system/bin/sh
# Monta cada sonido de la carpeta ui encima del original de MIUI (sin tocar /product)
MODDIR=${0%/*}
DST=/product/media/audio/ui
LOG=$MODDIR/ultimo_montaje.log
echo "$(date) post-fs-data" > $LOG
for f in $MODDIR/ui/*.ogg; do
  n=${f##*/}
  [ -f "$DST/$n" ] || continue
  mount --bind "$f" "$DST/$n"
  echo "  $n rc=$?" >> $LOG
done

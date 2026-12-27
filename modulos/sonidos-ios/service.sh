#!/system/bin/sh
# Asegura que zygote y system_server (que reproduce los sonidos del sistema) ven los sonidos nuevos
MODDIR=${0%/*}
BB=/data/adb/ksu/bin/busybox
DST=/product/media/audio/ui
LOG=$MODDIR/ultimo_montaje.log
arreglar() {
  for P in $(pidof zygote64) $(pidof zygote) $(pidof system_server); do
    grep -q "$DST/KeypressStandard.ogg" /proc/$P/mountinfo && continue
    for f in $MODDIR/ui/*.ogg; do
      n=${f##*/}
      [ -f "$DST/$n" ] && $BB nsenter -t $P -m mount --bind "$f" "$DST/$n"
    done
    echo "$(date) arreglado pid $P ($(cat /proc/$P/comm))" >> $LOG
  done
}
i=0; while [ -z "$(pidof zygote64)" ] && [ $i -lt 60 ]; do sleep 1; i=$((i+1)); done
arreglar
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 2; done
arreglar
# SystemUI (sonido de bloqueo/desbloqueo) a veces arranca sin los montajes:
# se reinicia una vez para que nazca desde zygote, que ya los tiene
sleep 10
for intento in 1 2 3; do
  S=$(pidof com.android.systemui)
  [ -z "$S" ] && { sleep 5; continue; }
  grep -q "$DST/KeypressStandard.ogg" /proc/$S/mountinfo && break
  echo "$(date) systemui $S sin sonidos, reiniciando" >> $LOG
  kill $S
  sleep 10
done

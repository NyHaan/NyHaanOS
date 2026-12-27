#!/system/bin/sh
# Mantiene la configuracion de integridad que hace funcionar Claude/Play (2026-12-14).
# - target.txt de Tricky Store con modo "?" (TEE propio) para Play, GMS y Claude.
# - Si alguien vuelve a poner un keybox.xml, NO lo borra: solo lo anota en el registro.
T=/data/adb/tricky_store
L=/data/adb/modules/integridad_auto/registro.log
log(){ echo "$(date '+%Y-%m-%d %H:%M') $1" >> $L; }
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 5; done
sleep 30
while true; do
  cambio=0
  for p in com.android.vending com.google.android.gms com.anthropic.claude; do
    if ! grep -qx "$p?" $T/target.txt; then
      if grep -qE "^$p[!?]?$" $T/target.txt; then
        sed -i -E "s/^$p[!?]?$/$p?/" $T/target.txt
      else
        echo "$p?" >> $T/target.txt
      fi
      cambio=1; log "corregido $p en target.txt"
    fi
  done
  [ -f $T/keybox.xml ] && log "AVISO: hay un keybox.xml activo (puede estar revocado)"
  if [ $cambio = 1 ]; then
    killall com.google.android.gms.unstable 2>/dev/null
    am force-stop com.android.vending
  fi
  [ $(wc -l < $L 2>/dev/null || echo 0) -gt 200 ] && tail -100 $L > $L.tmp && mv $L.tmp $L
  sleep 21600
done
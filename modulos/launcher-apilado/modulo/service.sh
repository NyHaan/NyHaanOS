#!/system/bin/sh
# Asegura que zygote (y por tanto el launcher) ve el launcher nuevo
MODDIR=${0%/*}
BB=/data/adb/ksu/bin/busybox
NEW=$MODDIR/system/product/priv-app/MiuiHome/MiuiHome.apk
TGT=/product/priv-app/MiuiHome/MiuiHome.apk
[ -f "$NEW" ] || exit 0
fix() {
  for Z in $(pidof zygote64) $(pidof zygote); do
    grep -q "MiuiHome.apk" /proc/$Z/mountinfo || { $BB nsenter -t $Z -m mount --bind "$NEW" "$TGT" && echo "$(date) fix zygote $Z" >> $MODDIR/ultimo_montaje.log && FIXED=1; }
  done
}
i=0; while [ -z "$(pidof zygote64)" ] && [ $i -lt 60 ]; do sleep 1; i=$((i+1)); done
FIXED=0; fix
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 2; done
fix
if [ "$FIXED" = "1" ]; then
  settings put global sys.rescueparty.home.level 0
  settings delete global is_safe_mode
  am force-stop com.miui.home
fi
[ -f "$MODDIR/.aplicado" ] || { settings put global task_stack_view_layout_style 2; touch "$MODDIR/.aplicado"; }

# El launcher 6.01 manda tipos de animacion que Android 14 no conoce y su medidor de fluidez lo cierra
# (ArrayIndexOutOfBounds en InteractionJankMonitor). Se apaga el medidor. El sistema lo vuelve a encender
# poco despues de arrancar: se revisa cada minuto durante la primera media hora y luego cada 30 minutos.
n=0
while true; do
  if [ "$(device_config get interaction_jank_monitor enabled)" != "false" ]; then
    device_config put interaction_jank_monitor enabled false
    echo "$(date) medidor de fluidez apagado, queda en $(device_config get interaction_jank_monitor enabled)" >> $MODDIR/medidor.log
    tail -50 $MODDIR/medidor.log > $MODDIR/medidor.tmp && mv $MODDIR/medidor.tmp $MODDIR/medidor.log
  fi
  if [ $n -lt 30 ]; then n=$((n+1)); sleep 60; else sleep 1800; fi
done

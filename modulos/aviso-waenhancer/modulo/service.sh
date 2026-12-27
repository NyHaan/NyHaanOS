#!/system/bin/sh
# Aviso de actualizaciones de WaEnhancer (2026-12-14).
# Una vez al dia consulta el GitHub oficial. Si hay version nueva: la descarga a Descargas,
# borra las APK viejas de WaEnhancer y muestra una notificacion. SOLO instala cuando
# el usuario toca la notificacion (la app com.esteban.actualizador deja la orden).
# Android solo acepta la actualizacion si esta firmada con la misma clave que la instalada.
M=/data/adb/modules/waenhancer_aviso
L=$M/registro.log
PKG=com.wmods.wppenhacer
APP=com.esteban.actualizador
RCV=$APP/.Receptor
API=https://api.github.com/repos/Dev4Mod/WaEnhancer/releases/latest
DL=/sdcard/Download
ORDEN=/data/data/$APP/files/instalar
log(){ echo "$(date '+%Y-%m-%d %H:%M') $1" >> $L; }
version_instalada(){ dumpsys package $PKG | grep -m1 versionName | sed -E 's/.*versionName=([0-9.]+) \(([0-9A-Fa-f]+)\).*/\1.\2/' | tr 'a-f' 'A-F'; }
avisar(){ am broadcast -n $RCV -a com.esteban.actualizador.$1 --es "$2" "$3" >/dev/null 2>&1; }

until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 5; done
sleep 120
ultima_consulta=0
lista=""   # APK descargada pendiente de instalar
while true; do
  ahora=$(date +%s)
  if [ $((ahora - ultima_consulta)) -ge 86400 ]; then
    ultima_consulta=$ahora
    inst=$(version_instalada)
    url=$(curl -fsSL --max-time 60 -H 'User-Agent: waenhancer-aviso' $API 2>/dev/null | grep -oE '"browser_download_url": *"[^"]*/WaEnhancer-[0-9][^"]*\.apk"' | head -1 | sed -E 's/.*"(https[^"]+)"/\1/')
    if [ -z "$url" ]; then
      log "no se pudo consultar GitHub"
    else
      nombre=$(basename "$url")
      nueva=$(echo "$nombre" | sed -E 's/^WaEnhancer-(.*)\.apk$/\1/' | tr 'a-f' 'A-F')
      if [ -n "$inst" ] && [ "$nueva" != "$inst" ] && [ ! -s "$DL/$nombre" ]; then
        log "nueva version $nueva (instalada $inst), descargando"
        if curl -fsSL --max-time 300 -o "$DL/$nombre.part" "$url" && [ -s "$DL/$nombre.part" ]; then
          mv "$DL/$nombre.part" "$DL/$nombre"
          for f in $DL/WaEnhancer-*.apk; do [ "$f" != "$DL/$nombre" ] && rm -f "$f" && log "borrada APK vieja $(basename $f)"; done
          lista="$DL/$nombre"
          rm -f $ORDEN
          avisar NUEVA v "$(echo $nueva | sed -E 's/\.[0-9A-F]+$//')"
          log "notificacion mostrada"
        else
          rm -f "$DL/$nombre.part"; log "fallo la descarga"
        fi
      elif [ -n "$inst" ] && [ "$nueva" != "$inst" ] && [ -s "$DL/$nombre" ]; then
        lista="$DL/$nombre"
      fi
    fi
  fi
  if [ -n "$lista" ] && [ -f $ORDEN ]; then
    rm -f $ORDEN
    # system_server no puede leer /sdcard directamente: copiar a /data/local/tmp
    cp "$lista" /data/local/tmp/wae_inst.apk && chmod 644 /data/local/tmp/wae_inst.apk
    r=$(pm install -r /data/local/tmp/wae_inst.apk 2>&1)
    rm -f /data/local/tmp/wae_inst.apk
    log "instalacion pedida por el usuario: $r"
    case "$r" in
      *Success*)
        rm -f "$lista"; lista=""
        for k in $(dumpsys notification --noredact 2>/dev/null | grep -oE "key=0\|android\|[0-9-]+\|$PKG\|1000" | sed 's/key=//' | sort -u); do
          cmd notification snooze --for 315360000000 "$k" >/dev/null 2>&1
        done
        am force-stop com.whatsapp
        avisar HECHO m "WaEnhancer actualizado a $(dumpsys package $PKG | grep -m1 versionName | sed -E 's/.*=([0-9.]+).*/\1/')"
        ;;
      *)
        avisar HECHO m "No se pudo instalar WaEnhancer (ver registro)"
        ;;
    esac
  fi
  [ $(wc -l < $L 2>/dev/null || echo 0) -gt 300 ] && tail -150 $L > $L.tmp && mv $L.tmp $L
  sleep 15
done

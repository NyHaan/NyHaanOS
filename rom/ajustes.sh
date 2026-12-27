#!/system/bin/sh
# Ajustes del telefono de las capturas. Leelo antes de usarlo: tambien cambia DNS, hora y animaciones.
# Uso:  adb shell "su -c sh" < ajustes.sh   (con los modulos ya instalados; despues, reiniciar)
settings put global window_animation_scale 0.5
settings put global transition_animation_scale 0.5
settings put global animator_duration_scale 0.5
settings put global wifi_scan_always_enabled 0
settings put global mobile_data_always_on 0
settings put global private_dns_mode hostname
settings put global private_dns_specifier dns.adguard.com
settings put global task_stack_view_layout_style 2   # Recientes apilado
settings put system time_12_24 12
settings put system sound_effects_enabled 0
settings put secure nyhaan_isla 1                    # isla encendida
settings put secure nyhaan_carga 1                   # 1 corazon, 2 rosa, 0 Xiaomi
settings put secure nyhaan_luz 50                    # intensidad de la linterna
settings put secure reloj_iphone_alto 0              # 0 hora normal, 1 numeros altos
# reloj_iphone_fondo es el id del fondo de bloqueo con el buho: cambia al volver a ponerlo (aqui era 48)
settings put secure reloj_iphone_fondo 48
settings put secure constant_lockscreen_info '{"clockInfo":{"blendColor":0,"classicLine1":0,"classicLine2":71,"classicLine3":100,"classicLine4":0,"classicLine5":0,"classicSignature":"","clockEffect":1,"enableDiffusion":false,"extraFlag":0,"isAutoPrimaryColor":true,"isAutoSecondaryColor":false,"isDarkClockArea":false,"isDiffHourMinuteColor":false,"primaryColor":0,"primaryColorValueInfo":{"hueValue":0,"lightnessValue":0,"saturationValue":0},"primaryFontColorPanelId":0,"secondaryBlendColor":0,"secondaryColor":0,"secondaryColorValueInfo":{"hueValue":0,"lightnessValue":0,"saturationValue":0},"secondaryFontColorPanelId":0,"style":23,"templateId":"classic_plus","disableContainerPassBlur":false,"infoAreaColor":0,"unablePresetData":false},"hideFlag":0,"lastUpdate":"com.miui.aod:keyguardeditor","randomColorType":0,"version":2,"wallpaperInfo":{"enableBlur":false,"enableBlurHome":false,"enableDoodle":0,"galleryContent":"","isDepthVideo":false,"isNeedDark":true,"isSupportLoop":true,"magicType":0,"magicTypeHome":0,"originResourcePath":"/data/user_de/0/com.miui.aod/files/templates/current/wallpaper","resourceType":"image","source":"/data/user_de/0/com.miui.aod/files/templates/current/wallpaper","supportSubject":true}}'
# Galeria sin restricciones, para que las fotos nuevas salgan al momento
cmd appops set com.miui.gallery RUN_ANY_IN_BACKGROUND allow
cmd appops set com.miui.gallery 10008 allow          # 10008 = inicio automatico de MIUI
content update --uri content://com.miui.powerkeeper.configure/userTable --bind bgControl:s:noRestrict --where "pkgName='com.miui.gallery' and userId=0"

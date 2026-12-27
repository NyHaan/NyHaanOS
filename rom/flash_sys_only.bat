@echo off
cd /d %~dp0
set fastboot=bin\windows\fastboot.exe
%fastboot% getvar product 2>&1 | findstr /r /c:"^product: *ingres" || (echo WRONG DEVICE & exit /B 1)
%fastboot% flash crclist images\crclist_sys.txt || exit /B 1
%fastboot% flash sparsecrclist images\sparsecrclist.txt || exit /B 1
%fastboot% set_active a
%fastboot% flash boot_ab images\boot.img || exit /B 1
%fastboot% flash vendor_boot_ab images\vendor_boot.img || exit /B 1
%fastboot% flash dtbo_ab images\dtbo.img || exit /B 1
%fastboot% flash vbmeta_ab images\vbmeta.img || exit /B 1
%fastboot% flash vbmeta_system_ab images\vbmeta_system.img || exit /B 1
%fastboot% flash cust images\cust.img || exit /B 1
%fastboot% flash super images\super.img.0 || exit /B 1
%fastboot% flash super images\super.img.1 || exit /B 1
%fastboot% flash super images\super.img.2 || exit /B 1
%fastboot% flash super images\super.img.3 || exit /B 1
%fastboot% flash super images\super.img.4 || exit /B 1
%fastboot% flash super images\super.img.5 || exit /B 1
%fastboot% flash super images\super.img.6 || exit /B 1
%fastboot% flash super images\super.img.7 || exit /B 1
%fastboot% flash super images\super.img.8 || exit /B 1
%fastboot% erase metadata || exit /B 1
%fastboot% erase userdata || exit /B 1
%fastboot% erase misc
%fastboot% reboot

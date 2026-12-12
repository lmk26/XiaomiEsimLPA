#!/system/bin/sh
if [ "$(getprop ro.product.device)" != alioth ] ||
   [ "$(getprop ro.miui.ui.version.name)" != V140 ] ||
   [ "$(getprop ro.build.version.sdk)" != 33 ]; then
    abort "Requires Redmi K40 MIUI 14 Android 13"
fi
ui_print "- Enable Zygisk and configure eSIM Remote after reboot"

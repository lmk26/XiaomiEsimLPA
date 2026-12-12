#!/system/bin/sh
# Leave other devices on the original system overlay only.
if [ "$(getprop ro.product.device)" != alioth ] ||
   [ "$(getprop ro.miui.ui.version.name)" != V140 ] ||
   [ "$(getprop ro.build.version.sdk)" != 33 ]; then
    rm -f "$MODPATH/zygisk/arm64-v8a.so"
    rmdir "$MODPATH/zygisk" 2>/dev/null
else
    ui_print "- K40: enable Zygisk for management and title fixes"
fi

#!/system/bin/sh

marker=/data/adb/XiaomiEsimLPA-alioth.state
[ -f "$marker" ] || exit 0
key=is_enable_esim_for_user
if [ "$(settings --user 0 get secure "$key")" = 1 ]; then
    case "$(cat "$marker")" in
        null) settings --user 0 delete secure "$key" ;;
        -1) settings --user 0 put secure "$key" -1 ;;
    esac
fi
rm -f "$marker"

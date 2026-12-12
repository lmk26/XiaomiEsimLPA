#!/system/bin/sh

# MIUI 14 on alioth tries to switch a built-in eSIM via GPIO. A removable
# eUICC is already powered, so only initialize the management UI preference.
[ "$(getprop ro.product.device)" = alioth ] || exit 0
[ "$(getprop ro.miui.ui.version.name)" = V140 ] || exit 0
[ "$(getprop ro.build.version.sdk)" = 33 ] || exit 0

slot_two_type() {
    dumpsys activity service com.android.phone/.TelephonyDebugService |
        awk '
            $1 == "UiccSlot:" { slot++ }
            slot == 2 && $1 == "mIsEuicc=true" { euicc = 1 }
            slot == 2 && $1 == "mIsEuicc=false" { physical = 1 }
            slot == 2 && $1 == "mIsRemovable=true" { removable = 1 }
            slot == 2 && $1 == "mCardState=CARDSTATE_PRESENT" { present = 1 }
            END {
                if (removable && present && euicc) print "euicc"
                if (removable && present && physical) print "sim"
            }
        '
}

key=is_enable_esim_for_user
marker=/data/adb/XiaomiEsimLPA-alioth.state
attempt=0
while [ "$attempt" -lt 60 ]; do
    attempt=$((attempt + 1))
    if [ "$(getprop sys.boot_completed)" = 1 ]; then
        case "$(settings --user 0 get secure "$key")" in
            0) exit 0 ;;
            1) [ -f "$marker" ] || exit 0 ;;
        esac
        type=$(slot_two_type)
        if [ "$type" = sim ]; then
            # Wait for SIM records before treating a booting eUICC as a SIM.
            case "$(getprop gsm.sim.state | cut -d, -f2)" in
                LOADED|PIN_REQUIRED|PUK_REQUIRED)
                    . "${0%/*}/uninstall.sh"
                    exit 0
                    ;;
            esac
        elif [ "$type" = euicc ]; then
            previous=$(settings --user 0 get secure "$key")
            case "$previous" in
                null|-1)
                    echo "$previous" > "$marker" || exit 1
                    settings --user 0 put secure "$key" 1
                    exit $?
                    ;;
            esac
            exit 0
        fi
    fi
    sleep 2
done

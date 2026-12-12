package local.esim;

import android.content.Context;
import android.os.SystemClock;
import android.provider.Settings;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;
import android.telephony.UiccCardInfo;
import android.telephony.UiccPortInfo;

import java.util.List;

final class SlotTwo {
    private static final int SLOT = 1;
    private final int cardId;
    private final int subId;
    final boolean enabled;
    final boolean active;

    private SlotTwo(int card, int sub, boolean enabled, boolean active) {
        this.cardId = card;
        this.subId = sub;
        this.enabled = enabled;
        this.active = active;
    }

    // Disabled records lose their SIM slot index. Match the current port's ICCID
    // in memory only. Card ID alone also matches every inactive profile.
    static SlotTwo read(Context context) throws Exception {
        TelephonyManager phone = context.getSystemService(TelephonyManager.class);
        SubscriptionManager subscriptions = context.getSystemService(SubscriptionManager.class);
        for (UiccCardInfo card : phone.getUiccCardsInfo()) {
            if (card.getPhysicalSlotIndex() != SLOT || !card.isRemovable() || !card.isEuicc()
                    || card.getCardId() < 0) continue;
            for (UiccPortInfo port : card.getPorts()) {
                if (port.getLogicalSlotIndex() != SLOT) continue;
                String iccid = port.getIccId();
                if (iccid == null || iccid.isEmpty()) return null;
                List<SubscriptionInfo> records = subscriptions.getAllSubscriptionInfoList();
                for (SubscriptionInfo info : records) {
                    if (info.getCardId() != card.getCardId() || !iccid.equals(info.getIccId())) continue;
                    if (info.getSimSlotIndex() >= 0 && info.getSimSlotIndex() != SLOT) return null;
                    boolean enabled = (Boolean) SubscriptionInfo.class
                            .getMethod("areUiccApplicationsEnabled").invoke(info);
                    return new SlotTwo(card.getCardId(), info.getSubscriptionId(), enabled,
                            info.getSimSlotIndex() == SLOT);
                }
            }
        }
        return null;
    }

    private boolean matches(SlotTwo other) {
        return other != null && other.cardId == cardId && other.subId == subId;
    }

    boolean settled() { return enabled == active; }

    private void request(Context context, boolean on) throws Exception {
        SubscriptionManager subscriptions = context.getSystemService(SubscriptionManager.class);
        SubscriptionManager.class.getMethod("setUiccApplicationsEnabled", int.class, boolean.class)
                .invoke(subscriptions, subId, on);
    }

    boolean switchService(Context context) throws Exception {
        SlotTwo current = read(context);
        if (!matches(current) || current.enabled != enabled || !current.settled()
                || context.getSystemService(TelephonyManager.class).getCallState() != TelephonyManager.CALL_STATE_IDLE
                || Settings.Global.getInt(context.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0) {
            return false;
        }
        request(context, !enabled);
        // Wait for the modem to detach/reattach, not just the subscription DB update.
        for (int i = 0; i < 48; i++) {
            SystemClock.sleep(250);
            SlotTwo result = read(context);
            if (matches(result) && result.enabled != enabled && result.settled()) return true;
        }
        SlotTwo result = read(context);
        if (matches(result) && result.enabled != enabled && !result.settled()) request(context, enabled);
        return false;
    }
}

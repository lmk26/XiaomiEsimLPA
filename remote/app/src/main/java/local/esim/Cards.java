package local.esim;

import android.app.PendingIntent;
import android.content.*;
import android.net.*;
import android.provider.Settings;
import android.telephony.*;
import android.telephony.euicc.EuiccManager;
import java.util.*;
import java.util.concurrent.*;

final class Cards {
    final SlotTwo slot;
    final Map<Integer, String> names = new LinkedHashMap<>();

    Cards(Context c) throws Exception {
        slot = SlotTwo.read(c);
        if (slot == null || !slot.settled()) throw new IllegalStateException();
        for (SubscriptionInfo info : c.getSystemService(SubscriptionManager.class).getAllSubscriptionInfoList()) {
            if (info.getCardId() != slot.cardId) continue;
            int id = info.getSubscriptionId();
            if (id != slot.subId && (!info.isEmbedded() || info.getSimSlotIndex() >= 0)) continue;
            CharSequence display = info.getDisplayName();
            CharSequence carrier = info.getCarrierName();
            String name = Titles.telegram(display == null ? "" : display.toString(), info.getNumber(),
                    carrier == null ? "" : carrier.toString());
            names.put(id, "#" + id + " " + name);
        }
        if (!names.containsKey(slot.subId)) throw new IllegalStateException();
    }

    private static boolean independentNetwork(Context c) {
        ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
        NetworkCapabilities net = cm.getNetworkCapabilities(cm.getActiveNetwork());
        if (net == null || !net.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return false;
        boolean cellular = net.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);
        if (!cellular) return net.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        int data = SubscriptionManager.getActiveDataSubscriptionId();
        SubscriptionInfo first = c.getSystemService(SubscriptionManager.class)
                .getActiveSubscriptionInfoForSimSlotIndex(0);
        return first != null && first.getSubscriptionId() == data &&
                data == SubscriptionManager.getDefaultDataSubscriptionId();
    }

    String apply(Context c, int id) throws Exception {
        Cards now = new Cards(c);
        if (now.slot.cardId != slot.cardId || now.slot.subId != slot.subId ||
                now.slot.enabled != slot.enabled || !names.containsKey(id) ||
                !names.get(id).equals(now.names.get(id))) return "卡状态已变化，请刷新。";
        if (!independentNetwork(c)) return "请先让手机通过 Wi-Fi 或卡槽 1 联网。";
        if (c.getSystemService(TelephonyManager.class).getCallState() != TelephonyManager.CALL_STATE_IDLE ||
                Settings.Global.getInt(c.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0)
            return "通话中或飞行模式下无法操作。";
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
        if (id == slot.subId)
            return slot.switchService(c) ? (slot.enabled ? "已停用卡槽 2。" : "已启用卡槽 2。") :
                    "未确认启停成功，请刷新状态。";
        if (!slot.enabled) return "请先启用卡槽 2。";
        EuiccManager manager = c.getSystemService(EuiccManager.class).createForCardId(slot.cardId);
        if (!manager.isEnabled()) return "系统 eSIM 管理不可用。";
        String key = UUID.randomUUID().toString();
        BlockingQueue<Integer> queue = new ArrayBlockingQueue<>(1);
        PendingIntent callback = PendingIntent.getBroadcast(c, 0, new Intent(c, Result.class).setAction(key),
                PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_IMMUTABLE);
        Result.pending.put(key, queue);
        try {
            manager.switchToSubscription(id, callback);
            Integer code = queue.poll(40, TimeUnit.SECONDS);
            if (code == null) return "切换回调超时，请刷新后核对。";
            if (code == EuiccManager.EMBEDDED_SUBSCRIPTION_RESULT_RESOLVABLE_ERROR)
                return "系统要求本机确认，请在手机上操作。";
            if (code != EuiccManager.EMBEDDED_SUBSCRIPTION_RESULT_OK) return "系统切换失败，请检查小米 LPA。";
            for (int i = 0; i < 48; i++) {
                SlotTwo current = SlotTwo.read(c);
                if (current != null && current.cardId == slot.cardId && current.subId == id &&
                        current.enabled && current.active) return "已切换到 " + names.get(id);
                Thread.sleep(250);
            }
            return "尚未检测到目标卡启用，请稍后刷新。";
        } finally {
            Result.pending.remove(key);
            callback.cancel();
        }
    }

    public static final class Result extends BroadcastReceiver {
        static final Map<String, BlockingQueue<Integer>> pending = new ConcurrentHashMap<>();
        @Override public void onReceive(Context c, Intent i) {
            BlockingQueue<Integer> queue = pending.get(i.getAction());
            if (queue != null) queue.offer(getResultCode());
        }
    }
}

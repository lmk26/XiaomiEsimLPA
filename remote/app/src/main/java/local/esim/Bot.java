package local.esim;

import android.app.*;
import android.content.*;
import android.os.*;
import org.json.*;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;

public final class Bot extends Service {
    private static final String CHANNEL = "remote";
    private final Gate gate = new Gate();
    private Thread worker;
    private volatile HttpsURLConnection connection;
    private String token;
    private long owner;
    private Cards menu;

    public static final class Boot extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            if ((Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) ||
                    Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) &&
                    c.getSharedPreferences("bot", MODE_PRIVATE).contains("token"))
                c.startForegroundService(new Intent(c, Bot.class));
        }
    }

    @Override public IBinder onBind(Intent i) { return null; }

    private Notification notification(String state) {
        return new Notification.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle("eSIM 远程管理").setContentText(state).setOngoing(true)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Setup.class),
                        PendingIntent.FLAG_IMMUTABLE)).build();
    }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        if (worker != null) return START_STICKY;
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "机器人状态", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, notification("正在连接 Telegram"));
        SharedPreferences prefs = getSharedPreferences("bot", MODE_PRIVATE);
        token = prefs.getString("token", null);
        if (token == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        owner = Long.parseLong(prefs.getString("owner", "0"));
        worker = new Thread(this::poll, "Telegram");
        worker.start();
        return START_STICKY;
    }

    @Override public void onDestroy() {
        if (worker != null) worker.interrupt();
        HttpsURLConnection active = connection;
        if (active != null) new Thread(active::disconnect).start();
        super.onDestroy();
    }

    private Object api(String method, JSONObject body) throws Exception {
        HttpsURLConnection conn = (HttpsURLConnection)
                new URL("https://api.telegram.org/bot" + token + "/" + method).openConnection();
        connection = conn;
        try {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(40000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            try (OutputStream out = conn.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (conn.getResponseCode() != 200) throw new IOException();
            try (InputStream in = conn.getInputStream()) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) != -1;) bytes.write(buf, 0, n);
                JSONObject response = new JSONObject(bytes.toString("UTF-8"));
                if (!response.getBoolean("ok")) throw new IOException();
                return response.get("result");
            }
        } finally {
            connection = null;
            conn.disconnect();
        }
    }

    private void poll() {
        long offset = 0;
        boolean online = false;
        NotificationManager notifications = getSystemService(NotificationManager.class);
        while (!Thread.currentThread().isInterrupted()) {
            try {
                JSONArray updates = (JSONArray) api("getUpdates", new JSONObject()
                        .put("offset", offset).put("timeout", online ? 25 : 0).put("limit", 10)
                        .put("allowed_updates", new JSONArray().put("message").put("callback_query")));
                if (!online) notifications.notify(1, notification("已连接 · 私聊发送 /start"));
                online = true;
                for (int i = 0; i < updates.length(); i++) {
                    JSONObject update = updates.getJSONObject(i);
                    offset = update.getLong("update_id") + 1;
                    handle(update);
                }
            } catch (InterruptedException stopped) {
                return;
            } catch (Exception failure) {
                if (Thread.currentThread().isInterrupted()) return;
                online = false;
                notifications.notify(1, notification("连接失败，正在重试 · 检查网络、Token 和机器人占用"));
                SystemClock.sleep(10000);
            }
        }
    }

    private void send(long messageId, Menu page) throws Exception {
        JSONArray rows = new JSONArray();
        for (String data : page.buttons.keySet()) {
            rows.put(new JSONArray().put(new JSONObject().put("text", page.buttons.get(data))
                    .put("callback_data", data)));
        }
        JSONObject body = new JSONObject().put("chat_id", owner).put("text", page.text)
                .put("reply_markup", new JSONObject().put("inline_keyboard", rows));
        if (messageId > 0) body.put("message_id", messageId);
        api(messageId > 0 ? "editMessageText" : "sendMessage", body);
    }

    private void show(long messageId, String page) throws Exception {
        gate.reset(SystemClock.elapsedRealtime(), -1);
        menu = null;
        try {
            menu = new Cards(this);
        } catch (Exception | LinkageError failure) {
            Menu error = new Menu("无法读取卡槽 2，请检查外置 eSIM、系统权限及卡状态。");
            error.buttons.put("refresh", "刷新");
            send(messageId, error);
            return;
        }
        SlotTwo slot = menu.slot;
        send(messageId, Menu.render(page, slot.enabled, slot.subId, menu.names, gate));
    }

    private void handle(JSONObject update) throws Exception {
        JSONObject cb = update.optJSONObject("callback_query");
        JSONObject message = (cb == null ? update : cb).optJSONObject("message");
        if (message == null) return;
        JSONObject chat = message.optJSONObject("chat");
        JSONObject sender = (cb == null ? message : cb).optJSONObject("from");
        if (chat == null || sender == null || !Gate.authorized(owner, chat.optString("type"),
                chat.optLong("id"), sender.optLong("id"))) return;
        if (cb == null) {
            String text = message.optString("text");
            if ("/start".equals(text) || "/status".equals(text)) show(0, "refresh");
            return;
        }
        String data = cb.optString("data");
        JSONObject answer = new JSONObject().put("callback_query_id", cb.getString("id"));
        long messageId = message.getLong("message_id");
        if ("refresh".equals(data) || "switch".equals(data) || "list".equals(data)) {
            api("answerCallbackQuery", answer);
            show(messageId, data);
            return;
        }
        int id;
        try {
            id = Integer.parseInt(data.substring(data.lastIndexOf('/') + 1));
        } catch (NumberFormatException invalid) {
            return;
        }
        if (menu == null || !menu.names.containsKey(id) || !gate.consume(SystemClock.elapsedRealtime(), data, id)) {
            api("answerCallbackQuery", answer.put("text", "按钮已失效，已返回首页"));
            show(messageId, "refresh");
            return;
        }
        api("answerCallbackQuery", answer);
        if (!gate.confirming()) {
            String action = id != menu.slot.subId ? "切换到" : menu.slot.enabled ? "停用" : "启用";
            gate.reset(SystemClock.elapsedRealtime(), id);
            Menu confirm = new Menu("确定" + action + " " + menu.names.get(id) +
                    "？\n可能中断通信。请在 30 秒内确认。");
            confirm.buttons.put(gate.button(id), "确认" + action);
            send(messageId, confirm.back(id == menu.slot.subId ? "refresh" : "switch"));
            return;
        }
        String result;
        try {
            result = menu.apply(this, id);
        } catch (InterruptedException stopped) {
            throw stopped;
        } catch (Exception | LinkageError failure) {
            result = "操作未能确认，请检查本机权限和卡状态。";
        }
        send(messageId, new Menu(result).back("refresh"));
    }
}

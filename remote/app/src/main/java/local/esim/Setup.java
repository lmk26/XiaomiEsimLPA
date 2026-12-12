package local.esim;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.*;

public final class Setup extends Activity {
    private TextView status;
    private EditText token, owner;
    private SharedPreferences prefs;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        prefs = getSharedPreferences("bot", MODE_PRIVATE);
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        body.setPadding(pad, pad, pad, pad);
        scroll.addView(body);
        setContentView(scroll);
        status = new TextView(this);
        status.setTextSize(18);
        body.addView(status);
        TextView info = new TextView(this);
        info.setText("请为本机创建专用 Telegram 机器人。只有指定账号的私聊可以操作卡槽 2。请核对数字 ID，填错可能将控制权交给他人。\n\n启用后发送 /start。变更需要通过 Wi-Fi 或卡槽 1 联网，停用会中断该卡的电话、短信和数据服务。");
        info.setPadding(0, pad, 0, pad);
        body.addView(info);
        owner = new EditText(this);
        owner.setHint("你的 Telegram 用户数字 ID");
        owner.setRawInputType(InputType.TYPE_CLASS_NUMBER);
        owner.setSingleLine(true);
        owner.setText(prefs.getString("owner", ""));
        body.addView(owner);
        token = new EditText(this);
        token.setHint("BotFather 提供的 Token");
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        token.setSaveEnabled(false);
        body.addView(token);
        Button start = new Button(this);
        start.setText("启用远程管理");
        start.setFilterTouchesWhenObscured(true);
        start.setOnClickListener(v -> {
            if (prefs.contains("token")) {
                toast("请先停用，再重新配置");
                return;
            }
            if (!validate()) return;
            requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE,
                    Manifest.permission.POST_NOTIFICATIONS}, 1);
        });
        body.addView(start);
        Button stop = new Button(this);
        stop.setText("停用并清除配置");
        stop.setOnClickListener(v -> {
            prefs.edit().clear().apply();
            stopService(new Intent(this, Bot.class));
            owner.setText("");
            token.setText("");
            refresh();
        });
        body.addView(stop);
        refresh();
    }

    private boolean validate() {
        String id = Credentials.clean(owner.getText().toString());
        if (!Credentials.validOwner(id)) {
            owner.requestFocus();
            owner.setError("请填写本人 Telegram 数字 ID，不带 @、加号或空格");
            return false;
        }
        String key;
        try {
            key = Credentials.token(token.getText().toString());
        } catch (IllegalArgumentException error) {
            token.requestFocus();
            token.setError(error.getMessage());
            return false;
        }
        if (key.startsWith(id + ":")) {
            owner.requestFocus();
            owner.setError("这是机器人的 ID，请改填你本人账号的数字 ID");
            return false;
        }
        owner.setText(id);
        token.setText(key);
        return true;
    }

    private void refresh() {
        boolean on = prefs.contains("token");
        status.setText(on ? "已配置 · 连接状态见通知栏" : "远程管理已关闭");
        owner.setEnabled(!on);
        token.setEnabled(!on);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (code != 1 || results.length != 2 || results[0] != 0 || results[1] != 0) {
            toast("需要电话和通知权限");
            return;
        }
        if (token.length() == 0 || !validate()) return;
        prefs.edit().putString("owner", owner.getText().toString())
                .putString("token", token.getText().toString().trim()).apply();
        token.setText("");
        startForegroundService(new Intent(this, Bot.class));
        refresh();
    }
}

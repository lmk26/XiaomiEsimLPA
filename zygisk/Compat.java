package local.esim;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;

public final class Compat implements Application.ActivityLifecycleCallbacks {
    private static final String TAG = "K40LPA";
    private static final String SETTINGS = "com.android.phone.settings.MobileNetworkSettings";
    private static final String LIST = "com.miui.euicc.ui.main.ProfileListActivity";
    private static final String KEY = "is_enable_esim_for_user";

    // Specialization runs before ActivityThread has bound an application.
    public static void start(String process, Method current) {
        new Thread(() -> {
            try {
                for (int i = 0; i < 200; i++) {
                    Looper main = Looper.getMainLooper();
                    if (main != null) {
                        new Handler(main).post(new Runnable() {
                            int attempts;
                            public void run() {
                                try {
                                    Application app = (Application) current.invoke(null);
                                    if (app == null) {
                                        if (++attempts < 200) new Handler(main).postDelayed(this, 50);
                                    } else if (process.equals(app.getPackageName())) {
                                        app.registerActivityLifecycleCallbacks(new Compat());
                                        Log.i(TAG, "Registered " + process);
                                    }
                                } catch (Throwable e) { Log.w(TAG, "Application unavailable", e); }
                            }
                        });
                        return;
                    }
                    Thread.sleep(25);
                }
            } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }, TAG).start();
    }

    @Override public void onActivityCreated(Activity activity, Bundle state) {
        if (!LIST.equals(activity.getClass().getName())) return;
        try {
            int title = activity.getResources().getIdentifier("profile_item_title", "id", activity.getPackageName());
            if (title == 0) return;
            View root = activity.getWindow().getDecorView();
            // Recycled rows are rebound after async profile queries.
            root.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                @Override public void onGlobalLayout() {
                    try {
                        if (!activity.isDestroyed()) format(root, title);
                    } catch (RuntimeException e) {
                        root.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                        Log.w(TAG, "List layout unavailable", e);
                    }
                }
            });
        } catch (Throwable e) { Log.w(TAG, "Profile list unavailable", e); }
    }

    private static void format(View view, int title) {
        if (view.getId() == title && view instanceof TextView) {
            TextView label = (TextView) view;
            String raw = label.getText().toString();
            String display = Titles.display(raw);
            if (!display.equals(raw)) label.setText(display);
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) format(group.getChildAt(i), title);
        }
    }

    @Override public void onActivityPostResumed(Activity activity) {
        if (!SETTINGS.equals(activity.getClass().getName())) return;
        try {
            Object manager = activity.getClass().getMethod("getSupportFragmentManager").invoke(activity);
            List<?> fragments = (List<?>) manager.getClass().getMethod("getFragments").invoke(manager);
            for (Object fragment : fragments) {
                if (fragment != null && (SETTINGS + "$MobileNetworkSettingsFragment").equals(fragment.getClass().getName())) {
                    bind(activity, fragment);
                }
            }
        } catch (Throwable e) { Log.w(TAG, "Settings layout unavailable", e); }
    }

    private static volatile boolean switching;

    private static void sync(Activity activity, SlotTwo state) {
        if (state == null || !state.settled()) return;
        int value = state.enabled ? 1 : 0;
        if (Settings.Secure.getInt(activity.getContentResolver(), KEY, -1) != value
                && !Settings.Secure.putInt(activity.getContentResolver(), KEY, value)) {
            throw new IllegalStateException("Cannot sync eSIM preference");
        }
    }

    private static void change(Activity activity, SlotTwo target, Object fragment,
                               Method refresh, Method update) {
        if (switching || activity.isFinishing() || activity.isDestroyed()) return;
        switching = true;
        Toast.makeText(activity, target.enabled ? "正在停用卡槽 2" : "正在启用卡槽 2", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            boolean success = false;
            try {
                success = target.switchService(activity.getApplicationContext());
            } catch (Exception | LinkageError e) {
                Log.w(TAG, "Subscription change failed", e);
            }
            final boolean done = success;
            activity.runOnUiThread(() -> {
                switching = false;
                try {
                    sync(activity, SlotTwo.read(activity));
                    if (!done) Toast.makeText(activity, "切换失败，请检查卡槽 2", Toast.LENGTH_LONG).show();
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
                        refresh.invoke(fragment);
                        update.invoke(fragment);
                    }
                } catch (Throwable e) {
                    Log.w(TAG, "Subscription refresh failed", e);
                    if (!activity.isDestroyed() && !activity.isFinishing()) activity.recreate();
                }
            });
        }, "K40Subscription").start();
    }

    private static void bind(Activity activity, Object fragment) throws Exception {
        Field field = fragment.getClass().getDeclaredField("mButtonEnableEsim");
        field.setAccessible(true);
        Object toggle = field.get(fragment);
        if (toggle == null) return;
        Method refresh = fragment.getClass().getDeclaredMethod("updateEsimSettingView");
        Method update = fragment.getClass().getDeclaredMethod("updatePreferenceUI");
        refresh.setAccessible(true);
        update.setAccessible(true);
        if (!switching) {
            sync(activity, SlotTwo.read(activity));
            refresh.invoke(fragment);
        }
        Class<?> pref = toggle.getClass();
        if (pref.getMethod("getOnPreferenceClickListener").invoke(toggle) != null) return;
        ClassLoader loader = activity.getClassLoader();
        Class<?> listener = loader.loadClass("androidx.preference.Preference$OnPreferenceClickListener");
        Object click = Proxy.newProxyInstance(loader, new Class<?>[]{listener}, (proxy, method, args) -> {
            switch (method.getName()) {
                case "equals": return proxy == args[0];
                case "hashCode": return System.identityHashCode(proxy);
                case "toString": return TAG;
                case "onPreferenceClick": break;
                default: return false;
            }
            try {
                SlotTwo target = SlotTwo.read(activity);
                if (target == null) return false;
                refresh.invoke(fragment);
                if (switching || !target.settled()) {
                    Toast.makeText(activity, "正在切换，请稍后再试", Toast.LENGTH_SHORT).show();
                    return true;
                }
                if (activity.getSystemService(TelephonyManager.class).getCallState() != TelephonyManager.CALL_STATE_IDLE) {
                    Toast.makeText(activity, "通话中，请稍后再试", Toast.LENGTH_SHORT).show();
                    return true;
                }
                String verb = target.enabled ? "关闭" : "开启";
                new AlertDialog.Builder(activity)
                        .setTitle(verb + " eSIM 卡？")
                        .setMessage(target.enabled
                                ? "卡槽 2 将停止通话、短信和移动数据服务。卡内套餐会保留。"
                                : "卡槽 2 将重新连接蜂窝网络，恢复当前套餐的服务。")
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(verb, (dialog, button) -> change(activity, target, fragment, refresh, update))
                        .show();
            } catch (Throwable e) {
                Log.w(TAG, "Toggle unavailable", e);
                Toast.makeText(activity, "无法切换 eSIM 管理", Toast.LENGTH_SHORT).show();
            }
            return true;
        });
        pref.getMethod("setOnPreferenceClickListener", listener).invoke(toggle, click);
        Log.i(TAG, "Management switch ready");
    }

    @Override public void onActivityStarted(Activity a) {}
    @Override public void onActivityResumed(Activity a) {}
    @Override public void onActivityPaused(Activity a) {}
    @Override public void onActivityStopped(Activity a) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle state) {}
    @Override public void onActivityDestroyed(Activity a) {}
}

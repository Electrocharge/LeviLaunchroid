package org.levimc.launcher.core.mods.inbuilt;

import android.app.Activity;
import android.os.Looper;

import androidx.annotation.Keep;

import org.json.JSONArray;
import org.json.JSONObject;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

@Keep
public final class NotEnoughButtonsBridge {
    private static volatile WeakReference<Activity> activityReference = new WeakReference<>(null);

    private NotEnoughButtonsBridge() {
    }

    public static void setActivity(Activity activity) {
        activityReference = new WeakReference<>(activity);
    }

    public static String getModulesJson() {
        Activity activity = activityReference.get();
        if (!isUsable(activity)) return "[]";

        return runOnMainThread(activity, () -> {
            List<UnifiedMod> modules = new ArrayList<>();
            modules.addAll(InbuiltModuleProvider.load(activity));
            modules.addAll(ExternalModuleProvider.load(activity));

            JSONArray result = new JSONArray();
            for (UnifiedMod module : modules) {
                try {
                    JSONObject item = new JSONObject();
                    item.put("id", module.getId());
                    item.put("stable_key", module.getStableKey());
                    item.put("name", module.getName());
                    item.put("enabled", module.isEnabled());
                    item.put("source", module.getSource().name().toLowerCase(java.util.Locale.US));
                    result.put(item);
                } catch (Exception ignored) {
                }
            }
            return result.toString();
        }, "[]");
    }

    public static boolean toggleModule(String stableKey) {
        Activity activity = activityReference.get();
        if (!isUsable(activity) || stableKey == null || stableKey.isEmpty()) return false;

        return runOnMainThread(activity, () -> {
            for (UnifiedMod module : InbuiltModuleProvider.load(activity)) {
                if (stableKey.equals(module.getStableKey())) {
                    module.applyEnabled(!module.isEnabled());
                    return true;
                }
            }
            for (UnifiedMod module : ExternalModuleProvider.load(activity)) {
                if (stableKey.equals(module.getStableKey())) {
                    module.applyEnabled(!module.isEnabled());
                    return true;
                }
            }
            return false;
        }, false);
    }

    private static boolean isUsable(Activity activity) {
        return activity != null && !activity.isFinishing() && !activity.isDestroyed();
    }

    private static <T> T runOnMainThread(Activity activity, Callable<T> action, T fallback) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            try {
                return action.call();
            } catch (Exception ignored) {
                return fallback;
            }
        }

        FutureTask<T> task = new FutureTask<>(action);
        activity.runOnUiThread(task);
        try {
            return task.get(5, TimeUnit.SECONDS);
        } catch (Exception ignored) {
            task.cancel(false);
            return fallback;
        }
    }
}

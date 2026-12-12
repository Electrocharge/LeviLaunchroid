package org.levimc.launcher.core.mods.inbuilt;

import android.app.Activity;

import org.json.JSONArray;
import org.json.JSONObject;
import org.levimc.launcher.core.mods.inbuilt.overlay.ModMenuOverlay;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * Small public bridge for native mods that need the launcher's unified module
 * registry without depending on the mod-menu overlay's private UI state.
 */
public final class NotEnoughButtonsBridge {
    private static volatile WeakReference<Activity> activityReference = new WeakReference<>(null);

    private NotEnoughButtonsBridge() {
    }

    public static void setActivity(Activity activity) {
        activityReference = new WeakReference<>(activity);
    }

    public static String getModulesJson() {
        Activity activity = activityReference.get();
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return "[]";
        }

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
    }

    public static boolean toggleModule(String stableKey) {
        Activity activity = activityReference.get();
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || stableKey == null || stableKey.isEmpty()) {
            return false;
        }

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
    }
}

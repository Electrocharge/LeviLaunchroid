package org.levimc.launcher.core.mods.inbuilt.overlay;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;
import org.levimc.launcher.core.minecraft.MinecraftLauncher;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public final class MinecraftHudEditor {
    private static final String PREFS = "minecraft_hud_editor";
    private static final String PACK_UUID = "5d57a6d0-4d9e-4b65-a5ec-4f5b4c4a1f31";
    private static final String MODULE_UUID = "e4b6d7c8-2a1f-4c3e-9d5b-8a7f6e5d4c3b";
    private static final String PACK_DIR = "levilauncher_minecraft_hud";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private MinecraftHudEditor() {}

    public static void show(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        new EditorDialog(activity).show();
    }

    private static final class EditorDialog extends Dialog {
        private final Activity activity;
        private final Map<String, PointF> offsets = new LinkedHashMap<>();
        private PreviewView preview;

        EditorDialog(Activity activity) {
            super(activity, android.R.style.Theme_Material_NoActionBar_Fullscreen);
            this.activity = activity;
            loadOffsets();
        }

        private void loadOffsets() {
            android.content.SharedPreferences prefs = activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE);
            for (String id : PreviewView.ELEMENTS) {
                offsets.put(id, new PointF(prefs.getFloat(id + "_x", 0f), prefs.getFloat(id + "_y", 0f)));
            }
        }

        @Override
        protected void onCreate(android.os.Bundle state) {
            super.onCreate(state);
            Window window = getWindow();
            if (window != null) {
                window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
            }

            FrameLayout root = new FrameLayout(activity);
            root.setBackgroundColor(0xB9000000);
            preview = new PreviewView(activity, offsets);
            root.addView(preview, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

            LinearLayout toolbar = new LinearLayout(activity);
            toolbar.setOrientation(LinearLayout.HORIZONTAL);
            toolbar.setGravity(Gravity.CENTER_VERTICAL);
            toolbar.setPadding(dp(10), dp(6), dp(10), dp(6));
            GradientDrawable toolbarBg = new GradientDrawable();
            toolbarBg.setColor(0xF01B211E);
            toolbarBg.setCornerRadius(dp(12));
            toolbar.setBackground(toolbarBg);

            TextView title = new TextView(activity);
            title.setText("Minecraft HUD");
            title.setTextColor(Color.WHITE);
            title.setTextSize(14);
            title.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            toolbar.addView(title, new LinearLayout.LayoutParams(0, dp(42), 1f));
            toolbar.addView(actionButton("Reset", 0xFF555D58, this::reset));
            toolbar.addView(actionButton("Save", 0xFF287B50, this::save));
            toolbar.addView(actionButton("Close", 0xFF555D58, this::dismiss));

            FrameLayout.LayoutParams toolbarParams = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            toolbarParams.setMargins(dp(10), dp(10), dp(10), 0);
            root.addView(toolbar, toolbarParams);

            TextView hint = new TextView(activity);
            hint.setText("Drag a HUD element to move it  •  Save, then restart Minecraft to apply");
            hint.setTextColor(0xFFE2E8E4);
            hint.setTextSize(11);
            hint.setGravity(Gravity.CENTER);
            hint.setPadding(dp(10), dp(8), dp(10), dp(8));
            GradientDrawable hintBg = new GradientDrawable();
            hintBg.setColor(0xD01B211E);
            hintBg.setCornerRadius(dp(10));
            hint.setBackground(hintBg);
            FrameLayout.LayoutParams hintParams = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM);
            hintParams.setMargins(dp(10), 0, dp(10), dp(10));
            root.addView(hint, hintParams);

            setContentView(root);
            setCancelable(true);
        }

        private TextView actionButton(String text, int color, Runnable action) {
            TextView button = new TextView(activity);
            button.setText(text);
            button.setTextColor(Color.WHITE);
            button.setTextSize(12);
            button.setGravity(Gravity.CENTER);
            button.setPadding(dp(12), 0, dp(12), 0);
            GradientDrawable background = new GradientDrawable();
            background.setColor(color);
            background.setCornerRadius(dp(8));
            button.setBackground(background);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(38));
            params.setMargins(dp(3), 0, dp(3), 0);
            button.setLayoutParams(params);
            button.setOnClickListener(v -> action.run());
            return button;
        }

        private void reset() {
            for (String id : PreviewView.ELEMENTS) offsets.put(id, new PointF(0f, 0f));
            if (preview != null) preview.invalidate();
        }

        private void save() {
            if (preview == null) return;
            preview.setEnabled(false);
            new Thread(() -> {
                try {
                    File gameData = resolveGameDataDir(activity);
                    writePack(gameData, offsets);
                    android.content.SharedPreferences.Editor prefEditor =
                            activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE).edit();
                    for (Map.Entry<String, PointF> entry : offsets.entrySet()) {
                        prefEditor.putFloat(entry.getKey() + "_x", entry.getValue().x);
                        prefEditor.putFloat(entry.getKey() + "_y", entry.getValue().y);
                    }
                    prefEditor.apply();
                    MAIN.post(() -> {
                        if (activity.isFinishing() || activity.isDestroyed()) return;
                        Toast.makeText(activity, "Minecraft HUD layout saved. Restart Minecraft to apply it.", Toast.LENGTH_LONG).show();
                        dismiss();
                    });
                } catch (Exception error) {
                    MAIN.post(() -> {
                        if (preview != null) preview.setEnabled(true);
                        if (!activity.isFinishing() && !activity.isDestroyed()) {
                            Toast.makeText(activity, "Couldn't save Minecraft HUD: " +
                                    (error.getMessage() == null ? "unknown error" : error.getMessage()),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }, "MinecraftHudPackWriter").start();
        }

        private int dp(float value) {
            return (int) (value * activity.getResources().getDisplayMetrics().density + 0.5f);
        }
    }

    private static final class PreviewView extends View {
        static final String[] ELEMENTS = {"health", "armor", "hunger", "hotbar"};
        private final Map<String, PointF> offsets;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Map<String, RectF> bounds = new LinkedHashMap<>();
        private String selected;
        private float lastX;
        private float lastY;
        private float uiScale = 1f;

        PreviewView(Activity activity, Map<String, PointF> offsets) {
            super(activity);
            this.offsets = offsets;
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;
            uiScale = Math.max(0.5f, w / 320f);
            bounds.clear();

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            paint.setColor(0x55FFFFFF);
            float grid = dp(32);
            for (float x = 0; x < w; x += grid) canvas.drawLine(x, 0, x, h, paint);
            for (float y = 0; y < h; y += grid) canvas.drawLine(0, y, w, y, paint);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFE8E8E8);
            paint.setTextSize(dp(12));
            canvas.drawText("DRAG THE REAL MINECRAFT HUD LAYOUT", dp(16), dp(76), paint);

            drawElement(canvas, "health", "HEALTH", dp(18), h - dp(136), dp(142), dp(27));
            drawElement(canvas, "armor", "ARMOUR", dp(18), h - dp(170), dp(142), dp(27));
            drawElement(canvas, "hunger", "HUNGER", w - dp(160), h - dp(136), dp(142), dp(27));
            drawElement(canvas, "hotbar", "HOTBAR + XP", (w - dp(340)) / 2f, h - dp(72), dp(340), dp(38));

            if (selected != null) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFF4F7F5);
                paint.setTextSize(dp(12));
                canvas.drawText("Selected: " + selected.toUpperCase(java.util.Locale.ROOT),
                        dp(16), h - dp(62), paint);
            }
        }

        private void drawElement(Canvas canvas, String id, String label, float x, float y, float width, float height) {
            PointF offset = offsets.get(id);
            if (offset != null) {
                x += offset.x * uiScale;
                y += offset.y * uiScale;
            }
            RectF rect = new RectF(x, y, x + width, y + height);
            bounds.put(id, rect);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(id.equals(selected) ? 0xEE2D9B68 : 0xDD26332C);
            canvas.drawRoundRect(rect, dp(7), dp(7), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(id.equals(selected) ? 2 : 1));
            paint.setColor(id.equals(selected) ? Color.WHITE : 0xFF91B5A0);
            canvas.drawRoundRect(rect, dp(7), dp(7), paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setTextSize(dp(11));
            paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            float textWidth = paint.measureText(label);
            canvas.drawText(label, rect.centerX() - textWidth / 2f,
                    rect.centerY() + dp(4), paint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    selected = null;
                    for (Map.Entry<String, RectF> entry : bounds.entrySet()) {
                        if (entry.getValue().contains(x, y)) selected = entry.getKey();
                    }
                    if (selected == null) return false;
                    lastX = x;
                    lastY = y;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (selected == null) return false;
                    PointF offset = offsets.get(selected);
                    if (offset == null) {
                        offset = new PointF(0f, 0f);
                        offsets.put(selected, offset);
                    }
                    offset.x += (x - lastX) / uiScale;
                    offset.y += (y - lastY) / uiScale;
                    lastX = x;
                    lastY = y;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    return selected != null;
                default:
                    return selected != null;
            }
        }

        private float dp(float value) {
            return value * getResources().getDisplayMetrics().density;
        }
    }

    private static File resolveGameDataDir(Activity activity) throws Exception {
        String filesRoot = activity.getIntent().getStringExtra(MinecraftLauncher.EXTRA_STORAGE_FILES_DIR);
        if (filesRoot == null || filesRoot.trim().isEmpty()) {
            throw new IllegalStateException("Minecraft storage location wasn't passed to the game");
        }
        File gameData = new File(filesRoot, "games/com.mojang");
        File resourcePacks = new File(gameData, "resource_packs");
        if (!resourcePacks.isDirectory() && !resourcePacks.mkdirs() && !resourcePacks.isDirectory()) {
            throw new IllegalStateException("Couldn't access Minecraft resource_packs folder");
        }
        return gameData;
    }

    private static void writePack(File gameData, Map<String, PointF> offsets) throws Exception {
        File pack = new File(new File(gameData, "resource_packs"), PACK_DIR);
        File ui = new File(pack, "ui");
        if (!ui.isDirectory() && !ui.mkdirs() && !ui.isDirectory()) {
            throw new IllegalStateException("Couldn't create the HUD resource pack");
        }

        JSONObject manifest = new JSONObject()
                .put("format_version", 2)
                .put("header", new JSONObject()
                        .put("name", "LeviLauncher Minecraft HUD")
                        .put("description", "HUD layout generated by LeviLauncher")
                        .put("uuid", PACK_UUID)
                        .put("version", new JSONArray().put(1).put(0).put(0))
                        .put("min_engine_version", new JSONArray().put(1).put(26).put(70)))
                .put("modules", new JSONArray().put(new JSONObject()
                        .put("type", "resources")
                        .put("uuid", MODULE_UUID)
                        .put("version", new JSONArray().put(1).put(0).put(0))));
        writeText(new File(pack, "manifest.json"), manifest.toString(2));

        JSONObject uiDefs = new JSONObject().put("ui_defs", new JSONArray().put("ui/hud_screen.json"));
        writeText(new File(ui, "_ui_defs.json"), uiDefs.toString(2));
        writeText(new File(ui, "hud_screen.json"), createHudPatch(offsets).toString(2));
        enableGlobalPack(gameData);
    }

    private static JSONObject createHudPatch(Map<String, PointF> offsets) throws Exception {
        JSONObject root = new JSONObject().put("namespace", "hud");
        JSONObject centered = new JSONObject();
        JSONObject centeredTouch = new JSONObject();
        JSONObject notCentered = new JSONObject();

        addReplacement(centered, "heart_rend@heart_renderer", "bottom_left", -1, -40, delta(offsets, "health", true), delta(offsets, "health", false));
        addReplacement(centeredTouch, "heart_rend@heart_renderer", "bottom_left", -1, -40, delta(offsets, "health", true), delta(offsets, "health", false));
        addReplacement(notCentered, "heart_rend@heart_renderer", "top_left", 2, 2, delta(offsets, "health", true), delta(offsets, "health", false));

        addReplacement(centered, "armor_rend@armor_renderer", "bottom_left", -1, -40, delta(offsets, "armor", true), delta(offsets, "armor", false));
        addReplacement(centeredTouch, "armor_rend@armor_renderer", "bottom_left", -1, -40, delta(offsets, "armor", true), delta(offsets, "armor", false));
        addReplacement(notCentered, "armor_rend@armor_renderer", "top_left", 2, 2, delta(offsets, "armor", true), delta(offsets, "armor", false));

        addReplacement(centered, "hunger_rend@hunger_renderer", "bottom_left", 180, -40, delta(offsets, "hunger", true), delta(offsets, "hunger", false));
        addReplacement(centeredTouch, "hunger_rend@hunger_renderer", "bottom_left", 200, -40, delta(offsets, "hunger", true), delta(offsets, "hunger", false));
        addReplacement(notCentered, "hunger_rend@hunger_renderer", "top_right", -2, 2, delta(offsets, "hunger", true), delta(offsets, "hunger", false));

        addReplacement(centered, "exp_rend@exp_progress_bar_and_hotbar", null, 0, 0, delta(offsets, "hotbar", true), delta(offsets, "hotbar", false));
        addReplacement(centeredTouch, "exp_rend@exp_progress_bar_and_hotbar", null, 0, 0, delta(offsets, "hotbar", true), delta(offsets, "hotbar", false));
        addReplacement(notCentered, "exp_rend@exp_progress_bar_and_hotbar", null, 0, 0, delta(offsets, "hotbar", true), delta(offsets, "hotbar", false));

        root.put("centered_gui_elements_at_bottom_middle", centered);
        root.put("centered_gui_elements_at_bottom_middle_touch", centeredTouch);
        root.put("not_centered_gui_elements", notCentered);
        return root;
    }

    private static int delta(Map<String, PointF> offsets, String id, boolean x) {
        PointF point = offsets.get(id);
        if (point == null) return 0;
        return Math.round(x ? point.x : point.y);
    }

    private static void addReplacement(JSONObject parent, String targetKey, String anchor,
                                       int baseX, int baseY, int dx, int dy) throws Exception {
        JSONArray modifications = parent.optJSONArray("modifications");
        if (modifications == null) {
            modifications = new JSONArray();
            parent.put("modifications", modifications);
        }

        JSONObject original = new JSONObject();
        if (anchor != null) {
            original.put("offset", new JSONArray().put(baseX).put(baseY));
            original.put("anchor_from", anchor);
            original.put("anchor_to", anchor);
        }
        JSONObject where = new JSONObject().put(targetKey, original);

        JSONObject replacement = new JSONObject()
                .put("offset", new JSONArray().put(baseX + dx).put(baseY + dy));
        if (anchor != null) {
            replacement.put("anchor_from", anchor);
            replacement.put("anchor_to", anchor);
        }
        JSONObject value = new JSONObject().put(targetKey, replacement);

        modifications.put(new JSONObject()
                .put("array_name", "controls")
                .put("operation", "replace")
                .put("where", where)
                .put("value", value));
    }

    private static void enableGlobalPack(File gameData) throws Exception {
        File minecraftpe = new File(gameData, "minecraftpe");
        if (!minecraftpe.isDirectory() && !minecraftpe.mkdirs() && !minecraftpe.isDirectory()) {
            throw new IllegalStateException("Couldn't create Minecraft pack settings folder");
        }
        File globalFile = new File(minecraftpe, "global_resource_packs.json");
        JSONArray packs = new JSONArray();
        if (globalFile.isFile()) {
            String current = new String(java.nio.file.Files.readAllBytes(globalFile.toPath()), StandardCharsets.UTF_8);
            packs = new JSONArray(current);
        }

        JSONArray output = new JSONArray();
        for (int i = 0; i < packs.length(); i++) {
            JSONObject item = packs.optJSONObject(i);
            if (item == null || !PACK_UUID.equalsIgnoreCase(item.optString("pack_id"))) {
                output.put(packs.get(i));
            }
        }
        output.put(new JSONObject()
                .put("pack_id", PACK_UUID)
                .put("version", new JSONArray().put(1).put(0).put(0)));
        writeText(globalFile, output.toString(2));
    }

    private static void writeText(File target, String value) throws Exception {
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IllegalStateException("Couldn't create " + parent.getName());
        }
        File temp = new File(parent, target.getName() + ".tmp");
        try (FileOutputStream output = new FileOutputStream(temp)) {
            output.write(value.getBytes(StandardCharsets.UTF_8));
            output.flush();
            output.getFD().sync();
        }
        if (target.exists() && !target.delete()) throw new IllegalStateException("Couldn't replace " + target.getName());
        if (!temp.renameTo(target)) throw new IllegalStateException("Couldn't finish writing " + target.getName());
    }
}
package com.slate.manager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.slate.core.SlateInput;
import net.minecraft.client.Minecraft;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Manages client-side chat/command macros bound to keys or mouse buttons
 * with anti-spam cooldowns and in-game safety guards.
 */
public class MacroManager {
    public static class MacroEntry {
        public String label;
        public String message;
        public int keyCode;
        public boolean enabled;
        public int cooldownMs;
        public transient long lastFiredMs = 0L;

        public MacroEntry(String label, String message, int keyCode, boolean enabled, int cooldownMs) {
            this.label = (label == null || label.trim().isEmpty()) ? "Macro" : label.trim();
            this.message = (message == null) ? "" : message;
            this.keyCode = keyCode;
            this.enabled = enabled;
            this.cooldownMs = Math.max(250, Math.min(5000, cooldownMs));
        }
    }

    private static final MacroManager INSTANCE = new MacroManager();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final List<MacroEntry> macros = new ArrayList<MacroEntry>();
    private File configFile;

    private MacroManager() {}

    public static MacroManager get() {
        return INSTANCE;
    }

    public void init() {
        try {
            File mcDir = Minecraft.getMinecraft().mcDataDir;
            File dir = new File(mcDir, "config/slate");
            if (!dir.exists()) dir.mkdirs();
            configFile = new File(dir, "macros.json");
            load();
        } catch (Throwable t) {
            System.err.println("[SlateOptimizer] Macro init failed: " + t);
        }
    }

    public List<MacroEntry> getMacros() {
        return Collections.unmodifiableList(macros);
    }

    public MacroEntry addMacro(String label, String message, int keyCode, int cooldownMs) {
        String cleanMsg = (message == null) ? "" : message.trim();
        if (cleanMsg.isEmpty()) return null;
        String cleanLabel = (label == null || label.trim().isEmpty())
                ? (cleanMsg.length() > 14 ? cleanMsg.substring(0, 14) : cleanMsg)
                : label.trim();
        MacroEntry entry = new MacroEntry(cleanLabel, cleanMsg, keyCode, true, cooldownMs);
        macros.add(entry);
        save();
        return entry;
    }

    public void removeMacro(int index) {
        if (index >= 0 && index < macros.size()) {
            macros.remove(index);
            save();
        }
    }

    public void toggleMacro(int index) {
        if (index >= 0 && index < macros.size()) {
            macros.get(index).enabled = !macros.get(index).enabled;
            save();
        }
    }

    public void fireMacro(MacroEntry m, Minecraft mc) {
        if (m == null || mc == null || mc.thePlayer == null || m.message.trim().isEmpty()) return;
        long now = System.currentTimeMillis();
        if (now - m.lastFiredMs >= m.cooldownMs) {
            m.lastFiredMs = now;
            mc.thePlayer.sendChatMessage(m.message.trim());
        }
    }

    public void pollInGame(Minecraft mc) {
        if (mc == null || mc.thePlayer == null) return;
        boolean screenOpen = mc.currentScreen != null;
        long now = System.currentTimeMillis();
        for (int i = 0; i < macros.size(); i++) {
            MacroEntry m = macros.get(i);
            if (m.keyCode == 0) continue;

            // Always read the edge so key state stays in sync, even while a screen is open.
            boolean pressed = SlateInput.isJustPressed(m.keyCode);
            if (screenOpen || !m.enabled || m.message.trim().isEmpty()) continue;

            if (pressed && now - m.lastFiredMs >= m.cooldownMs) {
                m.lastFiredMs = now;
                mc.thePlayer.sendChatMessage(m.message.trim());
            }
        }
    }

    public void save() {
        if (configFile == null) return;
        try {
            JsonObject root = new JsonObject();
            JsonArray arr = new JsonArray();
            for (int i = 0; i < macros.size(); i++) {
                MacroEntry m = macros.get(i);
                JsonObject o = new JsonObject();
                o.addProperty("label", m.label);
                o.addProperty("message", m.message);
                o.addProperty("keyCode", m.keyCode);
                o.addProperty("enabled", m.enabled);
                o.addProperty("cooldownMs", m.cooldownMs);
                arr.add(o);
            }
            root.add("macros", arr);
            SafeFiles.writeAtomic(configFile, GSON.toJson(root));
        } catch (Throwable t) {
            System.err.println("[SlateOptimizer] Macro save failed: " + t);
        }
    }

    public void load() {
        macros.clear();
        if (configFile == null || !configFile.exists()) return;
        try (Reader r = new InputStreamReader(new FileInputStream(configFile), StandardCharsets.UTF_8)) {
            JsonElement el = new JsonParser().parse(r);
            if (el == null || !el.isJsonObject()) {
                SafeFiles.backupCorrupt(configFile);
                return;
            }
            JsonObject root = el.getAsJsonObject();
            if (!root.has("macros") || !root.get("macros").isJsonArray()) return;
            for (JsonElement item : root.getAsJsonArray("macros")) {
                if (!item.isJsonObject()) continue;
                JsonObject o = item.getAsJsonObject();
                String lbl = o.has("label") ? o.get("label").getAsString() : "Macro";
                String msg = o.has("message") ? o.get("message").getAsString() : "";
                int key = o.has("keyCode") ? o.get("keyCode").getAsInt() : 0;
                boolean en = !o.has("enabled") || o.get("enabled").getAsBoolean();
                int cd = o.has("cooldownMs") ? o.get("cooldownMs").getAsInt() : 1000;
                if (!msg.trim().isEmpty()) {
                    macros.add(new MacroEntry(lbl, msg, key, en, cd));
                }
            }
        } catch (Throwable t) {
            System.err.println("[SlateOptimizer] Could not read macros.json: " + t);
            SafeFiles.backupCorrupt(configFile);
        }
    }
}

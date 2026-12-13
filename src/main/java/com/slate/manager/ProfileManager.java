package com.slate.manager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateClient;
import net.minecraft.client.Minecraft;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ProfileManager {
    private static final ProfileManager INSTANCE = new ProfileManager();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private File rootDir;
    private File profilesDir;
    private String activeProfile = "Default";

    public final Map<String, int[]> windowStates = new LinkedHashMap<String, int[]>();

    private ProfileManager() {}

    public static ProfileManager get() {
        return INSTANCE;
    }

    public void init() {
        File mcDir = Minecraft.getMinecraft().mcDataDir;
        rootDir = new File(mcDir, "config/slate");
        profilesDir = new File(rootDir, "profiles");
        if (!profilesDir.exists()) profilesDir.mkdirs();

        loadGlobalUiState();
        if (!loadProfileInternal(activeProfile, false)) {
            // If the file exists but could not be read, keep a backup before defaults are written over it.
            File existing = new File(profilesDir, sanitizeName(activeProfile) + ".json");
            if (existing.exists()) {
                SafeFiles.backupCorrupt(existing);
            }
            saveActiveProfile();
        }
    }

    public String getActiveProfile() {
        return activeProfile;
    }

    public List<String> listProfiles() {
        List<String> names = new ArrayList<String>();
        if (profilesDir != null && profilesDir.exists()) {
            File[] files = profilesDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f.isFile() && f.getName().endsWith(".json")) {
                        names.add(f.getName().substring(0, f.getName().length() - 5));
                    }
                }
            }
        }
        if (names.isEmpty()) names.add("Default");
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public void saveActiveProfile() {
        saveProfile(activeProfile);
        saveGlobalUiState();
    }

    public void saveProfile(String name) {
        if (profilesDir == null || name == null || name.trim().isEmpty()) return;
        String clean = sanitizeName(name);
        File file = new File(profilesDir, clean + ".json");
        writeJson(file, serializeCurrentModules());
    }

    public boolean loadProfile(String name) {
        return loadProfileInternal(name, true);
    }

    private boolean loadProfileInternal(String name, boolean saveCurrentFirst) {
        if (profilesDir == null || name == null || name.trim().isEmpty()) return false;
        String clean = sanitizeName(name);
        File file = new File(profilesDir, clean + ".json");
        if (!file.exists()) return false;

        if (saveCurrentFirst && !clean.equalsIgnoreCase(activeProfile)) {
            saveProfile(activeProfile);
        }

        JsonObject root = readJson(file);
        if (root == null) return false;

        // Cleanly reset all modules before applying target profile so states never bleed over
        List<Module> all = SlateClient.get().getModules();
        for (int i = 0; i < all.size(); i++) {
            Module m = all.get(i);
            m.setEnabled(false);
            m.resetSettings();
            m.setKeyCode(0);
            m.setFavorite(false);
        }

        applyModulesJson(root);
        activeProfile = clean;
        saveGlobalUiState();
        return true;
    }

    public String cycleNextProfile() {
        List<String> list = listProfiles();
        if (list.size() <= 1) {
            SlateClient.get().showHudToast("Profile: " + activeProfile);
            return activeProfile;
        }
        int idx = 0;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).equalsIgnoreCase(activeProfile)) {
                idx = i;
                break;
            }
        }
        String next = list.get((idx + 1) % list.size());
        loadProfile(next);
        SlateClient.get().showHudToast("Profile: " + activeProfile);
        return activeProfile;
    }

    public boolean deleteProfile(String name) {
        if (profilesDir == null || "Default".equalsIgnoreCase(name)) return false;
        File file = new File(profilesDir, sanitizeName(name) + ".json");
        boolean deleted = file.exists() && file.delete();
        if (deleted && activeProfile.equalsIgnoreCase(name)) {
            loadProfileInternal("Default", false);
        }
        return deleted;
    }

    public String exportActiveToBase64() {
        String json = GSON.toJson(serializeCurrentModules());
        return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    public boolean importFromBase64(String b64) {
        if (b64 == null || b64.trim().isEmpty()) return false;
        try {
            byte[] decoded = Base64.getDecoder().decode(b64.trim());
            String json = new String(decoded, StandardCharsets.UTF_8);
            JsonElement parsed = new JsonParser().parse(json);
            if (parsed != null && parsed.isJsonObject()) {
                applyModulesJson(parsed.getAsJsonObject());
                saveActiveProfile();
                return true;
            }
        } catch (Throwable t) {
            System.err.println("[SlateOptimizer] Profile import failed: " + t);
        }
        return false;
    }

    private JsonObject serializeCurrentModules() {
        JsonObject root = new JsonObject();
        JsonObject mods = new JsonObject();
        List<Module> list = SlateClient.get().getModules();
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            JsonObject mo = new JsonObject();
            mo.addProperty("enabled", m.isEnabled());
            mo.addProperty("key", m.getKeyCode());
            mo.addProperty("favorite", m.isFavorite());
            mo.addProperty("legit", m.isLegitMode());

            JsonObject sets = new JsonObject();
            List<Setting> sList = m.getSettings();
            for (int j = 0; j < sList.size(); j++) {
                Setting s = sList.get(j);
                // While Legit mode is on this returns the user's own backed-up value, not the preset.
                sets.add(s.id, m.getSettingJsonForSave(s));
            }
            mo.add("settings", sets);
            mods.add(m.id, mo);
        }
        root.add("modules", mods);
        return root;
    }

    private void applyModulesJson(JsonObject root) {
        if (!root.has("modules") || !root.get("modules").isJsonObject()) return;
        JsonObject mods = root.getAsJsonObject("modules");
        List<Module> list = SlateClient.get().getModules();
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            if (!mods.has(m.id) || !mods.get(m.id).isJsonObject()) continue;
            JsonObject mo = mods.getAsJsonObject(m.id);

            // Leave Legit mode first so incoming values replace the user's settings, not the preset.
            if (m.isLegitMode()) m.setLegitMode(false);

            if (mo.has("key")) m.setKeyCode(mo.get("key").getAsInt());
            if (mo.has("favorite")) m.setFavorite(mo.get("favorite").getAsBoolean());
            if (mo.has("settings") && mo.get("settings").isJsonObject()) {
                JsonObject sets = mo.getAsJsonObject("settings");
                List<Setting> sList = m.getSettings();
                for (int j = 0; j < sList.size(); j++) {
                    Setting s = sList.get(j);
                    if (sets.has(s.id)) s.fromJson(sets.get(s.id));
                }
            }
            if (mo.has("legit") && mo.get("legit").getAsBoolean()) {
                m.setLegitMode(true);
            }
            if (mo.has("enabled")) m.setEnabled(mo.get("enabled").getAsBoolean());
        }
    }

    public void saveGlobalUiState() {
        if (rootDir == null) return;
        SlateClient c = SlateClient.get();
        JsonObject o = new JsonObject();
        o.addProperty("activeProfile", activeProfile);
        o.addProperty("menuKeyCode", c.menuKeyCode);
        o.addProperty("menuDoubleTap", c.menuDoubleTap);
        o.addProperty("profileCycleKeyCode", c.profileCycleKeyCode);
        o.addProperty("blurBackground", c.blurBackground);
        o.addProperty("blurRadius", c.blurRadius);
        o.addProperty("uiOpacity", c.uiOpacity);
        o.addProperty("animationSpeedMode", c.animationSpeedMode);
        o.addProperty("rememberWindowPositions", c.rememberWindowPositions);
        o.addProperty("chromaActiveAccent", c.chromaActiveAccent);
        o.addProperty("chromaSpeed", c.chromaSpeed);
        o.addProperty("cursorGlow", c.cursorGlow);
        o.addProperty("showTooltips", c.showTooltips);

        JsonObject wins = new JsonObject();
        for (Map.Entry<String, int[]> e : windowStates.entrySet()) {
            JsonObject wo = new JsonObject();
            int[] v = e.getValue();
            wo.addProperty("x", v[0]);
            wo.addProperty("y", v[1]);
            wo.addProperty("open", v.length > 2 && v[2] == 1);
            wins.add(e.getKey(), wo);
        }
        o.add("windows", wins);
        writeJson(new File(rootDir, "ui_state.json"), o);
    }

    private void loadGlobalUiState() {
        if (rootDir == null) return;
        JsonObject o = readJson(new File(rootDir, "ui_state.json"));
        if (o == null) return;
        SlateClient c = SlateClient.get();
        if (o.has("activeProfile")) activeProfile = o.get("activeProfile").getAsString();
        if (o.has("menuKeyCode")) c.menuKeyCode = o.get("menuKeyCode").getAsInt();
        if (o.has("menuDoubleTap")) c.menuDoubleTap = o.get("menuDoubleTap").getAsBoolean();
        if (o.has("profileCycleKeyCode")) c.profileCycleKeyCode = o.get("profileCycleKeyCode").getAsInt();
        if (o.has("blurBackground")) c.blurBackground = o.get("blurBackground").getAsBoolean();
        if (o.has("blurRadius")) c.blurRadius = o.get("blurRadius").getAsFloat();
        if (o.has("uiOpacity")) c.uiOpacity = o.get("uiOpacity").getAsFloat();
        if (o.has("animationSpeedMode")) c.animationSpeedMode = o.get("animationSpeedMode").getAsInt();
        if (o.has("rememberWindowPositions")) c.rememberWindowPositions = o.get("rememberWindowPositions").getAsBoolean();
        if (o.has("chromaActiveAccent")) c.chromaActiveAccent = o.get("chromaActiveAccent").getAsBoolean();
        if (o.has("chromaSpeed")) c.chromaSpeed = o.get("chromaSpeed").getAsFloat();
        if (o.has("cursorGlow")) c.cursorGlow = o.get("cursorGlow").getAsBoolean();
        if (o.has("showTooltips")) c.showTooltips = o.get("showTooltips").getAsBoolean();

        if (o.has("windows") && o.get("windows").isJsonObject()) {
            JsonObject wins = o.getAsJsonObject("windows");
            for (Map.Entry<String, JsonElement> e : wins.entrySet()) {
                if (e.getValue().isJsonObject()) {
                    JsonObject wo = e.getValue().getAsJsonObject();
                    int x = wo.has("x") ? wo.get("x").getAsInt() : 20;
                    int y = wo.has("y") ? wo.get("y").getAsInt() : 40;
                    int open = (wo.has("open") && wo.get("open").getAsBoolean()) ? 1 : 0;
                    windowStates.put(e.getKey(), new int[]{x, y, open});
                }
            }
        }
    }

    private static String sanitizeName(String raw) {
        String s = raw.trim().replaceAll("[^a-zA-Z0-9_\\- ]", "");
        return s.isEmpty() ? "Default" : s;
    }

    private static void writeJson(File file, JsonObject obj) {
        SafeFiles.writeAtomic(file, GSON.toJson(obj));
    }

    private static JsonObject readJson(File file) {
        if (!file.exists()) return null;
        try (Reader r = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            JsonElement el = new JsonParser().parse(r);
            return (el != null && el.isJsonObject()) ? el.getAsJsonObject() : null;
        } catch (Throwable t) {
            System.err.println("[SlateOptimizer] Could not read " + file.getName() + ": " + t);
            return null;
        }
    }
}

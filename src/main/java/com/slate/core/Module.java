package com.slate.core;

import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class Module {
    public final String id;
    public final String name;
    public final Category category;
    public final String detailedDocs;

    private boolean enabled = false;
    private int keyCode = 0; // 0 = unbound
    private final List<Setting> settings = new ArrayList<Setting>();

    // UI animation state (frame-delta driven in Stage 2)
    public float toggleAnim = 0.0F;
    public float expandAnim = 0.0F;
    public boolean expanded = false;

    protected Module(String id, String name, Category category, String detailedDocs) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.detailedDocs = (detailedDocs == null) ? "" : detailedDocs;
    }

    protected <T extends Setting> T register(T setting) {
        settings.add(setting);
        return setting;
    }

    protected Setting.BoolSetting addPreviewSetting(String description) {
        return register(new Setting.BoolSetting("preview", "Live Preview", description, false));
    }

    public List<Setting> getSettings() {
        return Collections.unmodifiableList(settings);
    }

    public Setting getSettingById(String settingId) {
        for (int i = 0; i < settings.size(); i++) {
            if (settings.get(i).id.equals(settingId)) return settings.get(i);
        }
        return null;
    }

    public boolean isEnabled() { return enabled; }

    public void setEnabled(boolean state) {
        if (this.enabled == state) return;
        this.enabled = state;
        if (state) onEnable();
        else onDisable();
    }

    public void toggle() { setEnabled(!enabled); }

    public int getKeyCode() { return keyCode; }
    public void setKeyCode(int keyCode) { this.keyCode = keyCode; }

    public void resetSettings() {
        for (int i = 0; i < settings.size(); i++) {
            settings.get(i).reset();
        }
    }

    public String getHudSuffix() { return ""; }

    public void onEnable() {}
    public void onDisable() {}
    public void onClientTick(Minecraft mc) {}
    public void onRender2D(Minecraft mc, int screenW, int screenH, float partialTicks) {}
    public void onRender3D(Minecraft mc, float partialTicks) {}
    public void onChatMessage(String formatted, String unformatted) {}
}

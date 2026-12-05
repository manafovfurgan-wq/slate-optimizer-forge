package com.slate.core;

import net.minecraft.client.Minecraft;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SlateClient {
    public static final String CLIENT_NAME = "Slate.gg";
    public static final String CLIENT_VERSION = "1.0.0";

    private static final SlateClient INSTANCE = new SlateClient();
    private final List<Module> modules = new ArrayList<Module>();

    // Global UI & Theme Settings (Monochrome Graphite defaults)
    public int menuKeyCode = Keyboard.KEY_P;
    public boolean menuDoubleTap = true;
    public boolean blurBackground = true;
    public float blurRadius = 20.0F;
    public float uiOpacity = 0.94F;
    public int animationSpeedMode = 1; // 0 = Snappy, 1 = Smooth, 2 = Instant
    public boolean rememberWindowPositions = true;

    private SlateClient() {}

    public static SlateClient get() {
        return INSTANCE;
    }

    public void registerModule(Module module) {
        if (module != null && getModuleById(module.id) == null) {
            modules.add(module);
        }
    }

    public List<Module> getModules() {
        return Collections.unmodifiableList(modules);
    }

    public List<Module> getModulesByCategory(Category category) {
        List<Module> out = new ArrayList<Module>();
        for (int i = 0; i < modules.size(); i++) {
            if (modules.get(i).category == category) out.add(modules.get(i));
        }
        return out;
    }

    public Module getModuleById(String id) {
        for (int i = 0; i < modules.size(); i++) {
            if (modules.get(i).id.equals(id)) return modules.get(i);
        }
        return null;
    }

    public int countEnabledInCategory(Category category) {
        int count = 0;
        for (int i = 0; i < modules.size(); i++) {
            Module m = modules.get(i);
            if (m.category == category && m.isEnabled()) count++;
        }
        return count;
    }

    public void onClientTick(Minecraft mc) {
        for (int i = 0; i < modules.size(); i++) {
            Module m = modules.get(i);
            if (m.isEnabled()) m.onClientTick(mc);
        }
    }

    public void onRender2D(Minecraft mc, int screenW, int screenH, float partialTicks) {
        for (int i = 0; i < modules.size(); i++) {
            modules.get(i).onRender2D(mc, screenW, screenH, partialTicks);
        }
    }

    public void onRender3D(Minecraft mc, float partialTicks) {
        for (int i = 0; i < modules.size(); i++) {
            modules.get(i).onRender3D(mc, partialTicks);
        }
    }

    public void onChatMessage(String formatted, String unformatted) {
        for (int i = 0; i < modules.size(); i++) {
            Module m = modules.get(i);
            if (m.isEnabled()) m.onChatMessage(formatted, unformatted);
        }
    }
}

package com.slate.core;

import com.slate.manager.ProfileManager;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SlateInput {
    private static class KeyState {
        boolean prevDown = false;
        boolean edge = false;
        long stamp = -1L;
    }

    private static final Map<Integer, KeyState> STATES = new HashMap<Integer, KeyState>();
    private static long tickStamp = 0L;
    private static long lastMenuTapMs = 0L;
    private static Runnable menuOpenAction = null;

    public static void setMenuOpenAction(Runnable action) {
        menuOpenAction = action;
    }

    public static int encodeMouseButton(int button) {
        return -100 - button; // -100 = LMB, -101 = RMB, -102 = MMB
    }

    public static boolean isBindDown(int code) {
        if (code == 0) return false;
        try {
            if (code <= -100) {
                int btn = -100 - code;
                return btn >= 0 && btn < Mouse.getButtonCount() && Mouse.isButtonDown(btn);
            }
            return code > 0 && Keyboard.isKeyDown(code);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * True only on the tick the key went down. The result is computed once per tick and cached per key,
     * so several features (module bind, macro, pause key) can read the same key without hiding the press from each other.
     */
    public static boolean isJustPressed(int code) {
        if (code == 0) return false;
        KeyState s = STATES.get(code);
        if (s == null) {
            s = new KeyState();
            STATES.put(code, s);
        }
        if (s.stamp != tickStamp) {
            boolean down = isBindDown(code);
            s.edge = down && !s.prevDown;
            s.prevDown = down;
            s.stamp = tickStamp;
        }
        return s.edge;
    }

    public static String getBindName(int code) {
        if (code == 0) return "None";
        if (code <= -100) {
            int btn = -100 - code;
            if (btn == 0) return "LMB";
            if (btn == 1) return "RMB";
            if (btn == 2) return "MMB";
            return "MOUSE" + (btn + 1);
        }
        String name = Keyboard.getKeyName(code);
        return (name == null) ? ("KEY_" + code) : name;
    }

    public static void poll(Minecraft mc) {
        if (mc == null || mc.thePlayer == null) return;

        tickStamp++;
        SlateClient client = SlateClient.get();
        List<Module> modules = client.getModules();

        // While a screen is open, keep key state in sync (but trigger nothing) so a key that is still
        // held when the screen closes is not treated as a fresh press.
        if (mc.currentScreen != null) {
            isJustPressed(client.menuKeyCode);
            if (client.profileCycleKeyCode != 0) isJustPressed(client.profileCycleKeyCode);
            for (int i = 0; i < modules.size(); i++) {
                int key = modules.get(i).getKeyCode();
                if (key != 0) isJustPressed(key);
            }
            return;
        }

        // Menu open: Double-Tap P by default (configurable in UI & Theme)
        if (isJustPressed(client.menuKeyCode)) {
            if (!client.menuDoubleTap) {
                triggerMenu();
            } else {
                long now = System.currentTimeMillis();
                if (now - lastMenuTapMs <= 340L) {
                    lastMenuTapMs = 0L;
                    triggerMenu();
                } else {
                    lastMenuTapMs = now;
                }
            }
        }

        // Profile Quick-Cycle Hotkey
        if (client.profileCycleKeyCode != 0 && isJustPressed(client.profileCycleKeyCode)) {
            ProfileManager.get().cycleNextProfile();
        }

        // Module toggle hotkeys
        for (int i = 0; i < modules.size(); i++) {
            Module m = modules.get(i);
            int key = m.getKeyCode();
            if (key != 0 && isJustPressed(key)) {
                m.toggle();
            }
        }
    }

    private static void triggerMenu() {
        if (menuOpenAction != null) {
            menuOpenAction.run();
        }
    }
}

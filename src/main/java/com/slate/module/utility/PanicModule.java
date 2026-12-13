package com.slate.module.utility;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateClient;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Selective kill-switch that only disables modules explicitly checked in the Target Checklist,
 * leaving every unchecked module completely untouched regardless of Panic state.
 */
public class PanicModule extends Module {
    public final Setting.ChecklistSetting targetModules = register(new Setting.ChecklistSetting(
            "targets", "Target Modules",
            "Only checked modules are disabled when Panic is ON; unchecked modules stay untouched.",
            "aim_assist", "autoclicker", "jump_reset", "instant_wtap", "no_hit_delay",
            "god_place", "no_jump_delay", "esp_2d", "hitboxes", "nametags",
            "invis_hitbox", "item_esp", "mob_esp", "reach"
    ).hint("Uncheck visual/QoL modules you want to keep running.", "Profile Cycle"));

    public final Setting.BoolSetting restoreOnUntoggle = register(new Setting.BoolSetting(
            "restore", "Restore on Untoggle",
            "Re-enables checked modules that were active before Panic when Panic turns OFF.",
            true
    ));

    public final Setting.BoolSetting closeGuiOnPanic = register(new Setting.BoolSetting(
            "close_gui", "Close GUI on Panic",
            "Closes the Slate.gg ClickGUI immediately when Panic activates.",
            true
    ));

    public final Setting.BoolSetting silentMode = register(new Setting.BoolSetting(
            "silent", "Silent Mode",
            "Suppresses status toasts when Panic triggers.",
            true
    ));

    public final Setting.BoolSetting lockWhileActive = register(new Setting.BoolSetting(
            "lock_active", "Lock Checked While Active",
            "Prevents accidental re-enabling of checked modules while Panic is active.",
            true
    ));

    private final Map<String, Boolean> snapshotStates = new HashMap<String, Boolean>();
    private boolean panicActive = false;

    public PanicModule() {
        super("panic", "Panic", Category.UTILITY,
                "Selective kill-switch that disables only the modules checked in Target Modules.\n\n" +
                "- Unchecked modules are never touched whether Panic is ON or OFF.\n" +
                "- Restore on Untoggle optionally brings back only the checked modules that were previously ON.");
    }

    public void applyPresetCombat() {
        targetModules.clear();
        for (Module m : SlateClient.get().getModules()) {
            if (m != this && m.category == Category.COMBAT) {
                targetModules.setSelected(m.id, true);
            }
        }
    }

    public void applyPresetEsp() {
        targetModules.clear();
        for (Module m : SlateClient.get().getModules()) {
            if (m != this && m.category == Category.ESP) {
                targetModules.setSelected(m.id, true);
            }
        }
    }

    public void applyPresetVisuals() {
        targetModules.clear();
        for (Module m : SlateClient.get().getModules()) {
            if (m != this && (m.category == Category.VISUALS || m.category == Category.ANIMATIONS)) {
                targetModules.setSelected(m.id, true);
            }
        }
    }

    @Override
    public void onEnable() {
        if (panicActive) return;
        panicActive = true;
        snapshotStates.clear();

        List<Module> all = SlateClient.get().getModules();
        for (int i = 0; i < all.size(); i++) {
            Module m = all.get(i);
            if (m == this) continue;
            if (!targetModules.isSelected(m.id)) continue; // Strictly ignore unchecked modules
            snapshotStates.put(m.id, Boolean.valueOf(m.isEnabled()));
            if (m.isEnabled()) {
                m.setEnabled(false);
            }
        }

        if (closeGuiOnPanic.get()) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.currentScreen != null) {
                mc.displayGuiScreen(null);
            }
        }

        if (!silentMode.get()) {
            SlateClient.get().showHudToast("Panic ON (" + snapshotStates.size() + " targeted)");
        }
    }

    @Override
    public void onDisable() {
        if (!panicActive) return;
        panicActive = false;

        if (restoreOnUntoggle.get()) {
            for (Map.Entry<String, Boolean> entry : snapshotStates.entrySet()) {
                if (!Boolean.TRUE.equals(entry.getValue())) continue;
                Module m = SlateClient.get().getModuleById(entry.getKey());
                if (m != null && targetModules.isSelected(m.id)) {
                    m.setEnabled(true);
                }
            }
        }
        snapshotStates.clear();

        if (!silentMode.get()) {
            SlateClient.get().showHudToast("Panic OFF");
        }
    }

    @Override
    public void onClientTick(Minecraft mc) {
        if (!isEnabled() || !lockWhileActive.get()) return;
        List<Module> all = SlateClient.get().getModules();
        for (int i = 0; i < all.size(); i++) {
            Module m = all.get(i);
            if (m == this) continue;
            if (targetModules.isSelected(m.id) && m.isEnabled()) {
                m.setEnabled(false);
            }
        }
    }
}

package com.slate.module.movement;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;

public class ToggleSprintModule extends Module {
    public final Setting.BoolSetting cancelWhileInvisible = register(new Setting.BoolSetting(
            "cancel_invis", "Cancel While Invisible",
            "Pauses auto-sprint when invisible so sprint particles do not expose you in Bedwars.",
            false
    ));
    public final Setting.KeybindSetting pauseKey = register(new Setting.KeybindSetting(
            "pause_key", "Pause Keybind",
            "Temporarily pauses or resumes sprint lock in-game without turning off the module.",
            0
    ));

    private boolean sprintLocked = true;

    public ToggleSprintModule() {
        super(
                "toggle_sprint",
                "Toggle Sprint",
                Category.MOVEMENT,
                "Maintains automatic sprinting whenever moving forward via native 1.8.9 Forge KeyBinding control.\n\n" +
                "- Cancel While Invisible: Hides sprint particles during invisibility rushes.\n" +
                "- Pause Keybind: Optional in-game toggle to pause sprint lock on the fly."
        );
    }

    @Override
    public void onEnable() {
        sprintLocked = true;
    }

    @Override
    public void onClientTick(Minecraft mc) {
        if (mc == null || mc.thePlayer == null) return;

        if (mc.currentScreen == null && pauseKey.getKeyCode() != 0 && SlateInput.isJustPressed(pauseKey.getKeyCode())) {
            sprintLocked = !sprintLocked;
        }

        boolean blockedByInvis = cancelWhileInvisible.get() && mc.thePlayer.isInvisible();
        int sprintCode = mc.gameSettings.keyBindSprint.getKeyCode();

        if (sprintLocked && !blockedByInvis) {
            KeyBinding.setKeyBindState(sprintCode, true);
        } else {
            boolean phys = sprintCode > 0 && Keyboard.isKeyDown(sprintCode);
            KeyBinding.setKeyBindState(sprintCode, phys);
        }
    }

    @Override
    public void onDisable() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.gameSettings != null) {
            int sprintCode = mc.gameSettings.keyBindSprint.getKeyCode();
            boolean phys = sprintCode > 0 && Keyboard.isKeyDown(sprintCode);
            KeyBinding.setKeyBindState(sprintCode, phys);
        }
    }
}

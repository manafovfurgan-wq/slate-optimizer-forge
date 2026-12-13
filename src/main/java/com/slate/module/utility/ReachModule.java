package com.slate.module.utility;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateClient;
import com.slate.core.SlateInput;
import net.minecraft.client.Minecraft;

import java.util.Locale;

public class ReachModule extends Module {
    public final Setting.NumberSetting reach = register(new Setting.NumberSetting(
            "reach", "Reach (blocks)",
            "Interaction distance in blocks. Adjustable in 0.1 steps from 3.0 to 8.0.",
            3.0D, 8.0D, 5.0D, 0.1D, ""
    ).hint("Set 3.0 for tight precision, or 6.0+ to hit from further away.", "TargetFilter"));

    public final Setting.BoolSetting affectEntities = register(new Setting.BoolSetting(
            "affect_entities", "Affect Entities",
            "Applies the reach value to entity targeting (hitting players and mobs).",
            true
    ));

    public final Setting.BoolSetting affectBlocks = register(new Setting.BoolSetting(
            "affect_blocks", "Affect Blocks",
            "Also applies the reach value to blocks. Off = blocks keep vanilla reach (5.0 creative / 4.5 survival).",
            false
    ));

    public final Setting.KeybindSetting increaseKey = register(new Setting.KeybindSetting(
            "inc_key", "Increase Keybind",
            "Press to raise reach by 0.1 while in game (unbound by default).",
            0
    ));

    public final Setting.KeybindSetting decreaseKey = register(new Setting.KeybindSetting(
            "dec_key", "Decrease Keybind",
            "Press to lower reach by 0.1 while in game (unbound by default).",
            0
    ));

    private boolean incWasDown = false;
    private boolean decWasDown = false;

    public ReachModule() {
        super("reach", "Reach", Category.UTILITY,
                "Adjustable reach in 0.1 steps (3.0 - 8.0).\n\n" +
                "- Affect Entities: the slider controls how far away you can target entities.\n" +
                "- Affect Blocks: when off (default), block reach stays vanilla so building is unaffected. When on, block targeting, breaking and placing also use the slider.\n" +
                "- Keybinds: optional in-game +/- 0.1 nudges with an on-screen toast.\n\n" +
                "Note: servers enforce their own limits, so values above ~6 may be rejected outside singleplayer.");
    }

    /** Current reach rounded to one decimal so float noise never leaks out. */
    public double getReach() {
        return Math.round(reach.get() * 10.0D) / 10.0D;
    }

    public float getReachFloat() {
        return (float) getReach();
    }

    public boolean shouldAffectEntities() {
        return affectEntities.get();
    }

    public boolean shouldAffectBlocks() {
        return affectBlocks.get();
    }

    @Override
    public String getHudSuffix() {
        return String.format(Locale.ROOT, "%.1f", getReach());
    }

    @Override
    public void onClientTick(Minecraft mc) {
        if (mc == null || mc.thePlayer == null || mc.currentScreen != null) {
            incWasDown = false;
            decWasDown = false;
            return;
        }

        boolean incDown = increaseKey.getKeyCode() != 0 && SlateInput.isBindDown(increaseKey.getKeyCode());
        boolean decDown = decreaseKey.getKeyCode() != 0 && SlateInput.isBindDown(decreaseKey.getKeyCode());

        if (incDown && !incWasDown) {
            reach.set(getReach() + 0.1D);
            toast();
        }
        if (decDown && !decWasDown) {
            reach.set(getReach() - 0.1D);
            toast();
        }

        incWasDown = incDown;
        decWasDown = decDown;
    }

    private void toast() {
        SlateClient.get().showHudToast("Reach: " + String.format(Locale.ROOT, "%.1f", getReach()));
    }
}

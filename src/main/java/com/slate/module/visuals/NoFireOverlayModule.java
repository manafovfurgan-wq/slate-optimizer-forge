package com.slate.module.visuals;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;

public class NoFireOverlayModule extends Module {
    public final Setting.BoolSetting hideCompletely = register(new Setting.BoolSetting(
            "hide", "Hide Completely",
            "Removes the first-person fire overlay entirely while burning.",
            false
    ).hint("Turn OFF to keep a subtle lowered fire bar at the bottom of your screen.", "Custom Hit Color"));

    public final Setting.NumberSetting lowerOffset = register(new Setting.NumberSetting(
            "offset", "Lower Height",
            "Pushes the first-person fire overlay downward so it never blocks your crosshair.",
            0.05D, 0.65D, 0.32D, 0.02D, ""
    ).hint("0.30 - 0.38 keeps fire visible at the very bottom without blocking PvP.", null));

    public NoFireOverlayModule() {
        super("no_fire_overlay", "NoFireOverlay", Category.VISUALS,
                "Lowers or completely hides the intrusive first-person fire overlay when burning.\n\n" +
                "- Hide Completely OFF + Lower Height ~0.32 gives the classic low-fire PvP look.");
    }
}

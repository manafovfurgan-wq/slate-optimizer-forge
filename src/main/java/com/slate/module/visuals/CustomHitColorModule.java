package com.slate.module.visuals;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;

public class CustomHitColorModule extends Module {
    public final Setting.ColorSetting hitColor = register(new Setting.ColorSetting(
            "color", "Hit Tint Color",
            "Replaces Minecraft's default red hurt flash on damaged entities.",
            0xFF4D6D, 45, false
    ).hint("Try 35-50% opacity for a clean, readable tint.", "Hitboxes, 2D Flat ESP"));

    public final Setting.BoolSetting includeSelf = register(new Setting.BoolSetting(
            "self", "Include Self (F5)",
            "Applies your custom hurt tint to your own player model in third-person.",
            true
    ));

    public CustomHitColorModule() {
        super("custom_hit_color", "Custom Hit Color", Category.VISUALS,
                "Overrides the vanilla red damage flash on entities with any custom color, opacity, or flowing Chroma RGB via RendererLivingEntity Mixin.");
    }
}

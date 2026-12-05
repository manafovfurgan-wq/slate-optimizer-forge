package com.slate.module.animations;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;

public class HeadPositionFixModule extends Module {
    public final Setting.NumberSetting speed = register(new Setting.NumberSetting(
            "speed", "Transition Speed",
            "How quickly your camera eye-height glides when sneaking and standing up.",
            4.0D, 30.0D, 14.0D, 1.0D, ""
    ).hint("12-16 recreates the classic smooth 1.7 sneak animation.", "Parallax Fix"));

    private float currentEyeHeight = 1.62F;
    private long lastUpdateNanos = 0L;

    public HeadPositionFixModule() {
        super("head_pos_fix", "1.7 Head Position Fix", Category.ANIMATIONS,
                "Smoothly interpolates your local camera eye-height between standing (1.62) and sneaking (1.54) like Minecraft 1.7 instead of 1.8.9's abrupt snap.");
    }

    public float computeSmoothEyeHeight(float targetEyeHeight) {
        long now = System.nanoTime();
        float dt = (lastUpdateNanos == 0L) ? 0.016F : Math.min(0.05F, (now - lastUpdateNanos) / 1_000_000_000.0F);
        lastUpdateNanos = now;

        // Snap immediately if sleeping or abnormal height
        if (targetEyeHeight < 1.0F) {
            currentEyeHeight = targetEyeHeight;
            return targetEyeHeight;
        }

        float factor = 1.0F - (float) Math.exp(-speed.getFloat() * dt);
        currentEyeHeight += (targetEyeHeight - currentEyeHeight) * factor;
        if (Math.abs(targetEyeHeight - currentEyeHeight) < 0.001F) {
            currentEyeHeight = targetEyeHeight;
        }
        return currentEyeHeight;
    }

    @Override
    public void onDisable() {
        currentEyeHeight = 1.62F;
        lastUpdateNanos = 0L;
    }
}

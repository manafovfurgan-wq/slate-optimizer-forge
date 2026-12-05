package com.slate.module.movement;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateCombatUtil;
import com.slate.core.SlateInput;
import com.slate.mixin.ISlateMinecraft;
import com.slate.ui.SlateFontRenderer;
import com.slate.ui.SlateRender2D;
import com.slate.ui.SlateTheme;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Mouse;

public class GodPlaceModule extends Module {
    public final Setting.ModeSetting mode = register(new Setting.ModeSetting("mode", "Placement Mode", "Blocks Only, Any Item, or Accelerate RMB.", 0, "Blocks Only", "Any Item", "Accelerate RMB"));
    public final Setting.KeybindSetting holdKey = register(new Setting.KeybindSetting("hold_key", "Hold Keybind", "Single-press-and-hold key (default MMB).", SlateInput.encodeMouseButton(2)));
    public final Setting.NumberSetting delayTicks = register(new Setting.NumberSetting("delay", "Placement Delay", "Exact rightClickDelayTimer cap in ticks (0t = fastest).", 0.0D, 4.0D, 0.0D, 1.0D, "t"));
    public final Setting.BoolSetting faceLockHud = register(new Setting.BoolSetting("face_lock", "Face-Lock Indicator", "Shows a compact FACE / LOCKED pill beneath crosshair.", true));
    public final Setting.ColorSetting indColor = register(new Setting.ColorSetting("ind_color", "Indicator Color", "Color and opacity for Face-Lock pill.", 0x5ED695, 90, false));
    public final Setting.NumberSetting indOffsetY = register(new Setting.NumberSetting("ind_y", "Indicator Offset Y", "Vertical distance below crosshair.", 8.0D, 42.0D, 14.0D, 1.0D, "px"));
    public final Setting.BoolSetting preview = addPreviewSetting("Shows the Face-Lock indicator beneath your crosshair.");

    private boolean activeThisTick = false;

    public GodPlaceModule() {
        super("god_place", "GodPlace", Category.MOVEMENT,
                "Single-press-and-hold fast block placement powered by native rightClickDelayTimer and rightClickMouse() Mixins.\n\n" +
                "Fixes the v1 double-click bug completely and includes a sleek Face-Lock crosshair pill.");
    }

    @Override
    public void onClientTick(Minecraft mc) {
        activeThisTick = false;
        if (mc == null || mc.thePlayer == null || mc.currentScreen != null || !(mc instanceof ISlateMinecraft)) return;

        int m = mode.getIndex();
        if (m == 0 && !SlateCombatUtil.isHoldingBlock(mc.thePlayer)) return;

        boolean held = (m == 2) ? Mouse.isButtonDown(1) : SlateInput.isBindDown(holdKey.getKeyCode());
        if (!held) return;

        activeThisTick = true;
        ISlateMinecraft access = (ISlateMinecraft) mc;
        int cap = delayTicks.getInt();
        if (access.slate$getRightClickDelayTimer() > cap) {
            access.slate$setRightClickDelayTimer(cap);
        }
        if (m != 2 && access.slate$getRightClickDelayTimer() <= 0) {
            access.slate$rightClickMouse();
            access.slate$setRightClickDelayTimer(cap);
        }
    }

    @Override
    public void onRender2D(Minecraft mc, int screenW, int screenH, float partialTicks) {
        boolean showPrev = preview.get();
        if (!showPrev && (!isEnabled() || !faceLockHud.get())) return;
        if (mc == null || mc.thePlayer == null) return;

        boolean validHit = SlateCombatUtil.isLookingAtBlock(mc)
                && (mode.getIndex() != 0 || SlateCombatUtil.isHoldingBlock(mc.thePlayer));
        if (!showPrev && !validHit) return;

        String face = (validHit && mc.objectMouseOver.sideHit != null)
                ? mc.objectMouseOver.sideHit.getName().toUpperCase()
                : "SIDE";
        String text = activeThisTick ? ("LOCKED  " + face) : ("FACE  " + face);

        SlateFontRenderer font = SlateFontRenderer.small();
        float tw = font.getStringWidth(text) + 14.0F;
        double x = (screenW - tw) * 0.5D;
        double y = (screenH * 0.5D) + indOffsetY.get();

        int accent = indColor.resolveRgb(0.0F);
        float a = indColor.getOpacity() / 100.0F;
        SlateRender2D.drawRoundedRect(x, y, tw, 14.0D, 4.0D, SlateTheme.withAlpha(SlateTheme.BG_WINDOW, 0.80F * a));
        SlateRender2D.drawRoundedOutline(x, y, tw, 14.0D, 4.0D, 1.0F,
                SlateTheme.withAlpha(activeThisTick ? accent : SlateTheme.BORDER_RGB, (activeThisTick ? 0.85F : 0.25F) * a));
        font.drawCenteredString(text, screenW * 0.5F, (float) (y + 3.5D),
                SlateTheme.withAlpha(activeThisTick ? accent : SlateTheme.TEXT_PRIMARY, a));
    }
}

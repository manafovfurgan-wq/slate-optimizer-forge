package com.slate.module.movement;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateCombatUtil;
import com.slate.ui.SlateClickGuiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiCommandBlock;
import net.minecraft.client.gui.GuiRepair;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenBook;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.gui.inventory.GuiEditSign;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.creativetab.CreativeTabs;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

public class InvWalkModule extends Module {
    public final Setting.BoolSetting allowJump = register(new Setting.BoolSetting("jump", "Allow Jump (Space)", "Lets you jump while inside inventories.", true));
    public final Setting.BoolSetting allowSprint = register(new Setting.BoolSetting("sprint", "Allow Sprint", "Maintains sprint while inside inventories.", true));
    public final Setting.BoolSetting allowSneak = register(new Setting.BoolSetting("sneak", "Allow Sneak", "Optional sneaking inside inventories.", false));
    public final Setting.BoolSetting arrowCamera = register(new Setting.BoolSetting("arrow_cam", "Arrow Keys Camera", "Rotate camera with Arrow keys while inventory is open.", true));
    public final Setting.NumberSetting arrowSpeed = register(new Setting.NumberSetting("arrow_spd", "Arrow Turn Speed", "Camera turn speed for Arrow keys.", 1.0D, 8.0D, 3.5D, 0.5D, ""));
    public final Setting.BoolSetting containersOnly = register(new Setting.BoolSetting("containers", "Containers Only", "Only operates in Inventory/Chests (skips ClickGUI/Pause).", false));

    private boolean drivingKeys = false;

    public InvWalkModule() {
        super("inv_walk", "InvWalk", Category.MOVEMENT,
                "Walk, jump, sprint, and rotate camera while refilling potions or organizing inventory.\n\n" +
                "Hard-guarded against Chat, Signs, Anvils, Command Blocks, Books, the creative search box, and Slate.gg text inputs. Cleanly releases all keys on disable.");
    }

    @Override
    public void onClientTick(Minecraft mc) {
        if (mc == null || mc.thePlayer == null) return;
        GuiScreen screen = mc.currentScreen;

        if (screen == null) {
            if (drivingKeys) {
                syncPhysical(mc);
                drivingKeys = false;
            }
            return;
        }

        if (isTypingScreen(screen) || (containersOnly.get() && !(screen instanceof GuiContainer))) {
            if (drivingKeys) {
                releaseAll(mc);
                drivingKeys = false;
            }
            return;
        }

        drivingKeys = true;
        applyPhysical(mc.gameSettings.keyBindForward);
        applyPhysical(mc.gameSettings.keyBindBack);
        applyPhysical(mc.gameSettings.keyBindLeft);
        applyPhysical(mc.gameSettings.keyBindRight);
        if (allowJump.get()) applyPhysical(mc.gameSettings.keyBindJump);
        if (allowSprint.get()) applyPhysical(mc.gameSettings.keyBindSprint);
        if (allowSneak.get()) applyPhysical(mc.gameSettings.keyBindSneak);

        if (arrowCamera.get()) {
            float spd = arrowSpeed.getFloat();
            float dYaw = 0.0F;
            float dPitch = 0.0F;
            if (Keyboard.isKeyDown(Keyboard.KEY_LEFT))  dYaw -= spd;
            if (Keyboard.isKeyDown(Keyboard.KEY_RIGHT)) dYaw += spd;
            if (Keyboard.isKeyDown(Keyboard.KEY_UP))    dPitch -= spd * 0.75F;
            if (Keyboard.isKeyDown(Keyboard.KEY_DOWN))  dPitch += spd * 0.75F;
            if (dYaw != 0.0F || dPitch != 0.0F) {
                SlateCombatUtil.addRotation(mc.thePlayer, dYaw, dPitch);
            }
        }
    }

    @Override
    public void onDisable() {
        drivingKeys = false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.gameSettings != null) {
            if (mc.currentScreen != null) releaseAll(mc);
            else syncPhysical(mc);
        }
    }

    private static boolean isTypingScreen(GuiScreen s) {
        if (s instanceof SlateClickGuiScreen) return SlateClickGuiScreen.isTextFocused();
        if (s instanceof GuiContainerCreative) {
            // Only the Search tab has a text box; other creative tabs are safe to walk in.
            return ((GuiContainerCreative) s).getSelectedTabIndex() == CreativeTabs.tabAllSearch.getTabIndex();
        }
        return s instanceof GuiChat || s instanceof GuiEditSign || s instanceof GuiCommandBlock
                || s instanceof GuiRepair || s instanceof GuiScreenBook;
    }

    /** Minecraft keybinds: positive = keyboard key, negative = mouse button (-100 = left click). */
    private static boolean isCodeDown(int code) {
        if (code > 0) return Keyboard.isKeyDown(code);
        if (code < 0) {
            int btn = code + 100;
            return btn >= 0 && btn < Mouse.getButtonCount() && Mouse.isButtonDown(btn);
        }
        return false;
    }

    private static void applyPhysical(KeyBinding kb) {
        int code = kb.getKeyCode();
        KeyBinding.setKeyBindState(code, isCodeDown(code));
    }

    private static void syncPhysical(Minecraft mc) {
        applyPhysical(mc.gameSettings.keyBindForward);
        applyPhysical(mc.gameSettings.keyBindBack);
        applyPhysical(mc.gameSettings.keyBindLeft);
        applyPhysical(mc.gameSettings.keyBindRight);
        applyPhysical(mc.gameSettings.keyBindJump);
        applyPhysical(mc.gameSettings.keyBindSprint);
        applyPhysical(mc.gameSettings.keyBindSneak);
    }

    private static void releaseAll(Minecraft mc) {
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), false);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindBack.getKeyCode(), false);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindLeft.getKeyCode(), false);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindRight.getKeyCode(), false);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), false);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindSprint.getKeyCode(), false);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.getKeyCode(), false);
    }
}

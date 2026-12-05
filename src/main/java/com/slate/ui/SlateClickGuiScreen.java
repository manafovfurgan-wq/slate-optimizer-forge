package com.slate.ui;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateClient;
import com.slate.core.SlateInput;
import com.slate.manager.ProfileManager;
import com.slate.mixin.ISlateEntityRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class SlateClickGuiScreen extends GuiScreen {
    private static final List<SlateWindow> WINDOWS = new ArrayList<SlateWindow>();
    private static boolean windowsInitialized = false;
    private static boolean textInputFocused = false;

    private final SpringAnim menuSpring = new SpringAnim(0.0F);
    private boolean closing = false;
    private long lastFrameNanos = 0L;
    private boolean blurShaderActive = false;
    private static final ResourceLocation BLUR_SHADER = new ResourceLocation("shaders/post/blur.json");

    // Dragging states
    private SlateWindow draggingWindow = null;
    private float dragOffsetX = 0.0F;
    private float dragOffsetY = 0.0F;

    private Setting.NumberSetting draggingSlider = null;
    private double draggingSliderX = 0.0D;
    private double draggingSliderW = 100.0D;

    private Setting.RangeSetting draggingRange = null;
    private boolean draggingRangeHigh = false;
    private double draggingRangeX = 0.0D;
    private double draggingRangeW = 100.0D;

    private Setting.ColorSetting draggingColorHue = null;
    private Setting.ColorSetting draggingColorAlpha = null;
    private double draggingColorX = 0.0D;
    private double draggingColorW = 100.0D;

    // Bottom-Middle Search Bar
    private String searchQuery = "";
    private boolean searchFocused = false;
    private int searchFilterMode = 0; // 0 = All, 1 = Mod, 2 = Set

    // Active keybind / text listening
    private Module listeningModuleBind = null;
    private Setting.KeybindSetting listeningKeySetting = null;
    private boolean listeningMenuKey = false;
    private boolean listeningProfileCycleKey = false;
    private Setting.TextSetting focusedTextSetting = null;
    private boolean creatingProfileFocused = false;
    private String newProfileName = "";

    // Allowed Items Floating Whitelist Panel
    private Setting.ItemListSetting activeItemList = null;
    private String itemListInput = "";
    private boolean itemListInputFocused = false;

    // Status toast & Detailed "i" Docs Modal
    private String statusBanner = "";
    private long statusBannerMs = 0L;
    private Module docsModalModule = null;
    private final SpringAnim docsSpring = new SpringAnim(0.0F);

    // Rich Hover Tooltip (collected during window pass, rendered last on top)
    private String tipTitle = null;
    private String tipBody = null;
    private String tipExtra = null;

    public static boolean isTextFocused() {
        return textInputFocused;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        closing = false;
        menuSpring.snap(0.0F);
        menuSpring.setTarget(1.0F);
        lastFrameNanos = System.nanoTime();
        ensureWindowsCreated();
        applyBlurShader(SlateClient.get().blurBackground);
        reflowOpenWindows(true);

        for (int i = 0; i < WINDOWS.size(); i++) {
            SlateWindow w = WINDOWS.get(i);
            w.clampToScreen(this.width, this.height);
            w.openSpring.snap(0.0F);
            w.openSpring.setTarget(w.open ? 1.0F : 0.0F);
        }
    }

    @Override
    public void onGuiClosed() {
        applyBlurShader(false);
        Keyboard.enableRepeatEvents(false);
        textInputFocused = false;
        activeItemList = null;
        saveWindowLayout();
        ProfileManager.get().saveActiveProfile();
    }

    private void applyBlurShader(boolean enable) {
        try {
            if (this.mc == null || this.mc.entityRenderer == null) return;
            if (enable && OpenGlHelper.shadersSupported && this.mc.entityRenderer instanceof ISlateEntityRenderer)

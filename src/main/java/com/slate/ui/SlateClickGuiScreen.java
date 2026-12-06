package com.slate.ui;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateClient;
import com.slate.core.SlateInput;
import com.slate.manager.MacroManager;
import com.slate.manager.ProfileManager;
import com.slate.mixin.ISlateEntityRenderer;
import com.slate.module.utility.LocalNickerModule;
import com.slate.module.utility.PanicModule;
import com.slate.ui.SlateIcons.Icon;
import com.slate.ui.widgets.SlateWidgets;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SlateClickGuiScreen extends GuiScreen {
    private static final List<SlateWindow> WINDOWS = new ArrayList<SlateWindow>();
    private static boolean windowsInitialized = false;
    private static boolean textInputFocused = false;
    private static final float[] GUI_SCALE_PRESETS = new float[]{
            0.0F, 0.75F, 1.0F, 1.25F, 1.5F, 1.75F, 2.0F, 2.25F, 2.5F
    };

    private static final ResourceLocation BLUR_SHADER = new ResourceLocation("shaders/post/blur.json");

    private final SlateMotion.Tween menuT = new SlateMotion.Tween(0.0F);
    private final SlateMotion.Tween docsT = new SlateMotion.Tween(0.0F);
    private final Map<String, SlateMotion.Tween> modEnableT = new HashMap<String, SlateMotion.Tween>();
    private final Map<String, SlateMotion.Tween> modHoverT = new HashMap<String, SlateMotion.Tween>();
    private final Map<String, SlateMotion.Tween> modExpandT = new HashMap<String, SlateMotion.Tween>();
    private final Map<String, SlateMotion.Tween> boolT = new HashMap<String, SlateMotion.Tween>();
    private final Map<String, SlateMotion.Tween> hubHoverT = new HashMap<String, SlateMotion.Tween>();

    private boolean closing = false;
    private long lastFrameNanos = 0L;
    private boolean blurShaderActive = false;

    // Drag states (in scaled UI space)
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
    private boolean draggingThemeHue = false;
    private boolean draggingThemeBri = false;
    private boolean draggingThemeSat = false;
    private double draggingColorX = 0.0D;
    private double draggingColorW = 100.0D;

    // Click-to-type numeric override
    private Setting.NumberSetting typingNumber = null;
    private Setting.RangeSetting typingRange = null;
    private String numberEditBuffer = "";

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

    // Macro window state
    private int listeningMacroIndex = -1;
    private int macroInputField = 0; // 0 = none, 1 = label, 2 = message, 3 = cooldown
    private String macroLabelInput = "";
    private String macroMsgInput = "";
    private String macroCooldownInput = "1000";

    // Allowed Items Modal
    private Setting.ItemListSetting activeItemList = null;
    private String itemListInput = "";
    private boolean itemListInputFocused = false;

    // Status toast & Module Docs Modal
    private String statusBanner = "";
    private long statusBannerMs = 0L;
    private Module docsModalModule = null;

    // Delayed Hover Tooltip (350ms delay + 100ms fade)
    private String tipKey = null;
    private String tipTitle = null;
    private String tipBody = null;
    private String tipExtra = null;
    private String lastTipKey = null;
    private long tipHoverStartMs = 0L;

    public static boolean isTextFocused() {
        return textInputFocused;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private float getUiScale() {
        float cfg = SlateClient.get().guiScale;
        if (cfg > 0.05F) return cfg;
        if (this.mc == null) return 1.0F;
        ScaledResolution sr = new ScaledResolution(this.mc);
        int sf = Math.max(1, sr.getScaleFactor());
        return Math.max(0.75F, Math.min(2.0F, 2.0F / sf));
    }

    private int uiWidth() {
        return Math.max(240, Math.round(this.width / getUiScale()));
    }

    private int uiHeight() {
        return Math.max(180, Math.round(this.height / getUiScale()));
    }

    private int toUiX(int rawMouseX) {
        return Math.round(rawMouseX / getUiScale());
    }

    private int toUiY(int rawMouseY) {
        return Math.round(rawMouseY / getUiScale());
    }

    private String formatGuiScaleLabel() {
        float cfg = SlateClient.get().guiScale;
        float eff = getUiScale();
        String effTxt = formatScaleNum(eff) + "x";
        return (cfg <= 0.05F) ? ("Auto (" + effTxt + ")") : effTxt;
    }

    private static String formatScaleNum(float v) {
        int hundredths = Math.round(v * 100.0F);
        if (hundredths % 100 == 0) return String.valueOf(hundredths / 100) + ".0";
        if (hundredths % 10 == 0) return String.format(java.util.Locale.US, "%.1f", v);
        return String.format(java.util.Locale.US, "%.2f", v);
    }

    private void cycleGuiScale(int delta) {
        float cur = SlateClient.get().guiScale;
        int idx = 0;
        float bestDiff = Float.MAX_VALUE;
        for (int i = 0; i < GUI_SCALE_PRESETS.length; i++) {
            float d = Math.abs(GUI_SCALE_PRESETS[i] - cur);
            if (d < bestDiff) {
                bestDiff = d;
                idx = i;
            }
        }
        int next = (idx + delta) % GUI_SCALE_PRESETS.length;
        if (next < 0) next += GUI_SCALE_PRESETS.length;
        SlateClient.get().guiScale = GUI_SCALE_PRESETS[next];
        clampAllWindows();
        showStatus("GUI Scale: " + formatGuiScaleLabel());
    }

    private void clampAllWindows() {
        int uw = uiWidth();
        int uh = uiHeight();
        for (int i = 0; i < WINDOWS.size(); i++) {
            WINDOWS.get(i).clampToScreen(uw, uh);
        }
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        closing = false;
        menuT.snap(0.0F);
        menuT.to(1.0F, SlateMotion.MENU_FADE_MS);
        lastFrameNanos = System.nanoTime();
        ensureWindowsCreated();
        applyBlurShader(SlateClient.get().blurBackground);
        reflowOpenWindows(true);

        int uw = uiWidth();
        int uh = uiHeight();
        for (int i = 0; i < WINDOWS.size(); i++) {
            SlateWindow w = WINDOWS.get(i);
            w.clampToScreen(uw, uh);
            w.openT.snap(0.0F);
            if (w.open) w.openT.to(1.0F, SlateMotion.WINDOW_OPEN_MS);
        }
    }

    @Override
    public void onGuiClosed() {
        applyBlurShader(false);
        Keyboard.enableRepeatEvents(false);
        SlateRender2D.setScissorScale(1.0F);
        SlateRender2D.resetScissor();
        textInputFocused = false;
        clearTransientFocus();
        saveWindowLayout();
        ProfileManager.get().saveActiveProfile();
        MacroManager.get().save();
    }

    private void clearTransientFocus() {
        activeItemList = null;
        docsModalModule = null;
        searchFocused = false;
        focusedTextSetting = null;
        creatingProfileFocused = false;
        macroInputField = 0;
        itemListInputFocused = false;
        typingNumber = null;
        typingRange = null;
        listeningModuleBind = null;
        listeningKeySetting = null;
        listeningMenuKey = false;
        listeningProfileCycleKey = false;
        listeningMacroIndex = -1;
    }

    private void applyBlurShader(boolean enable) {
        try {
            if (this.mc == null || this.mc.entityRenderer == null) return;
            if (enable && OpenGlHelper.shadersSupported && this.mc.entityRenderer instanceof ISlateEntityRenderer) {
                if (!blurShaderActive) {
                    ((ISlateEntityRenderer) this.mc.entityRenderer).slate$loadShader(BLUR_SHADER);
                    blurShaderActive = true;
                }
            } else if (!enable && blurShaderActive) {
                this.mc.entityRenderer.stopUseShader();
                blurShaderActive = false;
            }
        } catch (Throwable ignored) {
            blurShaderActive = false;
        }
    }

    private void requestClose() {
        if (closing) return;
        closing = true;
        menuT.to(0.0F, SlateMotion.WINDOW_CLOSE_MS);
        clearTransientFocus();
    }

    private void ensureWindowsCreated() {
        if (windowsInitialized) return;
        windowsInitialized = true;
        WINDOWS.clear();

        WINDOWS.add(new SlateWindow("hub", "SLATE", SlateWindow.Kind.MASTER_HUB, null,
                SlateMetrics.MARGIN_X, SlateMetrics.MARGIN_Y, SlateMetrics.HUB_W, 300.0F, true));

        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            Category c = cats[i];
            WINDOWS.add(new SlateWindow("cat_" + c.name().toLowerCase(), c.displayName, SlateWindow.Kind.CATEGORY, c,
                    SlateMetrics.MARGIN_X + SlateMetrics.HUB_W + SlateMetrics.GAP, SlateMetrics.MARGIN_Y,
                    SlateMetrics.PANEL_W, 270.0F, false));
        }

        WINDOWS.add(new SlateWindow("profiles", "Profiles", SlateWindow.Kind.PROFILES, null, 130.0F, SlateMetrics.MARGIN_Y, 122.0F, 240.0F, false));
        WINDOWS.add(new SlateWindow("macros", "Macros", SlateWindow.Kind.MACROS, null, 130.0F, SlateMetrics.MARGIN_Y, 132.0F, 250.0F, false));
        WINDOWS.add(new SlateWindow("ui_theme", "UI & Theme", SlateWindow.Kind.UI_THEME, null, 130.0F, SlateMetrics.MARGIN_Y, 136.0F, 270.0F, false));
        WINDOWS.add(new SlateWindow("credits", "Credits", SlateWindow.Kind.CREDITS, null, 130.0F, SlateMetrics.MARGIN_Y, 118.0F, 120.0F, false));

        if (SlateClient.get().rememberWindowPositions) {
            for (int i = 0; i < WINDOWS.size(); i++) {
                SlateWindow w = WINDOWS.get(i);
                int[] saved = ProfileManager.get().windowStates.get(w.id);
                if (saved != null && saved.length >= 3) {
                    w.snapPosition(saved[0], saved[1]);
                    if (w.kind != SlateWindow.Kind.MASTER_HUB) {
                        w.open = (saved[2] == 1);
                    }
                }
            }
        }
    }

    private void reflowOpenWindows(boolean snapNow) {
        SlateWindow hub = getWindowById("hub");
        int uw = uiWidth();
        float startX = (hub != null) ? (hub.x + hub.width + SlateMetrics.GAP) : (SlateMetrics.MARGIN_X + SlateMetrics.HUB_W + SlateMetrics.GAP);
        float curX = startX;
        float curY = SlateMetrics.MARGIN_Y;
        float maxRowH = 0.0F;

        for (int i = 0; i < WINDOWS.size(); i++) {
            SlateWindow w = WINDOWS.get(i);
            if (w.kind == SlateWindow.Kind.MASTER_HUB || !w.open || w.manuallyPositioned) continue;

            if (curX + w.width > uw - SlateMetrics.MARGIN_X && curX > startX) {
                curX = startX;
                curY += Math.max(96.0F, maxRowH) + SlateMetrics.GAP;
                maxRowH = 0.0F;
            }

            if (snapNow || w.openT.get() < 0.05F) w.snapPosition(curX, curY);
            else w.glideTo(curX, curY);

            curX += w.width + SlateMetrics.GAP;
            float estH = Math.min(w.maxHeight, computeWindowContentHeight(w)) + SlateMetrics.HEADER_H + 4.0F;
            if (estH > maxRowH) maxRowH = estH;
        }
    }

    private void sortAllWindows() {
        SlateWindow hub = getWindowById("hub");
        if (hub != null) {
            hub.manuallyPositioned = false;
            hub.glideTo(SlateMetrics.MARGIN_X, SlateMetrics.MARGIN_Y);
        }
        for (int i = 0; i < WINDOWS.size(); i++) {
            WINDOWS.get(i).manuallyPositioned = false;
        }
        reflowOpenWindows(false);
        showStatus("Windows aligned");
    }

    private void toggleWindow(SlateWindow w) {
        if (w == null) return;
        w.setOpen(!w.open);
        if (w.open) w.manuallyPositioned = false;
        reflowOpenWindows(false);
    }

    private void saveWindowLayout() {
        if (!SlateClient.get().rememberWindowPositions) return;
        for (int i = 0; i < WINDOWS.size(); i++) {
            SlateWindow w = WINDOWS.get(i);
            ProfileManager.get().windowStates.put(w.id, new int[]{
                    Math.round(w.x), Math.round(w.y), w.open ? 1 : 0
            });
        }
    }

    private void showStatus(String msg) {
        this.statusBanner = msg;
        this.statusBannerMs = System.currentTimeMillis();
    }

    private void setTooltip(String key, String title, String body, String extra) {
        if (!SlateClient.get().showTooltips) return;
        this.tipKey = key;
        this.tipTitle = title;
        this.tipBody = body;
        this.tipExtra = extra;
    }

    private SlateWindow getWindowById(String id) {
        for (int i = 0; i < WINDOWS.size(); i++) {
            if (WINDOWS.get(i).id.equals(id)) return WINDOWS.get(i);
        }
        return null;
    }

    private SlateMotion.Tween tweenFor(Map<String, SlateMotion.Tween> map, String key, float init) {
        SlateMotion.Tween t = map.get(key);
        if (t == null) {
            t = new SlateMotion.Tween(init);
            map.put(key, t);
        }
        return t;
    }

    private static String fitInputText(SlateFontRenderer font, String raw, float maxW, boolean focused) {
        if (raw == null || raw.isEmpty()) return "";
        if (font.getStringWidth(raw) <= maxW) return raw;
        if (focused) {
            // Keep tail visible while typing so cursor stays inside box
            int start = raw.length();
            while (start > 0 && font.getStringWidth(raw.substring(start - 1)) <= maxW) {
                start--;
            }
            return raw.substring(start);
        }
        return font.trimToWidth(raw, maxW);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.nanoTime();
        float dt = (lastFrameNanos == 0L) ? 0.016F : Math.min(0.05F, (now - lastFrameNanos) / 1_000_000_000.0F);
        lastFrameNanos = now;

        SlateTheme.syncFromClient();

        tipKey = null;
        tipTitle = null;
        tipBody = null;
        tipExtra = null;

        textInputFocused = searchFocused || focusedTextSetting != null || creatingProfileFocused
                || itemListInputFocused || macroInputField != 0 || typingNumber != null || typingRange != null;

        float p = menuT.update(dt);
        if (closing && p <= 0.02F) {
            this.mc.displayGuiScreen(null);
            return;
        }

        float scale = getUiScale();
        int uw = uiWidth();
        int uh = uiHeight();
        int umx = toUiX(mouseX);
        int umy = toUiY(mouseY);

        if (draggingWindow != null) {
            draggingWindow.snapPosition(umx - dragOffsetX, umy - dragOffsetY);
            draggingWindow.clampToScreen(uw, uh);
        }
        if (draggingSlider != null) {
            float pct = SlateWidgets.pctFromMouse(umx, draggingSliderX, draggingSliderW);
            draggingSlider.set(draggingSlider.min + pct * (draggingSlider.max - draggingSlider.min));
        }
        if (draggingRange != null) {
            float pct = SlateWidgets.dualPctFromMouse(umx, draggingRangeX, draggingRangeW);
            double val = draggingRange.min + pct * (draggingRange.max - draggingRange.min);
            if (draggingRangeHigh) draggingRange.setHigh(val);
            else draggingRange.setLow(val);
        }
        if (draggingColorHue != null) {
            draggingColorHue.setHue(SlateWidgets.pctFromMouse(umx, draggingColorX, draggingColorW));
        }
        if (draggingColorAlpha != null) {
            draggingColorAlpha.setOpacity(Math.round(SlateWidgets.pctFromMouse(umx, draggingColorX, draggingColorW) * 100.0F));
        }
        if (draggingThemeHue) {
            SlateClient c = SlateClient.get();
            c.chromaActiveAccent = false;
            c.themeMonochrome = false;
            c.themeHue = SlateWidgets.pctFromMouse(umx, draggingColorX, draggingColorW);
            SlateTheme.syncFromClient();
        }
        if (draggingThemeBri) {
            SlateClient c = SlateClient.get();
            c.chromaActiveAccent = false;
            c.themeMonochrome = false;
            float pct = SlateWidgets.pctFromMouse(umx, draggingColorX, draggingColorW);
            c.themeBrightness = 0.35F + pct * 0.65F;
            SlateTheme.syncFromClient();
        }
        if (draggingThemeSat) {
            SlateClient c = SlateClient.get();
            c.chromaActiveAccent = false;
            c.themeMonochrome = false;
            c.themeSaturation = SlateWidgets.pctFromMouse(umx, draggingColorX, draggingColorW);
            SlateTheme.syncFromClient();
        }

        docsT.to(docsModalModule != null ? 1.0F : 0.0F, SlateMotion.POPOVER_MS);
        float docsP = docsT.update(dt);

        SlateWidgets.backdropVeil(this.width, this.height, p);

        SlateRender2D.resetScissor();
        SlateRender2D.setScissorScale(scale);
        GlStateManager.pushMatrix();
        GlStateManager.scale(scale, scale, 1.0F);

        for (int i = 0; i < WINDOWS.size(); i++) {
            SlateWindow w = WINDOWS.get(i);
            if (w != draggingWindow) {
                w.x = w.xT.update(dt);
                w.y = w.yT.update(dt);
            }
            float wp = w.openT.update(dt);
            float combined = wp * p;
            if (combined <= 0.02F) continue;
            renderWindow(w, combined, dt, umx, umy, uw, uh);
        }

        renderBottomSearchBar(p, umx, umy, uw, uh);

        if (activeItemList != null) {
            renderItemListModal(activeItemList, p, umx, umy, uw, uh);
        }

        if (!statusBanner.isEmpty() && System.currentTimeMillis() - statusBannerMs < (long) SlateMotion.TOAST_MS) {
            SlateFontRenderer small = SlateFontRenderer.small();
            float tw = small.getStringWidth(statusBanner) + 16.0F;
            double tx = SlateWidgets.snap((uw - tw) * 0.5D);
            double ty = 8.0D;
            SlateRender2D.drawRoundedRect(tx, ty, tw, 16.0D, SlateTheme.CORNER_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_WINDOW, 0.96F * p));
            SlateRender2D.drawRoundedOutline(tx, ty, tw, 16.0D, SlateTheme.CORNER_RADIUS, SlateTheme.BORDER_WIDTH, SlateTheme.withAlpha(SlateTheme.accent, 0.45F * p));
            small.drawCenteredString(statusBanner, (float) (tx + tw * 0.5D), small.centerY((float) ty, 16.0F), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, p));
        }

        if (docsP > 0.02F && docsModalModule != null) {
            renderDocsModal(docsModalModule, docsP * p, umx, umy, uw, uh);
        }

        boolean draggingAny = draggingWindow != null || draggingSlider != null || draggingRange != null
                || draggingColorHue != null || draggingColorAlpha != null
                || draggingThemeHue || draggingThemeBri || draggingThemeSat;
        if (tipKey != null && !draggingAny && docsModalModule == null && activeItemList == null) {
            long nowMs = System.currentTimeMillis();
            if (!tipKey.equals(lastTipKey)) {
                lastTipKey = tipKey;
                tipHoverStartMs = nowMs;
            }
            long elapsed = nowMs - tipHoverStartMs;
            if (elapsed >= (long) SlateMotion.TOOLTIP_DELAY_MS) {
                float fade = Math.min(1.0F, (elapsed - SlateMotion.TOOLTIP_DELAY_MS) / SlateMotion.TOOLTIP_FADE_MS);
                renderHoverTooltip(umx, umy, fade * p, uw, uh);
            }
        } else {
            lastTipKey = null;
        }

        GlStateManager.popMatrix();
        SlateRender2D.setScissorScale(1.0F);
        SlateRender2D.resetScissor();
    }

    private void renderWindow(SlateWindow w, float progress, float dt, int mx, int my, int uw, int uh) {
        float alpha = progress;
        float slideY = 4.0F * (1.0F - progress);

        float contentH = computeWindowContentHeight(w);
        float maxBodyH = Math.min(w.maxHeight, Math.max(60.0F, uh - SlateMetrics.HEADER_H - 44.0F));
        float visibleBodyH = Math.min(maxBodyH, contentH);
        w.maxScroll = Math.max(0.0F, contentH - visibleBodyH);
        if (w.scrollOffset > w.maxScroll) w.scrollOffset = w.maxScroll;
        if (w.scrollOffset < 0.0F) w.scrollOffset = 0.0F;

        float totalH = SlateMetrics.HEADER_H + visibleBodyH;
        w.lastRenderedHeight = totalH;

        double wx = SlateWidgets.snap(w.x);
        double wy = SlateWidgets.snap(w.y + slideY);

        SlateWidgets.panelBody(wx, wy, w.width, totalH, alpha);

        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer small = SlateFontRenderer.small();
        boolean closeHover = SlateWidgets.hitClose(mx, my, wx, wy, w.width);

        if (w.kind == SlateWindow.Kind.MASTER_HUB) {
            renderMasterHubHeader(bold, small, wx, wy, w.width, alpha);
        } else {
            Icon icon = (w.kind == SlateWindow.Kind.CATEGORY && w.category != null)
                    ? SlateIcons.forCategory(w.category.displayName)
                    : null;
            SlateWidgets.panelHeader(bold, wx, wy, w.width, w.title, icon, closeHover, true, alpha);
        }

        SlateRender2D.enableScissor(this.mc, wx, wy + SlateMetrics.HEADER_H, w.width, visibleBodyH);

        double curY = SlateWidgets.snap(wy + SlateMetrics.HEADER_H - w.scrollOffset);
        if (w.kind == SlateWindow.Kind.MASTER_HUB) renderMasterHubBody(w, wx, curY, alpha, dt, mx, my);
        else if (w.kind == SlateWindow.Kind.CATEGORY) renderCategoryBody(w, wx, curY, alpha, dt, mx, my);
        else if (w.kind == SlateWindow.Kind.PROFILES) renderProfilesBody(w, wx, curY, alpha, mx, my);
        else if (w.kind == SlateWindow.Kind.MACROS) renderMacrosBody(w, wx, curY, alpha, mx, my);
        else if (w.kind == SlateWindow.Kind.UI_THEME) renderUiThemeBody(w, wx, curY, alpha, dt, mx, my);
        else if (w.kind == SlateWindow.Kind.CREDITS) renderCreditsBody(w, wx, curY, alpha);

        SlateRender2D.disableScissor();
    }

    private void renderMasterHubHeader(SlateFontRenderer bold, SlateFontRenderer small, double x, double y, double w, float alpha) {
        double h = SlateMetrics.HEADER_H;
        int bg = SlateTheme.withAlpha(SlateTheme.BG_HEADER, alpha);
        SlateRender2D.drawRoundedRect(x, y, w, h, SlateTheme.CORNER_RADIUS, bg);
        SlateRender2D.drawRect(x, y + h - SlateTheme.CORNER_RADIUS, w, SlateTheme.CORNER_RADIUS, bg);

        double tx = x + SlateMetrics.PAD_X;
        bold.drawString("SLATE", (float) tx, bold.centerY((float) y, (float) h), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));

        String ver = "v1.0";
        double vx = tx + bold.getStringWidth("SLATE") + 4.0D;
        double vw = small.getStringWidth(ver) + 6.0D;
        double vh = 9.5D;
        SlateRender2D.drawRoundedRect(vx, y + (h - vh) * 0.5D, vw, vh, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        small.drawCenteredString(ver, (float) (vx + vw * 0.5D), small.centerY((float) (y + (h - vh) * 0.5D), (float) vh),
                SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));

        String prof = small.trimToWidth(ProfileManager.get().getActiveProfile(), 34.0F);
        double pw = small.getStringWidth(prof) + 7.0D;
        double px = x + w - SlateMetrics.PAD_X - pw;
        SlateRender2D.drawRoundedRect(px, y + (h - vh) * 0.5D, pw, vh, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        small.drawCenteredString(prof, (float) (px + pw * 0.5D), small.centerY((float) (y + (h - vh) * 0.5D), (float) vh),
                SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
    }

    private void renderMasterHubBody(SlateWindow w, double wx, double startY, float alpha, float dt, int mx, int my) {
        double y = startY;
        SlateFontRenderer font = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();

        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            Category c = cats[i];
            SlateWindow cw = getWindowById("cat_" + c.name().toLowerCase());
            boolean isOpen = cw != null && cw.open;
            int enabledCount = SlateClient.get().countEnabledInCategory(c);
            boolean hov = SlateWidgets.inside(mx, my, wx, y, w.width, SlateMetrics.ROW_H);

            SlateMotion.Tween hT = tweenFor(hubHoverT, "cat_" + c.name(), 0.0F);
            hT.to(hov ? 1.0F : 0.0F, SlateMotion.HOVER_MS);
            SlateWidgets.hubRow(font, small, wx, y, w.width, c.displayName, enabledCount, isOpen, hT.update(dt), alpha);
            y += SlateMetrics.ROW_H;
        }

        SlateWidgets.divider(wx + SlateMetrics.PAD_X, y + 3.0D, w.width - SlateMetrics.PAD_X * 2.0D, alpha);
        y += 7.0D;
        small.drawString("OTHER", (float) (wx + SlateMetrics.PAD_X), (float) y, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
        y += 11.0D;

        String[][] mgmt = new String[][]{
                {"profiles", "Profiles"},
                {"macros", "Macros"},
                {"ui_theme", "UI & Theme"},
                {"credits", "Credits"}
        };
        for (int i = 0; i < mgmt.length; i++) {
            SlateWindow mw = getWindowById(mgmt[i][0]);
            boolean isOpen = mw != null && mw.open;
            boolean hov = SlateWidgets.inside(mx, my, wx, y, w.width, SlateMetrics.ROW_H);

            SlateMotion.Tween hT = tweenFor(hubHoverT, "mgmt_" + mgmt[i][0], 0.0F);
            hT.to(hov ? 1.0F : 0.0F, SlateMotion.HOVER_MS);
            float hv = hT.update(dt);

            if (hv > 0.01F) {
                SlateRender2D.drawRect(wx, y, w.width, SlateMetrics.ROW_H, SlateTheme.withAlpha(SlateTheme.BG_HOVER, hv * alpha));
            }
            int col = SlateTheme.lerpRgb(SlateTheme.TEXT_SECONDARY, SlateTheme.TEXT_PRIMARY, Math.max(hv, isOpen ? 0.55F : 0.0F));
            font.drawString(mgmt[i][1], (float) (wx + SlateMetrics.PAD_X), font.centerY((float) y, SlateMetrics.ROW_H),
                    SlateTheme.withAlpha(col, alpha));

            double rx = wx + w.width - SlateMetrics.PAD_X - 3.0D;
            if (isOpen) {
                SlateRender2D.drawRect(rx - 2.5D, y + SlateMetrics.ROW_H * 0.5D - 0.25D, 5.0D, 0.5D,
                        SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            } else {
                SlateIcons.draw(Icon.CHEVRON_RIGHT, rx, y + SlateMetrics.ROW_H * 0.5D, 5.0D, 0.5F,
                        SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            }
            y += SlateMetrics.ROW_H;
        }
    }

    private void renderCategoryBody(SlateWindow w, double wx, double startY, float alpha, float dt, int mx, int my) {
        List<Module> mods = SlateClient.get().getModulesByCategory(w.category);
        SlateFontRenderer font = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();

        if (mods.isEmpty()) {
            small.drawCenteredString("No modules", (float) (wx + w.width * 0.5D), (float) (startY + 8.0D),
                    SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            return;
        }

        double y = startY;
        float maxNameW = w.width - SlateMetrics.PAD_X * 2.0F - 12.0F;
        for (int i = 0; i < mods.size(); i++) {
            Module m = mods.get(i);
            boolean hov = SlateWidgets.inside(mx, my, wx, y, w.width, SlateMetrics.ROW_H);

            SlateMotion.Tween enT = tweenFor(modEnableT, m.id, m.isEnabled() ? 1.0F : 0.0F);
            enT.to(m.isEnabled() ? 1.0F : 0.0F, SlateMotion.TOGGLE_MS);
            float en = enT.update(dt);

            SlateMotion.Tween hvT = tweenFor(modHoverT, m.id, 0.0F);
            hvT.to(hov ? 1.0F : 0.0F, SlateMotion.HOVER_MS);
            float hv = hvT.update(dt);

            SlateMotion.Tween exT = tweenFor(modExpandT, m.id, m.expanded ? 1.0F : 0.0F);
            exT.to(m.expanded ? 1.0F : 0.0F, SlateMotion.DRAWER_MS);
            float ex = exT.update(dt);

            String displayName = font.trimToWidth(m.name, maxNameW);
            SlateWidgets.moduleRow(font, wx, SlateWidgets.snap(y), w.width, displayName, en, hv, alpha);
            y += SlateMetrics.ROW_H;

            if (ex > 0.002F) {
                double fullH = computeModuleDrawerHeight(m);
                double vis = SlateWidgets.beginDrawer(this.mc, wx, SlateWidgets.snap(y), w.width, fullH, ex, alpha);
                renderModuleDrawerContents(m, wx + SlateMetrics.DRAWER_PAD_X, SlateWidgets.snap(y + SlateMetrics.DRAWER_PAD_TOP),
                        w.width - SlateMetrics.DRAWER_PAD_X * 2.0D, alpha * Math.min(1.0F, ex * 1.4F), dt, mx, my);
                SlateWidgets.endDrawer();
                y += vis;
            }
        }
    }

    private void renderModuleDrawerContents(Module m, double x, double startY, double width, float alpha, float dt, int mx, int my) {
        double y = startY;
        SlateFontRenderer small = SlateFontRenderer.small();
        boolean blink = ((System.currentTimeMillis() / 500L) % 2L == 0L);

        String bindTxt = (listeningModuleBind == m) ? "Listening..." : ("Bind: " + SlateInput.getBindName(m.getKeyCode()));
        SlateWidgets.drawerToolbar(small, x, y, width, bindTxt, m.isFavorite(), m.isLegitMode(), alpha);
        if (SlateWidgets.hitBind(mx, my, small, x, y, bindTxt)) {
            setTooltip("bind_" + m.id, "Module Keybind", "Click to assign a key or mouse button to toggle " + m.name + ".", "Right-click to clear.");
        } else if (SlateWidgets.hitStar(mx, my, x, y, width)) {
            setTooltip("star_" + m.id, "Favorite Pin", "Pins " + m.name + " to the top of its category.", null);
        } else if (m.hasLegitPreset() && SlateWidgets.hitShield(mx, my, x, y, width)) {
            setTooltip("legit_" + m.id, "Legit Mode", m.isLegitMode() ? "ON: Safe preset active." : "OFF: Click to apply tested legit settings.", "Toggling OFF restores custom values.");
        } else if (SlateWidgets.hitInfo(mx, my, x, y, width)) {
            setTooltip("docs_" + m.id, "Module Docs", "Open documentation for " + m.name + ".", null);
        }
        y += SlateMetrics.TOOLBAR_H;

        List<Setting> list = m.getSettings();
        for (int i = 0; i < list.size(); i++) {
            Setting s = list.get(i);
            String sKey = m.id + ":" + s.name + ":" + i;

            if (s instanceof Setting.BoolSetting) {
                Setting.BoolSetting bs = (Setting.BoolSetting) s;
                if (SlateWidgets.hitToggleRow(mx, my, x, y, width)) {
                    setTooltip(sKey, bs.name, bs.description, formatHints(bs, null));
                }
                SlateMotion.Tween bt = tweenFor(boolT, sKey, bs.get() ? 1.0F : 0.0F);
                bt.to(bs.get() ? 1.0F : 0.0F, SlateMotion.TOGGLE_MS);
                SlateWidgets.toggleRow(small, x, y, width, small.trimToWidth(bs.name, (float) (width - 20.0D)), bt.update(dt), alpha);
                y += SlateMetrics.TOGGLE_ROW_H;

            } else if (s instanceof Setting.NumberSetting) {
                Setting.NumberSetting ns = (Setting.NumberSetting) s;
                if (SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.SINGLE_H)) {
                    setTooltip(sKey, ns.name, ns.description, formatHints(ns, "Click value to type an exact number."));
                }
                float pct = (float) ((ns.get() - ns.min) / Math.max(0.0001D, ns.max - ns.min));
                String valStr = (typingNumber == ns) ? (numberEditBuffer + (blink ? "|" : "")) : ns.formatValue();
                SlateWidgets.singleSlider(small, x, y, width,
                        small.trimToWidth(ns.name, (float) Math.max(18.0D, width - small.getStringWidth(valStr) - 6.0D)),
                        valStr, Math.max(0.0F, Math.min(1.0F, pct)), alpha);
                y += SlateMetrics.SINGLE_H;

            } else if (s instanceof Setting.RangeSetting) {
                Setting.RangeSetting rs = (Setting.RangeSetting) s;
                if (SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.DUAL_H)) {
                    setTooltip(sKey, rs.name, rs.description, formatHints(rs, "Drag > or < thumbs to set Min - Max."));
                }
                String rangeTxt = (typingRange == rs)
                        ? (numberEditBuffer + (blink ? "|" : ""))
                        : (rs.formatNum(rs.getLow()) + " - " + rs.formatNum(rs.getHigh()));
                float lo = (float) ((rs.getLow() - rs.min) / Math.max(0.0001D, rs.max - rs.min));
                float hi = (float) ((rs.getHigh() - rs.min) / Math.max(0.0001D, rs.max - rs.min));
                SlateWidgets.dualSlider(small, x, y, width,
                        small.trimToWidth(rs.name, (float) Math.max(16.0D, width - small.getStringWidth(rangeTxt) - 6.0D)),
                        rangeTxt, Math.max(0.0F, Math.min(1.0F, lo)), Math.max(0.0F, Math.min(1.0F, hi)), alpha);
                y += SlateMetrics.DUAL_H;

            } else if (s instanceof Setting.ModeSetting) {
                Setting.ModeSetting ms = (Setting.ModeSetting) s;
                if (SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.DROPDOWN_H)) {
                    setTooltip(sKey, ms.name, ms.description, formatHints(ms, "LMB: dropdown | RMB: quick-cycle."));
                }
                // Trim both value and label cleanly so they never collide inside compact panels
                double innerW = Math.max(24.0D, width - 22.0D);
                String modeVal = small.trimToWidth(ms.getMode(), (float) (innerW * 0.56D));
                float valW = small.getStringWidth(modeVal);
                String lbl = small.trimToWidth(ms.name, (float) Math.max(14.0D, innerW - valW - 4.0D));
                SlateWidgets.dropdown(small, x, y, width, lbl, modeVal, alpha);
                y += SlateMetrics.DROPDOWN_H;
                if (ms.dropdownOpen) {
                    for (int k = 0; k < ms.modes.size(); k++) {
                        boolean mHov = SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.DROPDOWN_OPT_H);
                        SlateWidgets.dropdownOption(small, x, y, width, small.trimToWidth(ms.modes.get(k), (float) (width - 10.0D)),
                                k == ms.getIndex(), mHov, alpha);
                        y += SlateMetrics.DROPDOWN_OPT_H;
                    }
                    y += 2.0D;
                }

            } else if (s instanceof Setting.ColorSetting) {
                Setting.ColorSetting cs = (Setting.ColorSetting) s;
                if (SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.COLOR_H)) {
                    setTooltip(sKey, cs.name, cs.description, formatHints(cs, "Swatch LMB: White | RMB: Chroma."));
                }
                String tag = cs.isChroma() ? "RGB" : (cs.isPureWhite() ? "WHT" : (cs.getOpacity() + "%"));
                SlateWidgets.colorSlider(small, x, y, width,
                        small.trimToWidth(cs.name, (float) Math.max(20.0D, width - 36.0D)),
                        tag, cs.resolveRgb(0.0F), cs.getHue(), cs.getOpacity() / 100.0F, cs.isChroma(), alpha);
                y += SlateMetrics.COLOR_H;

            } else if (s instanceof Setting.KeybindSetting) {
                Setting.KeybindSetting ks = (Setting.KeybindSetting) s;
                if (SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.TOGGLE_ROW_H)) {
                    setTooltip(sKey, ks.name, ks.description, formatHints(ks, "Right-click to clear bind."));
                }
                small.drawString(small.trimToWidth(ks.name, (float) (width - 34.0D)), (float) x,
                        small.centerY((float) y, SlateMetrics.TOGGLE_ROW_H), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                String kt = (listeningKeySetting == ks) ? "..." : SlateInput.getBindName(ks.getKeyCode());
                small.drawString(kt, (float) (x + width - small.getStringWidth(kt)),
                        small.centerY((float) y, SlateMetrics.TOGGLE_ROW_H),
                        SlateTheme.withAlpha(listeningKeySetting == ks ? SlateTheme.accent : SlateTheme.TEXT_PRIMARY, alpha));
                y += SlateMetrics.TOGGLE_ROW_H;

            } else if (s instanceof Setting.TextSetting) {
                Setting.TextSetting ts = (Setting.TextSetting) s;
                if (SlateWidgets.inside(mx, my, x, y, width, 26.0D)) {
                    setTooltip(sKey, ts.name, ts.description, formatHints(ts, null));
                }
                small.drawString(ts.name, (float) x, (float) (y + 1.0D), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
                boolean isFoc = (focusedTextSetting == ts);
                String fitted = fitInputText(small, ts.get(), (float) (width - 11.0D), isFoc);
                SlateWidgets.inputBox(small, x, y + 10.0D, width, 15.0D, fitted, "Empty...", isFoc, blink, alpha);
                y += 27.0D;

            } else if (s instanceof Setting.ItemListSetting) {
                Setting.ItemListSetting ils = (Setting.ItemListSetting) s;
                boolean hov = SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.CARD_H);
                if (hov) setTooltip(sKey, ils.name, ils.description, formatHints(ils, "Click to edit item whitelist."));
                SlateWidgets.allowedItemsCard(small, x, y, width, ils.size(), ils.getPreviewSummary(), hov, alpha);
                y += SlateMetrics.CARD_H + 2.0D;

            } else if (s instanceof Setting.ChecklistSetting) {
                y += 2.0D;
            }
        }

        if (m instanceof LocalNickerModule) {
            double half = (width - 4.0D) * 0.5D;
            boolean hRnd = SlateWidgets.inside(mx, my, x, y, half, SlateMetrics.PRESET_BTN_H);
            boolean hClr = SlateWidgets.inside(mx, my, x + half + 4.0D, y, half, SlateMetrics.PRESET_BTN_H);
            SlateWidgets.microButton(small, x, y, half, SlateMetrics.PRESET_BTN_H, "Random Nick", SlateTheme.accent, hRnd, alpha);
            SlateWidgets.microButton(small, x + half + 4.0D, y, half, SlateMetrics.PRESET_BTN_H, "Clear Aliases", SlateTheme.TEXT_SECONDARY, hClr, alpha);
            y += SlateMetrics.PRESET_BTN_H + 3.0D;
        } else if (m instanceof PanicModule) {
            PanicModule pm = (PanicModule) m;
            double qw = (width - 6.0D) / 4.0D;
            String[] presets = new String[]{"Combat", "ESP", "Vis", "Clear"};
            for (int pIdx = 0; pIdx < presets.length; pIdx++) {
                double bx = x + pIdx * (qw + 2.0D);
                boolean hB = SlateWidgets.inside(mx, my, bx, y, qw, SlateMetrics.PRESET_BTN_H);
                SlateWidgets.microButton(small, bx, y, qw, SlateMetrics.PRESET_BTN_H, presets[pIdx], SlateTheme.TEXT_SECONDARY, hB, alpha);
            }
            y += SlateMetrics.PRESET_BTN_H + 3.0D;

            List<Module> reg = SlateClient.get().getModules();
            for (int rIdx = 0; rIdx < reg.size(); rIdx++) {
                Module target = reg.get(rIdx);
                if (target == pm) continue;
                SlateWidgets.checkRow(small, x, y, width, small.trimToWidth(target.name, (float) (width - 14.0D)),
                        pm.targetModules.isSelected(target.id), alpha);
                y += SlateMetrics.CHECK_ROW_H;
            }
            y += 2.0D;
        }

        boolean hoverRst = SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.FOOTER_H);
        SlateWidgets.resetDefaults(small, x, y, width, hoverRst, alpha);
    }

    private void renderProfilesBody(SlateWindow w, double wx, double startY, float alpha, int mx, int my) {
        double y = startY;
        SlateFontRenderer font = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();
        List<String> profiles = ProfileManager.get().listProfiles();
        String active = ProfileManager.get().getActiveProfile();
        boolean blink = ((System.currentTimeMillis() / 500L) % 2L == 0L);

        for (int i = 0; i < profiles.size(); i++) {
            String name = profiles.get(i);
            boolean isAct = name.equalsIgnoreCase(active);
            boolean hov = SlateWidgets.inside(mx, my, wx, y, w.width, SlateMetrics.ROW_H);
            int bg = isAct ? SlateTheme.accent : (hov ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE);
            SlateRender2D.drawRect(wx, y, w.width, SlateMetrics.ROW_H, SlateTheme.withAlpha(bg, alpha));
            int txtCol = isAct ? SlateTheme.onAccent : (hov ? SlateTheme.TEXT_HOVER : SlateTheme.TEXT_SECONDARY);
            font.drawString(font.trimToWidth(name, w.width - 38.0F), (float) (wx + SlateMetrics.PAD_X),
                    font.centerY((float) y, SlateMetrics.ROW_H), SlateTheme.withAlpha(txtCol, alpha));

            if (isAct) {
                small.drawString("active", (float) (wx + w.width - SlateMetrics.PAD_X - small.getStringWidth("active")),
                        small.centerY((float) y, SlateMetrics.ROW_H), SlateTheme.withAlpha(SlateTheme.onAccent, 0.85F * alpha));
            } else if (!"Default".equalsIgnoreCase(name)) {
                boolean hDel = SlateWidgets.inside(mx, my, wx + w.width - 16.0D, y, 16.0D, SlateMetrics.ROW_H);
                SlateIcons.draw(Icon.CLOSE, wx + w.width - SlateMetrics.PAD_X - 3.0D, y + SlateMetrics.ROW_H * 0.5D, 5.5D, 0.5F,
                        SlateTheme.withAlpha(hDel ? SlateTheme.CLOSE_RED_HOVER : SlateTheme.TEXT_MUTED, alpha));
            }
            y += SlateMetrics.ROW_H;
        }

        double px = wx + SlateMetrics.PAD_X;
        double pw = w.width - SlateMetrics.PAD_X * 2.0D;
        y += 5.0D;

        double addW = 24.0D;
        SlateWidgets.inputBox(small, px, y, pw - addW - 3.0D, 15.0D,
                fitInputText(small, newProfileName, (float) (pw - addW - 13.0D), creatingProfileFocused),
                "New profile...", creatingProfileFocused, blink, alpha);
        boolean hAdd = SlateWidgets.inside(mx, my, px + pw - addW, y, addW, 15.0D);
        SlateWidgets.microButton(small, px + pw - addW, y, addW, 15.0D, "Add", SlateTheme.accent, hAdd, alpha);
        y += 19.0D;

        boolean hovCycle = SlateWidgets.inside(mx, my, px, y, pw, 15.0D);
        if (hovCycle) setTooltip("prof_cycle", "Cycle Profile Key", "Rotates through saved profiles in-game.", "Right-click to clear.");
        small.drawString("Cycle Key", (float) px, small.centerY((float) y, 15.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        String cKey = listeningProfileCycleKey ? "Press..." : SlateInput.getBindName(SlateClient.get().profileCycleKeyCode);
        small.drawString(cKey, (float) (px + pw - small.getStringWidth(cKey)), small.centerY((float) y, 15.0F),
                SlateTheme.withAlpha(listeningProfileCycleKey ? SlateTheme.accent : SlateTheme.TEXT_PRIMARY, alpha));
        y += 18.0D;

        boolean anyLegit = SlateClient.get().isAnyLegitModeActive();
        boolean hLeg = SlateWidgets.inside(mx, my, px, y, pw, 15.0D);
        SlateWidgets.microButton(small, px, y, pw, 15.0D, anyLegit ? "Disable Legit Presets" : "Apply Legit Presets",
                SlateTheme.LEGIT_CYAN, hLeg, alpha);
        y += 19.0D;

        double half = (pw - 4.0D) * 0.5D;
        boolean hExp = SlateWidgets.inside(mx, my, px, y, half, 15.0D);
        boolean hImp = SlateWidgets.inside(mx, my, px + half + 4.0D, y, half, 15.0D);
        SlateWidgets.microButton(small, px, y, half, 15.0D, "Export", SlateTheme.TEXT_SECONDARY, hExp, alpha);
        SlateWidgets.microButton(small, px + half + 4.0D, y, half, 15.0D, "Import", SlateTheme.TEXT_SECONDARY, hImp, alpha);
    }

    private void renderMacrosBody(SlateWindow w, double wx, double startY, float alpha, int mx, int my) {
        double px = wx + SlateMetrics.PAD_X;
        double pw = w.width - SlateMetrics.PAD_X * 2.0D;
        double y = startY + 4.0D;
        SlateFontRenderer small = SlateFontRenderer.small();
        boolean blink = ((System.currentTimeMillis() / 500L) % 2L == 0L);

        SlateWidgets.inputBox(small, px, y, pw, 15.0D,
                fitInputText(small, macroLabelInput, (float) (pw - 10.0D), macroInputField == 1),
                "Label (e.g. GG)...", macroInputField == 1, blink, alpha);
        y += 18.0D;
        SlateWidgets.inputBox(small, px, y, pw, 15.0D,
                fitInputText(small, macroMsgInput, (float) (pw - 10.0D), macroInputField == 2),
                "Chat / cmd (/who)...", macroInputField == 2, blink, alpha);
        y += 18.0D;

        double createW = 34.0D;
        SlateWidgets.inputBox(small, px, y, pw - createW - 3.0D, 15.0D,
                macroCooldownInput.isEmpty() ? "" : (macroCooldownInput + "ms"), "1000ms", macroInputField == 3, blink, alpha);
        boolean hCr = SlateWidgets.inside(mx, my, px + pw - createW, y, createW, 15.0D);
        SlateWidgets.microButton(small, px + pw - createW, y, createW, 15.0D, "Create", SlateTheme.accent, hCr, alpha);
        y += 20.0D;

        List<MacroManager.MacroEntry> macros = MacroManager.get().getMacros();
        if (macros.isEmpty()) {
            small.drawCenteredString("No macros yet", (float) (wx + w.width * 0.5D), (float) (y + 3.0D),
                    SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            return;
        }

        for (int i = 0; i < macros.size(); i++) {
            MacroManager.MacroEntry me = macros.get(i);
            boolean hRow = SlateWidgets.inside(mx, my, wx, y, w.width, 16.0D);
            if (hRow) SlateRender2D.drawRect(wx, y, w.width, 16.0D, SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
            small.drawString(small.trimToWidth(me.label, (float) (pw - 44.0D)), (float) px, small.centerY((float) y, 16.0F),
                    SlateTheme.withAlpha(me.enabled ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_MUTED, alpha));
            String kTxt = (listeningMacroIndex == i) ? "..." : SlateInput.getBindName(me.keyCode);
            small.drawString(kTxt, (float) (px + pw - 14.0D - small.getStringWidth(kTxt)), small.centerY((float) y, 16.0F),
                    SlateTheme.withAlpha(listeningMacroIndex == i ? SlateTheme.accent : SlateTheme.TEXT_SECONDARY, alpha));
            boolean hDel = SlateWidgets.inside(mx, my, px + pw - 10.0D, y, 10.0D, 16.0D);
            SlateIcons.draw(Icon.CLOSE, px + pw - 3.5D, y + 8.0D, 5.5D, 0.5F,
                    SlateTheme.withAlpha(hDel ? SlateTheme.CLOSE_RED_HOVER : SlateTheme.TEXT_MUTED, alpha));
            y += 16.0D;
        }
    }

    private void renderUiThemeBody(SlateWindow w, double wx, double startY, float alpha, float dt, int mx, int my) {
        SlateClient c = SlateClient.get();
        SlateFontRenderer small = SlateFontRenderer.small();
        double px = wx + SlateMetrics.PAD_X;
        double pw = w.width - SlateMetrics.PAD_X * 2.0D;
        double y = startY + 3.0D;

        // 1. Vape-style GUI Theme Color Slider (Hue rainbow bar + Brightness micro-bar + Swatch)
        int previewRgb = c.resolveThemeAccentRgb();
        float briPct = Math.max(0.0F, Math.min(1.0F, (c.themeBrightness - 0.35F) / 0.65F));
        String themeTag = c.chromaActiveAccent ? "RGB" : (c.themeMonochrome ? "WHT" : (Math.round(c.themeBrightness * 100.0F) + "%"));
        if (SlateWidgets.inside(mx, my, px, y, pw, SlateMetrics.COLOR_H)) {
            setTooltip("ui_theme_hue", "GUI Theme Color", "Drag rainbow bar for hue, bottom bar for brightness.", "Swatch LMB: Mono White | RMB: Chroma.");
        }
        SlateWidgets.colorSlider(small, px, y, pw, "GUI Theme", themeTag, previewRgb, c.themeHue, briPct, c.chromaActiveAccent, alpha);
        y += SlateMetrics.COLOR_H;

        // 2. Saturation slider
        if (SlateWidgets.inside(mx, my, px, y, pw, SlateMetrics.SINGLE_H)) {
            setTooltip("ui_theme_sat", "Saturation", "Adjusts color intensity from soft pastel to vivid.", null);
        }
        SlateWidgets.singleSlider(small, px, y, pw, "Saturation", Math.round(c.themeSaturation * 100.0F) + "%", c.themeSaturation, alpha);
        y += SlateMetrics.SINGLE_H;

        // 3. Quick Accent Preset Chips
        String[] chipLabels = new String[]{"Emrld", "Crimsn", "Ocean", "Mono"};
        int[] chipColors = new int[]{0x1F9D6B, 0xF41A5B, 0x2E8BFF, 0xE2E5EA};
        double chipW = (pw - 6.0D) / 4.0D;
        for (int i = 0; i < 4; i++) {
            double bx = px + i * (chipW + 2.0D);
            boolean hChip = SlateWidgets.inside(mx, my, bx, y, chipW, SlateMetrics.PRESET_BTN_H);
            SlateWidgets.microButton(small, bx, y, chipW, SlateMetrics.PRESET_BTN_H, chipLabels[i], chipColors[i], hChip, alpha);
        }
        y += SlateMetrics.PRESET_BTN_H + 4.0D;

        // 4. Independent GUI Scale
        String scaleTxt = formatGuiScaleLabel();
        if (SlateWidgets.inside(mx, my, px, y, pw, SlateMetrics.TOGGLE_ROW_H)) {
            setTooltip("ui_scale", "GUI Scale", "Scales the Slate ClickGUI independently of Minecraft's GUI scale.", "LMB: scale up | RMB: scale down.");
        }
        drawThemeValueRow(small, px, y, pw, "GUI Scale", scaleTxt, SlateTheme.accent, alpha, mx, my);
        y += SlateMetrics.TOGGLE_ROW_H;

        drawThemeValueRow(small, px, y, pw, "Menu Key",
                listeningMenuKey ? "Press..." : SlateInput.getBindName(c.menuKeyCode),
                listeningMenuKey ? SlateTheme.accent : SlateTheme.TEXT_PRIMARY, alpha, mx, my);
        y += SlateMetrics.TOGGLE_ROW_H;

        drawThemeToggle(small, "ui_dbl", px, y, pw, "Double-Tap Key", c.menuDoubleTap, alpha, dt);
        y += SlateMetrics.TOGGLE_ROW_H;
        drawThemeToggle(small, "ui_blur", px, y, pw, "Backdrop Blur", c.blurBackground, alpha, dt);
        y += SlateMetrics.TOGGLE_ROW_H;
        drawThemeToggle(small, "ui_chroma", px, y, pw, "Chroma Accent", c.chromaActiveAccent, alpha, dt);
        y += SlateMetrics.TOGGLE_ROW_H;
        drawThemeToggle(small, "ui_tips", px, y, pw, "Hover Tooltips", c.showTooltips, alpha, dt);
        y += SlateMetrics.TOGGLE_ROW_H;

        String[] speeds = new String[]{"Snappy", "Smooth", "Instant"};
        drawThemeValueRow(small, px, y, pw, "Motion", speeds[Math.max(0, Math.min(2, c.animationSpeedMode))], SlateTheme.TEXT_PRIMARY, alpha, mx, my);
        y += SlateMetrics.TOGGLE_ROW_H;

        drawThemeToggle(small, "ui_savepos", px, y, pw, "Save Positions", c.rememberWindowPositions, alpha, dt);
        y += SlateMetrics.TOGGLE_ROW_H + 3.0D;

        boolean hSort = SlateWidgets.inside(mx, my, px, y, pw, 15.0D);
        SlateWidgets.microButton(small, px, y, pw, 15.0D, "Align Grid", SlateTheme.accent, hSort, alpha);
    }

    private void drawThemeValueRow(SlateFontRenderer small, double x, double y, double w, String left, String right, int rightRgb, float alpha, int mx, int my) {
        if (SlateWidgets.inside(mx, my, x - 3.0D, y, w + 6.0D, SlateMetrics.TOGGLE_ROW_H)) {
            SlateRender2D.drawRoundedRect(x - 3.0D, y + 1.0D, w + 6.0D, SlateMetrics.TOGGLE_ROW_H - 2.0D, SlateTheme.SMALL_RADIUS,
                    SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
        }
        small.drawString(left, (float) x, small.centerY((float) y, SlateMetrics.TOGGLE_ROW_H), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        small.drawString(right, (float) (x + w - small.getStringWidth(right)), small.centerY((float) y, SlateMetrics.TOGGLE_ROW_H),
                SlateTheme.withAlpha(rightRgb, alpha));
    }

    private void drawThemeToggle(SlateFontRenderer small, String key, double x, double y, double w, String label, boolean on, float alpha, float dt) {
        SlateMotion.Tween bt = tweenFor(boolT, key, on ? 1.0F : 0.0F);
        bt.to(on ? 1.0F : 0.0F, SlateMotion.TOGGLE_MS);
        SlateWidgets.toggleRow(small, x, y, w, label, bt.update(dt), alpha);
    }

    private void renderCreditsBody(SlateWindow w, double wx, double startY, float alpha) {
        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer small = SlateFontRenderer.small();
        float cx = (float) (wx + w.width * 0.5D);
        bold.drawCenteredString("SlateOptimizer", cx, (float) (startY + 6.0D), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
        small.drawCenteredString("v" + SlateClient.CLIENT_VERSION + "  1.8.9 Forge", cx, (float) (startY + 20.0D), SlateTheme.withAlpha(SlateTheme.accent, alpha));
        small.drawCenteredString("Author: Thewier / OnceBest", cx, (float) (startY + 34.0D), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        small.drawCenteredString("getslate.xyz", cx, (float) (startY + 46.0D), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
    }

    private void renderBottomSearchBar(float progress, int mx, int my, int uw, int uh) {
        double barW = Math.min(SlateMetrics.SEARCH_W, uw - 24.0D);
        double barH = SlateMetrics.SEARCH_H;
        double barX = SlateWidgets.snap((uw - barW) * 0.5D);
        double barY = SlateWidgets.snap(uh - barH - SlateMetrics.SEARCH_BOTTOM_GAP + 4.0D * (1.0F - progress));
        boolean blink = ((System.currentTimeMillis() / 500L) % 2L == 0L);

        String[] filters = new String[]{"All", "Mod", "Set"};
        String filter = filters[searchFilterMode];

        SlateFontRenderer font = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();
        SlateWidgets.searchBar(font, small, barX, barY, barW, searchQuery, "Search modules or settings...", filter, searchFocused, blink, progress);

        if (SlateWidgets.hitFilterPill(mx, my, small, barX, barY, barW, filter)) {
            setTooltip("search_filter", "Search Filter", "Cycles search scope: All, Modules, or Settings.", null);
        }

        if (!searchQuery.trim().isEmpty()) {
            List<Module> matches = findSearchMatches(searchQuery.trim().toLowerCase());
            int count = Math.min(6, matches.size());
            double popH = Math.max(20.0D, count * SlateMetrics.ROW_H + 4.0D);
            double popY = SlateWidgets.snap(barY - popH - 4.0D);
            SlateWidgets.panelBody(barX, popY, barW, popH, progress);

            if (matches.isEmpty()) {
                small.drawCenteredString("No matching modules or settings", (float) (barX + barW * 0.5D),
                        small.centerY((float) popY, (float) popH), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, progress));
            } else {
                for (int i = 0; i < count; i++) {
                    Module m = matches.get(i);
                    double ry = popY + 2.0D + i * SlateMetrics.ROW_H;
                    boolean hov = SlateWidgets.inside(mx, my, barX, ry, barW, SlateMetrics.ROW_H);
                    if (hov) SlateRender2D.drawRect(barX, ry, barW, SlateMetrics.ROW_H, SlateTheme.withAlpha(SlateTheme.BG_HOVER, progress));
                    font.drawString(m.name, (float) (barX + 8.0D), font.centerY((float) ry, SlateMetrics.ROW_H),
                            SlateTheme.withAlpha(m.isEnabled() ? SlateTheme.accent : SlateTheme.TEXT_PRIMARY, progress));
                    small.drawString(m.category.displayName,
                            (float) (barX + barW - 8.0D - small.getStringWidth(m.category.displayName)),
                            small.centerY((float) ry, SlateMetrics.ROW_H), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, progress));
                }
            }
        }
    }

    private void renderItemListModal(Setting.ItemListSetting ils, float alpha, int mx, int my, int uw, int uh) {
        SlateRender2D.drawRect(0, 0, uw, uh, SlateTheme.withAlpha(SlateTheme.BACKDROP, 0.45F * alpha));
        List<String> items = ils.getItems();
        int maxShow = Math.min(items.size(), 9);
        double mw = SlateMetrics.MODAL_W;
        double mh = SlateMetrics.HEADER_H + 30.0D + Math.max(1, maxShow) * SlateMetrics.MODAL_ROW_H + 6.0D;
        double px = SlateWidgets.snap((uw - mw) * 0.5D);
        double py = SlateWidgets.snap((uh - mh) * 0.5D);
        boolean blink = ((System.currentTimeMillis() / 500L) % 2L == 0L);

        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer small = SlateFontRenderer.small();
        boolean closeHov = SlateWidgets.hitClose(mx, my, px, py, mw);
        SlateWidgets.modalFrame(bold, px, py, mw, mh, ils.name, closeHov, alpha);

        double ix = px + SlateMetrics.PAD_X;
        double iy = py + SlateMetrics.HEADER_H + 6.0D;
        double iw = mw - SlateMetrics.PAD_X * 2.0D - 20.0D;
        SlateWidgets.inputBox(small, ix, iy, iw, 16.0D,
                fitInputText(small, itemListInput, (float) (iw - 10.0D), itemListInputFocused),
                "Add entry (e.g. emerald, 144)...", itemListInputFocused, blink, alpha);

        double plusX = ix + iw + 4.0D;
        boolean plusHov = SlateWidgets.inside(mx, my, plusX, iy, 16.0D, 16.0D);
        SlateRender2D.drawRoundedRect(plusX, iy, 16.0D, 16.0D, SlateTheme.SMALL_RADIUS,
                SlateTheme.withAlpha(plusHov ? SlateTheme.BG_CONTROL : SlateTheme.BG_INPUT, alpha));
        SlateIcons.draw(Icon.PLUS, plusX + 8.0D, iy + 8.0D, 7.0D, 0.65F, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));

        double ry = iy + 22.0D;
        if (items.isEmpty()) {
            small.drawCenteredString("Whitelist is empty", (float) (px + mw * 0.5D), (float) (ry + 3.0D),
                    SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
        } else {
            for (int i = 0; i < maxShow; i++) {
                boolean remHov = SlateWidgets.inside(mx, my, px + mw - 18.0D, ry, 18.0D, SlateMetrics.MODAL_ROW_H);
                SlateWidgets.listRow(small, px, ry, mw, small.trimToWidth(items.get(i), (float) (mw - 34.0D)), remHov, alpha);
                ry += SlateMetrics.MODAL_ROW_H;
            }
        }
    }

    private void renderDocsModal(Module m, float alpha, int mx, int my, int uw, int uh) {
        SlateRender2D.drawRect(0, 0, uw, uh, SlateTheme.withAlpha(SlateTheme.BACKDROP, 0.45F * alpha));
        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer reg = SlateFontRenderer.regular();
        double mw = Math.min(240.0D, uw - 24.0D);
        List<String> wrapped = reg.wrapText(m.detailedDocs.isEmpty() ? "No documentation provided." : m.detailedDocs, (float) (mw - 18.0D));
        double mh = Math.max(78.0D, SlateMetrics.HEADER_H + 14.0D + wrapped.size() * (reg.getHeight() + 2.0D));
        double px = SlateWidgets.snap((uw - mw) * 0.5D);
        double py = SlateWidgets.snap((uh - mh) * 0.5D);

        SlateWidgets.modalFrame(bold, px, py, mw, mh, m.name + "  [" + m.category.displayName + "]",
                SlateWidgets.hitClose(mx, my, px, py, mw), alpha);

        double ty = py + SlateMetrics.HEADER_H + 7.0D;
        for (int i = 0; i < wrapped.size(); i++) {
            reg.drawString(wrapped.get(i), (float) (px + 9.0D), (float) ty, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
            ty += reg.getHeight() + 2.0D;
        }
    }

    private void renderHoverTooltip(int mx, int my, float alpha, int uw, int uh) {
        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer small = SlateFontRenderer.small();
        double maxW = SlateMetrics.TOOLTIP_MAX_W + 30.0D;
        String desc = (tipBody == null) ? "" : tipBody;
        List<String> lines = small.wrapText(desc, (float) (maxW - 10.0D));
        double lh = small.getHeight() + 1.0D;
        double estH = 10.0D + bold.getHeight() + 2.0D + lines.size() * lh + ((tipExtra == null || tipExtra.isEmpty()) ? 0.0D : lh + 2.0D);

        double tx = mx + 10.0D;
        double ty = my + 10.0D;
        if (tx + maxW > uw - 6.0D) tx = mx - maxW - 8.0D;
        if (ty + estH > uh - 6.0D) ty = my - estH - 8.0D;
        if (tx < 4.0D) tx = 4.0D;
        if (ty < 4.0D) ty = 4.0D;

        SlateWidgets.tooltip(bold, small, SlateWidgets.snap(tx), SlateWidgets.snap(ty), maxW, tipTitle, desc, tipExtra, alpha);
    }

    private static String formatHints(Setting s, String shortcutTip) {
        if (shortcutTip != null && !shortcutTip.isEmpty()) return shortcutTip;
        if (!s.getExampleHint().isEmpty()) return s.getExampleHint();
        if (!s.getComboHint().isEmpty()) return "Combo: " + s.getComboHint();
        return "";
    }

    private List<Module> findSearchMatches(String q) {
        List<Module> out = new ArrayList<Module>();
        List<Module> all = SlateClient.get().getModules();
        for (int i = 0; i < all.size(); i++) {
            Module m = all.get(i);
            boolean modMatch = m.name.toLowerCase().contains(q) || m.category.displayName.toLowerCase().contains(q);
            boolean setMatch = false;
            List<Setting> sets = m.getSettings();
            for (int j = 0; j < sets.size(); j++) {
                if (sets.get(j).name.toLowerCase().contains(q)) {
                    setMatch = true;
                    break;
                }
            }
            if ((searchFilterMode == 0 && (modMatch || setMatch))
                    || (searchFilterMode == 1 && modMatch)
                    || (searchFilterMode == 2 && setMatch)) {
                out.add(m);
            }
        }
        return out;
    }

    private float computeWindowContentHeight(SlateWindow w) {
        if (w.kind == SlateWindow.Kind.MASTER_HUB) return Category.values().length * SlateMetrics.ROW_H + 18.0F + 4 * SlateMetrics.ROW_H + 4.0F;
        if (w.kind == SlateWindow.Kind.PROFILES) return ProfileManager.get().listProfiles().size() * SlateMetrics.ROW_H + 84.0F;
        if (w.kind == SlateWindow.Kind.MACROS) return 66.0F + Math.max(1, MacroManager.get().getMacros().size()) * 16.0F;
        if (w.kind == SlateWindow.Kind.UI_THEME) {
            return 3.0F + SlateMetrics.COLOR_H + SlateMetrics.SINGLE_H + (SlateMetrics.PRESET_BTN_H + 4.0F)
                    + 8 * SlateMetrics.TOGGLE_ROW_H + 23.0F;
        }
        if (w.kind == SlateWindow.Kind.CREDITS) return 62.0F;
        if (w.kind == SlateWindow.Kind.CATEGORY) {
            List<Module> mods = SlateClient.get().getModulesByCategory(w.category);
            if (mods.isEmpty()) return 26.0F;
            float h = 0.0F;
            for (int i = 0; i < mods.size(); i++) {
                Module m = mods.get(i);
                h += SlateMetrics.ROW_H;
                SlateMotion.Tween exT = modExpandT.get(m.id);
                float ex = (exT != null) ? exT.get() : (m.expanded ? 1.0F : 0.0F);
                if (ex > 0.002F) h += computeModuleDrawerHeight(m) * ex;
            }
            return h;
        }
        return 50.0F;
    }

    private float computeModuleDrawerHeight(Module m) {
        float h = SlateMetrics.DRAWER_PAD_TOP + SlateMetrics.TOOLBAR_H + SlateMetrics.FOOTER_H + SlateMetrics.DRAWER_PAD_BOTTOM;
        List<Setting> sets = m.getSettings();
        for (int i = 0; i < sets.size(); i++) {
            Setting s = sets.get(i);
            if (s instanceof Setting.NumberSetting) h += SlateMetrics.SINGLE_H;
            else if (s instanceof Setting.RangeSetting) h += SlateMetrics.DUAL_H;
            else if (s instanceof Setting.ColorSetting) h += SlateMetrics.COLOR_H;
            else if (s instanceof Setting.TextSetting) h += 27.0F;
            else if (s instanceof Setting.ItemListSetting) h += SlateMetrics.CARD_H + 2.0F;
            else if (s instanceof Setting.ChecklistSetting) h += 2.0F;
            else if (s instanceof Setting.ModeSetting) {
                h += SlateMetrics.DROPDOWN_H;
                if (((Setting.ModeSetting) s).dropdownOpen) {
                    h += ((Setting.ModeSetting) s).modes.size() * SlateMetrics.DROPDOWN_OPT_H + 2.0F;
                }
            } else {
                h += SlateMetrics.TOGGLE_ROW_H;
            }
        }
        if (m instanceof LocalNickerModule) h += SlateMetrics.PRESET_BTN_H + 3.0F;
        if (m instanceof PanicModule) h += SlateMetrics.PRESET_BTN_H + 5.0F + Math.max(0, SlateClient.get().getModules().size() - 1) * SlateMetrics.CHECK_ROW_H;
        return h;
    }

    @Override
    protected void mouseClicked(int rawMouseX, int rawMouseY, int mouseButton) throws IOException {
        int mx = toUiX(rawMouseX);
        int my = toUiY(rawMouseY);
        int uw = uiWidth();
        int uh = uiHeight();

        if (listeningMacroIndex >= 0) {
            List<MacroManager.MacroEntry> list = MacroManager.get().getMacros();
            if (listeningMacroIndex < list.size()) {
                list.get(listeningMacroIndex).keyCode = SlateInput.encodeMouseButton(mouseButton);
                MacroManager.get().save();
            }
            listeningMacroIndex = -1;
            return;
        }
        if (listeningModuleBind != null) {
            listeningModuleBind.setKeyCode(SlateInput.encodeMouseButton(mouseButton));
            listeningModuleBind = null;
            return;
        }
        if (listeningKeySetting != null) {
            listeningKeySetting.setKeyCode(SlateInput.encodeMouseButton(mouseButton));
            listeningKeySetting = null;
            return;
        }
        if (listeningProfileCycleKey) {
            SlateClient.get().profileCycleKeyCode = SlateInput.encodeMouseButton(mouseButton);
            listeningProfileCycleKey = false;
            return;
        }
        if (docsModalModule != null) {
            docsModalModule = null;
            return;
        }
        if (activeItemList != null) {
            handleItemListModalClick(mx, my, uw, uh);
            return;
        }

        commitNumberEdit();
        searchFocused = false;
        focusedTextSetting = null;
        creatingProfileFocused = false;
        macroInputField = 0;
        itemListInputFocused = false;

        double barW = Math.min(SlateMetrics.SEARCH_W, uw - 24.0D);
        double barH = SlateMetrics.SEARCH_H;
        double barX = SlateWidgets.snap((uw - barW) * 0.5D);
        double barY = SlateWidgets.snap(uh - barH - SlateMetrics.SEARCH_BOTTOM_GAP);

        if (!searchQuery.trim().isEmpty()) {
            List<Module> matches = findSearchMatches(searchQuery.trim().toLowerCase());
            int count = Math.min(6, matches.size());
            double popH = Math.max(20.0D, count * SlateMetrics.ROW_H + 4.0D);
            double popY = SlateWidgets.snap(barY - popH - 4.0D);
            if (SlateWidgets.inside(mx, my, barX, popY, barW, popH)) {
                for (int i = 0; i < count; i++) {
                    double ry = popY + 2.0D + i * SlateMetrics.ROW_H;
                    if (SlateWidgets.inside(mx, my, barX, ry, barW, SlateMetrics.ROW_H)) {
                        Module m = matches.get(i);
                        if (mouseButton == 0) m.toggle();
                        else {
                            SlateWindow cw = getWindowById("cat_" + m.category.name().toLowerCase());
                            if (cw != null && !cw.open) toggleWindow(cw);
                            expandModuleExclusive(m);
                        }
                        return;
                    }
                }
                return;
            }
        }

        if (SlateWidgets.inside(mx, my, barX, barY, barW, barH)) {
            String[] filters = new String[]{"All", "Mod", "Set"};
            if (SlateWidgets.hitFilterPill(mx, my, SlateFontRenderer.small(), barX, barY, barW, filters[searchFilterMode])) {
                searchFilterMode = (searchFilterMode + 1) % 3;
                return;
            }
            searchFocused = true;
            return;
        }

        for (int i = WINDOWS.size() - 1; i >= 0; i--) {
            SlateWindow w = WINDOWS.get(i);
            if (!w.open) continue;
            if (!SlateWidgets.inside(mx, my, w.x, w.y, w.width, w.lastRenderedHeight)) continue;

            WINDOWS.remove(i);
            WINDOWS.add(w);

            if (my <= w.y + SlateMetrics.HEADER_H) {
                if (w.kind != SlateWindow.Kind.MASTER_HUB && SlateWidgets.hitClose(mx, my, w.x, w.y, w.width)) {
                    toggleWindow(w);
                    return;
                }
                if (mouseButton == 0) {
                    draggingWindow = w;
                    w.manuallyPositioned = true;
                    dragOffsetX = mx - w.x;
                    dragOffsetY = my - w.y;
                }
                return;
            }

            double curY = SlateWidgets.snap(w.y + SlateMetrics.HEADER_H - w.scrollOffset);
            if (w.kind == SlateWindow.Kind.MASTER_HUB) handleMasterHubClick(w, w.x, curY, mx, my);
            else if (w.kind == SlateWindow.Kind.CATEGORY) handleCategoryClick(w, w.x, curY, mx, my, mouseButton);
            else if (w.kind == SlateWindow.Kind.PROFILES) handleProfilesClick(w, w.x, curY, mx, my, mouseButton);
            else if (w.kind == SlateWindow.Kind.MACROS) handleMacrosClick(w, w.x, curY, mx, my, mouseButton);
            else if (w.kind == SlateWindow.Kind.UI_THEME) handleUiThemeClick(w, w.x, curY, mx, my, mouseButton);
            return;
        }
    }

    private void handleItemListModalClick(int mx, int my, int uw, int uh) {
        List<String> items = activeItemList.getItems();
        int maxShow = Math.min(items.size(), 9);
        double mw = SlateMetrics.MODAL_W;
        double mh = SlateMetrics.HEADER_H + 30.0D + Math.max(1, maxShow) * SlateMetrics.MODAL_ROW_H + 6.0D;
        double px = SlateWidgets.snap((uw - mw) * 0.5D);
        double py = SlateWidgets.snap((uh - mh) * 0.5D);

        if (!SlateWidgets.inside(mx, my, px, py, mw, mh) || SlateWidgets.hitClose(mx, my, px, py, mw)) {
            activeItemList = null;
            itemListInputFocused = false;
            return;
        }

        double ix = px + SlateMetrics.PAD_X;
        double iy = py + SlateMetrics.HEADER_H + 6.0D;
        double iw = mw - SlateMetrics.PAD_X * 2.0D - 20.0D;
        if (SlateWidgets.inside(mx, my, ix, iy, iw, 16.0D)) {
            itemListInputFocused = true;
            return;
        }
        if (SlateWidgets.inside(mx, my, ix + iw + 4.0D, iy, 16.0D, 16.0D)) {
            if (!itemListInput.trim().isEmpty()) {
                activeItemList.addItem(itemListInput);
                itemListInput = "";
            }
            return;
        }

        double ry = iy + 22.0D;
        for (int i = 0; i < maxShow; i++) {
            if (SlateWidgets.inside(mx, my, px + mw - 18.0D, ry, 18.0D, SlateMetrics.MODAL_ROW_H)) {
                activeItemList.removeItem(items.get(i));
                return;
            }
            ry += SlateMetrics.MODAL_ROW_H;
        }
    }

    private void expandModuleExclusive(Module target) {
        boolean next = !target.expanded;
        List<Module> siblings = SlateClient.get().getModulesByCategory(target.category);
        for (int i = 0; i < siblings.size(); i++) {
            siblings.get(i).expanded = false;
        }
        target.expanded = next;
    }

    private void handleMasterHubClick(SlateWindow w, double wx, double startY, int mx, int my) {
        double y = startY;
        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            if (SlateWidgets.inside(mx, my, wx, y, w.width, SlateMetrics.ROW_H)) {
                toggleWindow(getWindowById("cat_" + cats[i].name().toLowerCase()));
                return;
            }
            y += SlateMetrics.ROW_H;
        }
        y += 18.0D;
        String[] ids = new String[]{"profiles", "macros", "ui_theme", "credits"};
        for (int i = 0; i < ids.length; i++) {
            if (SlateWidgets.inside(mx, my, wx, y, w.width, SlateMetrics.ROW_H)) {
                toggleWindow(getWindowById(ids[i]));
                return;
            }
            y += SlateMetrics.ROW_H;
        }
    }

    private void handleCategoryClick(SlateWindow w, double wx, double startY, int mx, int my, int btn) {
        List<Module> mods = SlateClient.get().getModulesByCategory(w.category);
        double y = startY;
        for (int i = 0; i < mods.size(); i++) {
            Module m = mods.get(i);
            if (SlateWidgets.inside(mx, my, wx, y, w.width, SlateMetrics.ROW_H)) {
                if (btn == 1) expandModuleExclusive(m);
                else if (btn == 0) m.toggle();
                else if (btn == 2) listeningModuleBind = m;
                return;
            }
            y += SlateMetrics.ROW_H;

            SlateMotion.Tween exT = modExpandT.get(m.id);
            float ex = (exT != null) ? exT.get() : (m.expanded ? 1.0F : 0.0F);
            if (ex > 0.35F) {
                double dh = computeModuleDrawerHeight(m) * ex;
                if (SlateWidgets.inside(mx, my, wx, y, w.width, dh)) {
                    handleDrawerClick(m, wx + SlateMetrics.DRAWER_PAD_X, SlateWidgets.snap(y + SlateMetrics.DRAWER_PAD_TOP),
                            w.width - SlateMetrics.DRAWER_PAD_X * 2.0D, mx, my, btn);
                    return;
                }
                y += dh;
            }
        }
    }

    private void handleDrawerClick(Module m, double x, double startY, double width, int mx, int my, int btn) {
        double y = startY;
        SlateFontRenderer small = SlateFontRenderer.small();
        String bindTxt = (listeningModuleBind == m) ? "Listening..." : ("Bind: " + SlateInput.getBindName(m.getKeyCode()));

        if (SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.TOOLBAR_H)) {
            if (SlateWidgets.hitBind(mx, my, small, x, y, bindTxt)) {
                if (btn == 1) m.setKeyCode(0);
                else listeningModuleBind = m;
                return;
            }
            if (SlateWidgets.hitStar(mx, my, x, y, width)) {
                m.toggleFavorite();
                return;
            }
            if (m.hasLegitPreset() && SlateWidgets.hitShield(mx, my, x, y, width)) {
                m.toggleLegitMode();
                showStatus(m.name + (m.isLegitMode() ? " -> Legit Mode" : " -> Custom"));
                return;
            }
            if (SlateWidgets.hitInfo(mx, my, x, y, width)) {
                docsModalModule = m;
                return;
            }
            return;
        }
        y += SlateMetrics.TOOLBAR_H;

        List<Setting> sets = m.getSettings();
        for (int i = 0; i < sets.size(); i++) {
            Setting s = sets.get(i);
            if (s instanceof Setting.BoolSetting) {
                if (SlateWidgets.hitToggleRow(mx, my, x, y, width)) {
                    ((Setting.BoolSetting) s).toggle();
                    return;
                }
                y += SlateMetrics.TOGGLE_ROW_H;

            } else if (s instanceof Setting.NumberSetting) {
                Setting.NumberSetting ns = (Setting.NumberSetting) s;
                if (SlateWidgets.hitValue(mx, my, small, x, y, width, ns.formatValue())) {
                    typingNumber = ns;
                    typingRange = null;
                    numberEditBuffer = String.valueOf(ns.get());
                    return;
                }
                if (SlateWidgets.hitRail(mx, my, x, y, width)) {
                    draggingSlider = ns;
                    draggingSliderX = x;
                    draggingSliderW = width;
                    float pct = SlateWidgets.pctFromMouse(mx, x, width);
                    ns.set(ns.min + pct * (ns.max - ns.min));
                    return;
                }
                y += SlateMetrics.SINGLE_H;

            } else if (s instanceof Setting.RangeSetting) {
                Setting.RangeSetting rs = (Setting.RangeSetting) s;
                String rangeTxt = rs.formatNum(rs.getLow()) + " - " + rs.formatNum(rs.getHigh());
                if (SlateWidgets.hitValue(mx, my, small, x, y, width, rangeTxt)) {
                    typingRange = rs;
                    typingNumber = null;
                    numberEditBuffer = rs.formatNum(rs.getLow()) + "-" + rs.formatNum(rs.getHigh());
                    return;
                }
                if (SlateWidgets.hitRail(mx, my, x, y + 1.0D, width)) {
                    draggingRange = rs;
                    draggingRangeX = x;
                    draggingRangeW = width;
                    float pct = SlateWidgets.dualPctFromMouse(mx, x, width);
                    float lo = (float) ((rs.getLow() - rs.min) / Math.max(0.0001D, rs.max - rs.min));
                    float hi = (float) ((rs.getHigh() - rs.min) / Math.max(0.0001D, rs.max - rs.min));
                    draggingRangeHigh = !SlateWidgets.closerToLow(pct, lo, hi);
                    double val = rs.min + pct * (rs.max - rs.min);
                    if (draggingRangeHigh) rs.setHigh(val);
                    else rs.setLow(val);
                    return;
                }
                y += SlateMetrics.DUAL_H;

            } else if (s instanceof Setting.ModeSetting) {
                Setting.ModeSetting ms = (Setting.ModeSetting) s;
                if (SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.DROPDOWN_H)) {
                    if (btn == 1) ms.cycle();
                    else ms.dropdownOpen = !ms.dropdownOpen;
                    return;
                }
                y += SlateMetrics.DROPDOWN_H;
                if (ms.dropdownOpen) {
                    for (int k = 0; k < ms.modes.size(); k++) {
                        if (SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.DROPDOWN_OPT_H)) {
                            ms.setIndex(k);
                            ms.dropdownOpen = false;
                            return;
                        }
                        y += SlateMetrics.DROPDOWN_OPT_H;
                    }
                    y += 2.0D;
                }

            } else if (s instanceof Setting.ColorSetting) {
                Setting.ColorSetting cs = (Setting.ColorSetting) s;
                if (SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.COLOR_H)) {
                    if (btn == 1) {
                        cs.setChroma(!cs.isChroma());
                        return;
                    }
                    if (SlateWidgets.hitSwatch(mx, my, x, y, width)) {
                        cs.setPureWhite(!cs.isPureWhite());
                        return;
                    }
                    draggingColorX = x;
                    draggingColorW = width;
                    if (SlateWidgets.hitOpacityBar(mx, my, x, y, width)) {
                        draggingColorAlpha = cs;
                        cs.setOpacity(Math.round(SlateWidgets.pctFromMouse(mx, x, width) * 100.0F));
                    } else if (SlateWidgets.hitHueBar(mx, my, x, y, width)) {
                        draggingColorHue = cs;
                        cs.setHue(SlateWidgets.pctFromMouse(mx, x, width));
                    }
                    return;
                }
                y += SlateMetrics.COLOR_H;

            } else if (s instanceof Setting.KeybindSetting) {
                if (SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.TOGGLE_ROW_H)) {
                    Setting.KeybindSetting ks = (Setting.KeybindSetting) s;
                    if (btn == 1) ks.setKeyCode(0);
                    else listeningKeySetting = ks;
                    return;
                }
                y += SlateMetrics.TOGGLE_ROW_H;

            } else if (s instanceof Setting.TextSetting) {
                if (SlateWidgets.inside(mx, my, x, y, width, 26.0D)) {
                    focusedTextSetting = (Setting.TextSetting) s;
                    return;
                }
                y += 27.0D;

            } else if (s instanceof Setting.ItemListSetting) {
                if (SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.CARD_H)) {
                    activeItemList = (Setting.ItemListSetting) s;
                    itemListInput = "";
                    itemListInputFocused = true;
                    return;
                }
                y += SlateMetrics.CARD_H + 2.0D;

            } else if (s instanceof Setting.ChecklistSetting) {
                y += 2.0D;
            }
        }

        if (m instanceof LocalNickerModule) {
            double half = (width - 4.0D) * 0.5D;
            if (SlateWidgets.inside(mx, my, x, y, half, SlateMetrics.PRESET_BTN_H)) {
                ((LocalNickerModule) m).randomizeNick();
                showStatus("Random local nick generated");
                return;
            }
            if (SlateWidgets.inside(mx, my, x + half + 4.0D, y, half, SlateMetrics.PRESET_BTN_H)) {
                ((LocalNickerModule) m).clearAliases();
                showStatus("Aliases cleared");
                return;
            }
            y += SlateMetrics.PRESET_BTN_H + 3.0D;
        } else if (m instanceof PanicModule) {
            PanicModule pm = (PanicModule) m;
            double qw = (width - 6.0D) / 4.0D;
            for (int pIdx = 0; pIdx < 4; pIdx++) {
                double bx = x + pIdx * (qw + 2.0D);
                if (SlateWidgets.inside(mx, my, bx, y, qw, SlateMetrics.PRESET_BTN_H)) {
                    if (pIdx == 0) pm.applyPresetCombat();
                    else if (pIdx == 1) pm.applyPresetEsp();
                    else if (pIdx == 2) pm.applyPresetVisuals();
                    else pm.targetModules.clear();
                    return;
                }
            }
            y += SlateMetrics.PRESET_BTN_H + 3.0D;

            List<Module> reg = SlateClient.get().getModules();
            for (int rIdx = 0; rIdx < reg.size(); rIdx++) {
                Module target = reg.get(rIdx);
                if (target == pm) continue;
                if (SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.CHECK_ROW_H)) {
                    pm.targetModules.toggle(target.id);
                    return;
                }
                y += SlateMetrics.CHECK_ROW_H;
            }
            y += 2.0D;
        }

        if (SlateWidgets.inside(mx, my, x, y, width, SlateMetrics.FOOTER_H)) {
            m.resetSettings();
            showStatus(m.name + " reset to defaults");
        }
    }

    private void handleProfilesClick(SlateWindow w, double wx, double startY, int mx, int my, int btn) {
        double y = startY;
        List<String> profiles = ProfileManager.get().listProfiles();
        for (int i = 0; i < profiles.size(); i++) {
            String name = profiles.get(i);
            if (SlateWidgets.inside(mx, my, wx, y, w.width, SlateMetrics.ROW_H)) {
                if (!"Default".equalsIgnoreCase(name) && !name.equalsIgnoreCase(ProfileManager.get().getActiveProfile()) && mx >= wx + w.width - 16.0D) {
                    ProfileManager.get().deleteProfile(name);
                    showStatus("Deleted " + name);
                } else {
                    ProfileManager.get().loadProfile(name);
                    showStatus("Loaded " + name);
                }
                return;
            }
            y += SlateMetrics.ROW_H;
        }

        double px = wx + SlateMetrics.PAD_X;
        double pw = w.width - SlateMetrics.PAD_X * 2.0D;
        y += 5.0D;
        double addW = 24.0D;
        if (SlateWidgets.inside(mx, my, px, y, pw - addW - 3.0D, 15.0D)) {
            creatingProfileFocused = true;
            return;
        }
        if (SlateWidgets.inside(mx, my, px + pw - addW, y, addW, 15.0D)) {
            if (!newProfileName.trim().isEmpty()) {
                ProfileManager.get().saveProfile(newProfileName.trim());
                ProfileManager.get().loadProfile(newProfileName.trim());
                showStatus("Created " + newProfileName.trim());
                newProfileName = "";
            }
            return;
        }
        y += 19.0D;

        if (SlateWidgets.inside(mx, my, px, y, pw, 15.0D)) {
            if (btn == 1) SlateClient.get().profileCycleKeyCode = 0;
            else listeningProfileCycleKey = true;
            return;
        }
        y += 18.0D;

        if (SlateWidgets.inside(mx, my, px, y, pw, 15.0D)) {
            boolean next = !SlateClient.get().isAnyLegitModeActive();
            SlateClient.get().setAllLegitMode(next);
            showStatus(next ? "Legit presets applied" : "Custom settings restored");
            return;
        }
        y += 19.0D;

        double half = (pw - 4.0D) * 0.5D;
        if (SlateWidgets.inside(mx, my, px, y, half, 15.0D)) {
            try {
                String code = ProfileManager.get().exportActiveToBase64();
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(code), null);
                showStatus("Profile copied to clipboard");
            } catch (Throwable ignored) {}
        } else if (SlateWidgets.inside(mx, my, px + half + 4.0D, y, half, 15.0D)) {
            try {
                String clip = (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
                if (ProfileManager.get().importFromBase64(clip)) showStatus("Profile imported");
                else showStatus("Invalid clipboard profile");
            } catch (Throwable ignored) {}
        }
    }

    private void handleMacrosClick(SlateWindow w, double wx, double startY, int mx, int my, int btn) {
        double px = wx + SlateMetrics.PAD_X;
        double pw = w.width - SlateMetrics.PAD_X * 2.0D;
        double y = startY + 4.0D;

        if (SlateWidgets.inside(mx, my, px, y, pw, 15.0D)) { macroInputField = 1; return; }
        y += 18.0D;
        if (SlateWidgets.inside(mx, my, px, y, pw, 15.0D)) { macroInputField = 2; return; }
        y += 18.0D;

        double createW = 34.0D;
        if (SlateWidgets.inside(mx, my, px, y, pw - createW - 3.0D, 15.0D)) { macroInputField = 3; return; }
        if (SlateWidgets.inside(mx, my, px + pw - createW, y, createW, 15.0D)) {
            createPendingMacro();
            return;
        }
        y += 20.0D;

        List<MacroManager.MacroEntry> macros = MacroManager.get().getMacros();
        for (int i = 0; i < macros.size(); i++) {
            MacroManager.MacroEntry me = macros.get(i);
            if (SlateWidgets.inside(mx, my, wx, y, w.width, 16.0D)) {
                if (mx >= px + pw - 10.0D) {
                    MacroManager.get().removeMacro(i);
                    showStatus("Macro removed");
                } else if (mx >= px + pw - 42.0D) {
                    if (btn == 1) {
                        me.keyCode = 0;
                        MacroManager.get().save();
                    } else {
                        listeningMacroIndex = i;
                    }
                } else {
                    MacroManager.get().toggleMacro(i);
                    showStatus(me.label + (me.enabled ? " ON" : " OFF"));
                }
                return;
            }
            y += 16.0D;
        }
    }

    private void createPendingMacro() {
        String msg = macroMsgInput.trim();
        if (msg.isEmpty()) return;
        String lbl = macroLabelInput.trim().isEmpty() ? msg : macroLabelInput.trim();
        int cd = 1000;
        try {
            cd = Integer.parseInt(macroCooldownInput.trim());
        } catch (Throwable ignored) {}
        MacroManager.get().addMacro(lbl, msg, 0, cd);
        macroLabelInput = "";
        macroMsgInput = "";
        macroInputField = 0;
        showStatus("Macro created");
    }

    private void handleUiThemeClick(SlateWindow w, double wx, double startY, int mx, int my, int btn) {
        SlateClient c = SlateClient.get();
        double px = wx + SlateMetrics.PAD_X;
        double pw = w.width - SlateMetrics.PAD_X * 2.0D;
        double y = startY + 3.0D;

        // 1. GUI Theme Color Slider
        if (SlateWidgets.inside(mx, my, px, y, pw, SlateMetrics.COLOR_H)) {
            if (btn == 1) {
                c.chromaActiveAccent = !c.chromaActiveAccent;
                SlateTheme.syncFromClient();
                return;
            }
            if (SlateWidgets.hitSwatch(mx, my, px, y, pw)) {
                c.chromaActiveAccent = false;
                c.themeMonochrome = !c.themeMonochrome;
                SlateTheme.syncFromClient();
                return;
            }
            draggingColorX = px;
            draggingColorW = pw;
            c.chromaActiveAccent = false;
            c.themeMonochrome = false;
            if (SlateWidgets.hitOpacityBar(mx, my, px, y, pw)) {
                draggingThemeBri = true;
                c.themeBrightness = 0.35F + SlateWidgets.pctFromMouse(mx, px, pw) * 0.65F;
            } else {
                draggingThemeHue = true;
                c.themeHue = SlateWidgets.pctFromMouse(mx, px, pw);
            }
            SlateTheme.syncFromClient();
            return;
        }
        y += SlateMetrics.COLOR_H;

        // 2. Saturation Slider
        if (SlateWidgets.hitRail(mx, my, px, y, pw)) {
            draggingColorX = px;
            draggingColorW = pw;
            draggingThemeSat = true;
            c.chromaActiveAccent = false;
            c.themeMonochrome = false;
            c.themeSaturation = SlateWidgets.pctFromMouse(mx, px, pw);
            SlateTheme.syncFromClient();
            return;
        }
        y += SlateMetrics.SINGLE_H;

        // 3. Quick Preset Chips (Emerald / Crimson / Ocean / Mono)
        double chipW = (pw - 6.0D) / 4.0D;
        for (int i = 0; i < 4; i++) {
            double bx = px + i * (chipW + 2.0D);
            if (SlateWidgets.inside(mx, my, bx, y, chipW, SlateMetrics.PRESET_BTN_H)) {
                c.chromaActiveAccent = false;
                if (i == 0) {
                    SlateTheme.applyEmerald();
                } else if (i == 1) {
                    c.themeHue = 0.95F; c.themeSaturation = 0.88F; c.themeBrightness = 0.95F; c.themeMonochrome = false;
                    SlateTheme.syncFromClient();
                } else if (i == 2) {
                    c.themeHue = 0.585F; c.themeSaturation = 0.82F; c.themeBrightness = 0.96F; c.themeMonochrome = false;
                    SlateTheme.syncFromClient();
                } else {
                    SlateTheme.applyMonochrome();
                }
                return;
            }
        }
        y += SlateMetrics.PRESET_BTN_H + 4.0D;

        // 4. Independent GUI Scale
        if (SlateWidgets.inside(mx, my, px, y, pw, SlateMetrics.TOGGLE_ROW_H)) {
            cycleGuiScale(btn == 1 ? -1 : 1);
            return;
        }
        y += SlateMetrics.TOGGLE_ROW_H;
        if (SlateWidgets.inside(mx, my, px, y, pw, SlateMetrics.TOGGLE_ROW_H)) { listeningMenuKey = true; return; }
        y += SlateMetrics.TOGGLE_ROW_H;
        if (SlateWidgets.inside(mx, my, px, y, pw, SlateMetrics.TOGGLE_ROW_H)) { c.menuDoubleTap = !c.menuDoubleTap; return; }
        y += SlateMetrics.TOGGLE_ROW_H;
        if (SlateWidgets.inside(mx, my, px, y, pw, SlateMetrics.TOGGLE_ROW_H)) {
            c.blurBackground = !c.blurBackground;
            applyBlurShader(c.blurBackground);
            return;
        }
        y += SlateMetrics.TOGGLE_ROW_H;
        if (SlateWidgets.inside(mx, my, px, y, pw, SlateMetrics.TOGGLE_ROW_H)) { c.chromaActiveAccent = !c.chromaActiveAccent; return; }
        y += SlateMetrics.TOGGLE_ROW_H;
        if (SlateWidgets.inside(mx, my, px, y, pw, SlateMetrics.TOGGLE_ROW_H)) { c.showTooltips = !c.showTooltips; return; }
        y += SlateMetrics.TOGGLE_ROW_H;
        if (SlateWidgets.inside(mx, my, px, y, pw, SlateMetrics.TOGGLE_ROW_H)) { c.animationSpeedMode = (c.animationSpeedMode + 1) % 3; return; }
        y += SlateMetrics.TOGGLE_ROW_H;
        if (SlateWidgets.inside(mx, my, px, y, pw, SlateMetrics.TOGGLE_ROW_H)) { c.rememberWindowPositions = !c.rememberWindowPositions; return; }
        y += SlateMetrics.TOGGLE_ROW_H + 3.0D;
        if (SlateWidgets.inside(mx, my, px, y, pw, 15.0D)) { sortAllWindows(); }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        draggingWindow = null;
        draggingSlider = null;
        draggingRange = null;
        draggingColorHue = null;
        draggingColorAlpha = null;
        draggingThemeHue = false;
        draggingThemeBri = false;
        draggingThemeSat = false;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && activeItemList == null) {
            int rawMx = Mouse.getEventX() * this.width / Math.max(1, this.mc.displayWidth);
            int rawMy = this.height - Mouse.getEventY() * this.height / Math.max(1, this.mc.displayHeight) - 1;
            int mx = toUiX(rawMx);
            int my = toUiY(rawMy);
            for (int i = WINDOWS.size() - 1; i >= 0; i--) {
                SlateWindow w = WINDOWS.get(i);
                if (w.open && SlateWidgets.inside(mx, my, w.x, w.y, w.width, w.lastRenderedHeight)) {
                    w.scrollOffset -= (wheel > 0 ? 18.0F : -18.0F);
                    w.scrollOffset = Math.max(0.0F, Math.min(w.maxScroll, w.scrollOffset));
                    break;
                }
            }
        }
    }

    private void commitNumberEdit() {
        if (typingNumber != null) {
            try {
                typingNumber.set(Double.parseDouble(numberEditBuffer.trim()));
            } catch (Throwable ignored) {}
            typingNumber = null;
        }
        if (typingRange != null) {
            try {
                String[] parts = numberEditBuffer.trim().split("[-,\\s]+");
                if (parts.length >= 2) {
                    typingRange.setLow(Double.parseDouble(parts[0]));
                    typingRange.setHigh(Double.parseDouble(parts[1]));
                } else if (parts.length == 1 && !parts[0].isEmpty()) {
                    double v = Double.parseDouble(parts[0]);
                    typingRange.setLow(v);
                    typingRange.setHigh(v);
                }
            } catch (Throwable ignored) {}
            typingRange = null;
        }
        numberEditBuffer = "";
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (listeningMacroIndex >= 0) {
            List<MacroManager.MacroEntry> list = MacroManager.get().getMacros();
            if (listeningMacroIndex < list.size()) {
                list.get(listeningMacroIndex).keyCode = (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_BACK) ? 0 : keyCode;
                MacroManager.get().save();
            }
            listeningMacroIndex = -1;
            return;
        }
        if (listeningMenuKey) {
            if (keyCode != Keyboard.KEY_ESCAPE) SlateClient.get().menuKeyCode = keyCode;
            listeningMenuKey = false;
            return;
        }
        if (listeningProfileCycleKey) {
            SlateClient.get().profileCycleKeyCode = (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_BACK) ? 0 : keyCode;
            listeningProfileCycleKey = false;
            return;
        }
        if (listeningModuleBind != null) {
            listeningModuleBind.setKeyCode((keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_BACK) ? 0 : keyCode);
            listeningModuleBind = null;
            return;
        }
        if (listeningKeySetting != null) {
            listeningKeySetting.setKeyCode((keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_BACK) ? 0 : keyCode);
            listeningKeySetting = null;
            return;
        }

        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (typingNumber != null || typingRange != null) {
                typingNumber = null;
                typingRange = null;
                numberEditBuffer = "";
            } else if (activeItemList != null) {
                activeItemList = null;
                itemListInputFocused = false;
            } else if (docsModalModule != null) {
                docsModalModule = null;
            } else if (!searchQuery.isEmpty() && searchFocused) {
                searchQuery = "";
            } else if (searchFocused || focusedTextSetting != null || creatingProfileFocused || macroInputField != 0) {
                searchFocused = false;
                focusedTextSetting = null;
                creatingProfileFocused = false;
                macroInputField = 0;
            } else {
                requestClose();
            }
            return;
        }

        if (typingNumber != null || typingRange != null) {
            if (keyCode == Keyboard.KEY_RETURN) {
                commitNumberEdit();
            } else {
                numberEditBuffer = applyTextEdit(numberEditBuffer, typedChar, keyCode, 16);
            }
            return;
        }

        if (macroInputField != 0) {
            if (keyCode == Keyboard.KEY_RETURN && !macroMsgInput.trim().isEmpty()) {
                createPendingMacro();
                return;
            }
            if (macroInputField == 1) macroLabelInput = applyTextEdit(macroLabelInput, typedChar, keyCode, 18);
            else if (macroInputField == 2) macroMsgInput = applyTextEdit(macroMsgInput, typedChar, keyCode, 64);
            else if (macroInputField == 3) macroCooldownInput = applyTextEdit(macroCooldownInput, typedChar, keyCode, 6);
            return;
        }

        if (activeItemList != null && itemListInputFocused) {
            if (keyCode == Keyboard.KEY_RETURN && !itemListInput.trim().isEmpty()) {
                activeItemList.addItem(itemListInput);
                itemListInput = "";
            } else {
                itemListInput = applyTextEdit(itemListInput, typedChar, keyCode, 28);
            }
            return;
        }

        if (searchFocused) {
            if (keyCode == Keyboard.KEY_RETURN && !searchQuery.trim().isEmpty()) {
                List<Module> matches = findSearchMatches(searchQuery.trim().toLowerCase());
                if (!matches.isEmpty()) matches.get(0).toggle();
            } else {
                searchQuery = applyTextEdit(searchQuery, typedChar, keyCode, 32);
            }
            return;
        }

        if (focusedTextSetting != null) {
            focusedTextSetting.set(applyTextEdit(focusedTextSetting.get(), typedChar, keyCode, focusedTextSetting.maxLength));
            return;
        }

        if (creatingProfileFocused) {
            if (keyCode == Keyboard.KEY_RETURN && !newProfileName.trim().isEmpty()) {
                ProfileManager.get().saveProfile(newProfileName.trim());
                ProfileManager.get().loadProfile(newProfileName.trim());
                showStatus("Created " + newProfileName.trim());
                newProfileName = "";
                creatingProfileFocused = false;
            } else {
                newProfileName = applyTextEdit(newProfileName, typedChar, keyCode, 20);
            }
        }
    }

    private static String applyTextEdit(String current, char chr, int keyCode, int maxLen) {
        if (keyCode == Keyboard.KEY_BACK) {
            return current.isEmpty() ? "" : current.substring(0, current.length() - 1);
        }
        if (chr >= 32 && chr != 127 && current.length() < maxLen) {
            return current + chr;
        }
        return current;
    }
}

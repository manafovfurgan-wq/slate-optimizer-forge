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

/**
 * Slate UI v2 ClickGUI: flat, quiet, single-accent Vape-style layout powered by
 * SlateTheme, SlateMetrics, SlateMotion, SlateIcons, and SlateWidgets.
 */
public class SlateClickGuiScreen extends GuiScreen {
    private static final List<SlateWindow> WINDOWS = new ArrayList<SlateWindow>();
    private static boolean windowsInitialized = false;
    private static boolean textInputFocused = false;
    private static int accentPresetIndex = 0; // 0 = Emerald (#1F9D6B), 1 = Monochrome (#F0F2F5)

    // Per-module & per-control UI v2 tweens (kept screen-local so Module.java needs zero edits)
    private final Map<String, SlateMotion.Tween> modEnableT = new HashMap<String, SlateMotion.Tween>();
    private final Map<String, SlateMotion.Tween> modHoverT = new HashMap<String, SlateMotion.Tween>();
    private final Map<String, SlateMotion.Tween> modExpandT = new HashMap<String, SlateMotion.Tween>();
    private final Map<String, SlateMotion.Tween> hubHoverT = new HashMap<String, SlateMotion.Tween>();
    private final Map<String, SlateMotion.Tween> boolT = new HashMap<String, SlateMotion.Tween>();

    private final SlateMotion.Tween menuT = new SlateMotion.Tween(0.0F);
    private final SlateMotion.Tween docsT = new SlateMotion.Tween(0.0F);
    private final SlateMotion.Tween modalT = new SlateMotion.Tween(0.0F);
    private boolean closing = false;
    private long lastFrameNanos = 0L;
    private boolean blurShaderActive = false;
    private static final ResourceLocation BLUR_SHADER = new ResourceLocation("shaders/post/blur.json");

    // Drag states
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

    // Click-to-type numeric editing on slider readouts
    private Setting.NumberSetting editingNumber = null;
    private Setting.RangeSetting editingRange = null;
    private String numericEditBuffer = "";

    // Bottom-middle search bar
    private String searchQuery = "";
    private boolean searchFocused = false;
    private int searchFilterMode = 0; // 0 = All, 1 = Mod, 2 = Set

    // Active keybind / text listeners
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

    // Allowed Items modal
    private Setting.ItemListSetting activeItemList = null;
    private String itemListInput = "";
    private boolean itemListInputFocused = false;

    // Docs modal & status toast
    private Module docsModalModule = null;
    private String statusBanner = "";
    private long statusBannerMs = 0L;

    // Delayed hover tooltip (350ms delay + 100ms linear fade)
    private String pendingTipKey = null;
    private String pendingTipTitle = null;
    private String pendingTipBody = null;
    private String pendingTipExtra = null;
    private String activeTipKey = null;
    private long tipHoverStartMs = 0L;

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
        menuT.snap(0.0F);
        menuT.to(1.0F, SlateMotion.MENU_FADE_MS);
        lastFrameNanos = System.nanoTime();
        ensureWindowsCreated();
        applyBlurShader(SlateClient.get().blurBackground);
        reflowOpenWindows(true);

        for (int i = 0; i < WINDOWS.size(); i++) {
            SlateWindow w = WINDOWS.get(i);
            w.clampToScreen(this.width, this.height);
            w.openT.snap(0.0F);
            if (w.open) w.openT.to(1.0F, SlateMotion.WINDOW_OPEN_MS);
        }

        // Snap module & boolean tweens to current states on menu open
        List<Module> all = SlateClient.get().getModules();
        for (int i = 0; i < all.size(); i++) {
            Module m = all.get(i);
            tweenFor(modEnableT, m.id, m.isEnabled() ? 1.0F : 0.0F).snap(m.isEnabled() ? 1.0F : 0.0F);
            tweenFor(modExpandT, m.id, m.expanded ? 1.0F : 0.0F).snap(m.expanded ? 1.0F : 0.0F);
            tweenFor(modHoverT, m.id, 0.0F).snap(0.0F);
            List<Setting> sets = m.getSettings();
            for (int j = 0; j < sets.size(); j++) {
                Setting s = sets.get(j);
                if (s instanceof Setting.BoolSetting) {
                    float v = ((Setting.BoolSetting) s).get() ? 1.0F : 0.0F;
                    tweenFor(boolT, m.id + ":" + s.id, v).snap(v);
                }
            }
        }
    }

    @Override
    public void onGuiClosed() {
        applyBlurShader(false);
        Keyboard.enableRepeatEvents(false);
        clearInteractiveStates();
        textInputFocused = false;
        saveWindowLayout();
        ProfileManager.get().saveActiveProfile();
        MacroManager.get().save();
    }

    private void clearInteractiveStates() {
        docsModalModule = null;
        activeItemList = null;
        searchFocused = false;
        focusedTextSetting = null;
        creatingProfileFocused = false;
        macroInputField = 0;
        itemListInputFocused = false;
        listeningModuleBind = null;
        listeningKeySetting = null;
        listeningMenuKey = false;
        listeningProfileCycleKey = false;
        listeningMacroIndex = -1;
        editingNumber = null;
        editingRange = null;
        numericEditBuffer = "";
    }

    private void requestClose() {
        if (closing) return;
        closing = true;
        menuT.to(0.0F, SlateMotion.WINDOW_CLOSE_MS);
        clearInteractiveStates();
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

    private void ensureWindowsCreated() {
        if (windowsInitialized) {
            // Enforce v2 widths even across screen resizes
            for (int i = 0; i < WINDOWS.size(); i++) {
                SlateWindow w = WINDOWS.get(i);
                if (w.kind == SlateWindow.Kind.MASTER_HUB) w.width = SlateMetrics.HUB_W;
                else if (w.kind == SlateWindow.Kind.CATEGORY) w.width = SlateMetrics.PANEL_W;
                else if (w.kind == SlateWindow.Kind.PROFILES) w.width = SlateMetrics.PANEL_W;
                else if (w.kind == SlateWindow.Kind.MACROS) w.width = 136.0F;
                else if (w.kind == SlateWindow.Kind.UI_THEME) w.width = 134.0F;
                else if (w.kind == SlateWindow.Kind.CREDITS) w.width = SlateMetrics.PANEL_W;
            }
            return;
        }
        windowsInitialized = true;
        WINDOWS.clear();

        float x0 = SlateMetrics.MARGIN_X;
        float y0 = SlateMetrics.MARGIN_Y;
        WINDOWS.add(new SlateWindow("hub", SlateClient.CLIENT_NAME, SlateWindow.Kind.MASTER_HUB, null,
                x0, y0, SlateMetrics.HUB_W, 300.0F, true));

        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            Category c = cats[i];
            boolean defaultOpen = (i < 5); // Combat, Movement, ESP, Visuals, Utility open cleanly on first launch
            WINDOWS.add(new SlateWindow("cat_" + c.name().toLowerCase(), c.displayName,
                    SlateWindow.Kind.CATEGORY, c,
                    x0 + SlateMetrics.HUB_W + SlateMetrics.GAP, y0, SlateMetrics.PANEL_W, 290.0F, defaultOpen));
        }

        WINDOWS.add(new SlateWindow("profiles", "Profiles", SlateWindow.Kind.PROFILES, null,
                x0 + SlateMetrics.HUB_W + SlateMetrics.GAP, y0, SlateMetrics.PANEL_W, 240.0F, false));
        WINDOWS.add(new SlateWindow("macros", "Macros", SlateWindow.Kind.MACROS, null,
                x0 + SlateMetrics.HUB_W + SlateMetrics.GAP, y0, 136.0F, 240.0F, false));
        WINDOWS.add(new SlateWindow("ui_theme", "UI & Theme", SlateWindow.Kind.UI_THEME, null,
                x0 + SlateMetrics.HUB_W + SlateMetrics.GAP, y0, 134.0F, 240.0F, false));
        WINDOWS.add(new SlateWindow("credits", "Credits", SlateWindow.Kind.CREDITS, null,
                x0 + SlateMetrics.HUB_W + SlateMetrics.GAP, y0, SlateMetrics.PANEL_W, 130.0F, false));

        if (SlateClient.get().rememberWindowPositions) {
            for (int i = 0; i < WINDOWS.size(); i++) {
                SlateWindow w = WINDOWS.get(i);
                int[] saved = ProfileManager.get().windowStates.get(w.id);
                if (saved != null && saved.length >= 3) {
                    w.snapPosition(saved[0], saved[1]);
                    w.manuallyPositioned = true;
                    if (w.kind != SlateWindow.Kind.MASTER_HUB) {
                        w.open = (saved[2] == 1);
                    }
                }
            }
        }
    }

    private void reflowOpenWindows(boolean snapNow) {
        SlateWindow hub = getWindowById("hub");
        float startX = (hub != null) ? (hub.x + hub.width + SlateMetrics.GAP)
                : (SlateMetrics.MARGIN_X + SlateMetrics.HUB_W + SlateMetrics.GAP);
        float curX = startX;
        float curY = SlateMetrics.MARGIN_Y;
        float maxRowH = 0.0F;
        float gap = SlateMetrics.GAP;

        for (int i = 0; i < WINDOWS.size(); i++) {
            SlateWindow w = WINDOWS.get(i);
            if (w.kind == SlateWindow.Kind.MASTER_HUB || !w.open || w.manuallyPositioned) continue;

            if (curX + w.width > this.width - SlateMetrics.MARGIN_X && curX > startX) {
                curX = startX;
                curY += Math.max(88.0F, maxRowH) + gap;
                maxRowH = 0.0F;
            }

            if (snapNow || w.openT.get() < 0.05F) w.snapPosition(curX, curY);
            else w.glideTo(curX, curY);

            curX += w.width + gap;
            float estH = Math.min(w.maxHeight, computeWindowContentHeight(w)) + SlateMetrics.HEADER_H;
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

    private void proposeTooltip(String key, String title, String body, String extra) {
        if (!SlateClient.get().showTooltips) return;
        this.pendingTipKey = key;
        this.pendingTipTitle = title;
        this.pendingTipBody = body;
        this.pendingTipExtra = extra;
    }

    private SlateWindow getWindowById(String id) {
        for (int i = 0; i < WINDOWS.size(); i++) {
            if (WINDOWS.get(i).id.equals(id)) return WINDOWS.get(i);
        }
        return null;
    }

    private static SlateMotion.Tween tweenFor(Map<String, SlateMotion.Tween> map, String key, float init) {
        SlateMotion.Tween t = map.get(key);
        if (t == null) {
            t = new SlateMotion.Tween(init);
            map.put(key, t);
        }
        return t;
    }

    private void syncThemeAccent() {
        if (SlateClient.get().chromaActiveAccent) {
            SlateTheme.accent = SlateTheme.activeAccentRgb(0.0F);
            SlateTheme.onAccent = SlateTheme.readableOn(SlateTheme.accent);
        } else if (accentPresetIndex == 1) {
            SlateTheme.applyMonochrome();
        } else {
            SlateTheme.applyEmerald();
        }
    }

    // ------------------------------------------------------------------ render

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        SlateRender2D.resetScissor();
        long now = System.nanoTime();
        float dt = (lastFrameNanos == 0L) ? 0.016F : Math.min(0.05F, (now - lastFrameNanos) / 1_000_000_000.0F);
        lastFrameNanos = now;

        syncThemeAccent();

        pendingTipKey = null;
        pendingTipTitle = null;
        pendingTipBody = null;
        pendingTipExtra = null;

        textInputFocused = searchFocused
                || focusedTextSetting != null
                || creatingProfileFocused
                || itemListInputFocused
                || macroInputField != 0
                || editingNumber != null
                || editingRange != null;

        float p = menuT.update(dt);
        if (closing && p <= 0.01F) {
            this.mc.displayGuiScreen(null);
            return;
        }

        // Update active drags
        if (draggingWindow != null) {
            draggingWindow.snapPosition(mouseX - dragOffsetX, mouseY - dragOffsetY);
            draggingWindow.clampToScreen(this.width, this.height);
        }
        if (draggingSlider != null) {
            float pct = SlateWidgets.pctFromMouse(mouseX, draggingSliderX, draggingSliderW);
            draggingSlider.set(draggingSlider.min + pct * (draggingSlider.max - draggingSlider.min));
        }
        if (draggingRange != null) {
            float pct = SlateWidgets.dualPctFromMouse(mouseX, draggingRangeX, draggingRangeW);
            double val = draggingRange.min + pct * (draggingRange.max - draggingRange.min);
            if (draggingRangeHigh) draggingRange.setHigh(val);
            else draggingRange.setLow(val);
        }
        if (draggingColorHue != null) {
            draggingColorHue.setHue(SlateWidgets.pctFromMouse(mouseX, draggingColorX, draggingColorW));
        }
        if (draggingColorAlpha != null) {
            float pct = SlateWidgets.pctFromMouse(mouseX, draggingColorX, draggingColorW);
            draggingColorAlpha.setOpacity(Math.round(pct * 100.0F));
        }

        docsT.to(docsModalModule != null ? 1.0F : 0.0F, SlateMotion.POPOVER_MS);
        float docsP = docsT.update(dt);
        modalT.to(activeItemList != null ? 1.0F : 0.0F, SlateMotion.POPOVER_MS);
        float modalP = modalT.update(dt);

        // 1. Flat backdrop dim veil
        SlateWidgets.backdropVeil(this.width, this.height, p);

        // 2. Windows back-to-front (fade 0->1 + subtle 4-unit slide up, zero scale)
        for (int i = 0; i < WINDOWS.size(); i++) {
            SlateWindow w = WINDOWS.get(i);
            if (w != draggingWindow) {
                w.x = w.xT.update(dt);
                w.y = w.yT.update(dt);
            }
            float wp = w.openT.update(dt);
            float combined = wp * p;
            if (combined <= 0.01F) continue;
            renderWindow(w, combined, dt, mouseX, mouseY);
        }

        // 3. Bottom-middle floating search bar & upward popover
        renderBottomSearchBar(p, mouseX, mouseY);

        // 4. Floating Allowed Items modal
        if (modalP > 0.01F && activeItemList != null) {
            renderItemListModal(activeItemList, modalP * p, mouseX, mouseY);
        }

        // 5. Detailed "i" Docs overlay
        if (docsP > 0.01F && docsModalModule != null) {
            renderDocsModal(docsModalModule, docsP * p, mouseX, mouseY);
        }

        // 6. Top-center compact HUD toast (2s)
        if (!statusBanner.isEmpty() && System.currentTimeMillis() - statusBannerMs < (long) SlateMotion.TOAST_MS) {
            SlateFontRenderer small = SlateFontRenderer.small();
            float tw = small.getStringWidth(statusBanner) + 16.0F;
            double tx = SlateWidgets.snap((this.width - tw) * 0.5D);
            double ty = 10.0D;
            SlateRender2D.drawRoundedRect(tx, ty, tw, 16.0D, SlateTheme.CORNER_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_WINDOW, 0.96F * p));
            SlateRender2D.drawRoundedOutline(tx, ty, tw, 16.0D, SlateTheme.CORNER_RADIUS, SlateTheme.BORDER_WIDTH, SlateTheme.withAlpha(SlateTheme.accent, 0.45F * p));
            small.drawCenteredString(statusBanner, (float) (tx + tw * 0.5D), small.centerY((float) ty, 16.0F), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, p));
        }

        // 7. Delayed hover tooltip (always on top, suppressed during drag or modals)
        boolean anyDragging = draggingWindow != null || draggingSlider != null || draggingRange != null
                || draggingColorHue != null || draggingColorAlpha != null;
        if (pendingTipKey != null && !anyDragging && docsModalModule == null && activeItemList == null) {
            long nowMs = System.currentTimeMillis();
            if (!pendingTipKey.equals(activeTipKey)) {
                activeTipKey = pendingTipKey;
                tipHoverStartMs = nowMs;
            }
            long elapsed = nowMs - tipHoverStartMs;
            if (elapsed >= (long) SlateMotion.TOOLTIP_DELAY_MS) {
                float tipA = Math.min(1.0F, (elapsed - SlateMotion.TOOLTIP_DELAY_MS) / SlateMotion.TOOLTIP_FADE_MS) * p;
                renderHoverTooltip(mouseX, mouseY, tipA);
            }
        } else {
            activeTipKey = null;
        }

        SlateRender2D.resetScissor();
    }

    private void renderWindow(SlateWindow w, float progress, float dt, int mx, int my) {
        float alpha = progress;
        double wx = SlateWidgets.snap(w.x);
        double wy = SlateWidgets.snap(w.y + 4.0F * (1.0F - progress));

        float maxAllowBody = Math.max(48.0F, this.height - (float) wy - SlateMetrics.HEADER_H - 34.0F);
        float bodyCap = Math.min(w.maxHeight, maxAllowBody);
        float contentH = computeWindowContentHeight(w);
        float visibleBodyH = Math.min(bodyCap, contentH);
        w.maxScroll = Math.max(0.0F, contentH - visibleBodyH);
        if (w.scrollOffset > w.maxScroll) w.scrollOffset = w.maxScroll;
        if (w.scrollOffset < 0.0F) w.scrollOffset = 0.0F;

        double totalH = SlateWidgets.snap(SlateMetrics.HEADER_H + visibleBodyH);
        w.lastRenderedHeight = (float) totalH;

        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer small = SlateFontRenderer.small();

        // Flat body (S1, r3, no outline, no shadow)
        SlateWidgets.panelBody(wx, wy, w.width, totalH, alpha);

        // Header (S2, 22 high)
        if (w.kind == SlateWindow.Kind.MASTER_HUB) {
            renderMasterHubHeader(bold, small, wx, wy, w.width, alpha);
        } else {
            Icon icon = (w.kind == SlateWindow.Kind.CATEGORY && w.category != null)
                    ? SlateIcons.forCategory(w.category.displayName) : null;
            boolean closeHov = SlateWidgets.hitClose(mx, my, wx, wy, w.width);
            SlateWidgets.panelHeader(bold, wx, wy, w.width, w.title, icon, closeHov, true, alpha);
        }

        // Scrollable panel viewport scissor
        double bodyTop = wy + SlateMetrics.HEADER_H;
        SlateRender2D.enableScissor(this.mc, wx, bodyTop, w.width, visibleBodyH);

        double curY = SlateWidgets.snap(bodyTop - w.scrollOffset);
        if (w.kind == SlateWindow.Kind.MASTER_HUB) renderMasterHubBody(w, wx, curY, alpha, dt, mx, my);
        else if (w.kind == SlateWindow.Kind.CATEGORY) renderCategoryBody(w, wx, curY, alpha, dt, mx, my);
        else if (w.kind == SlateWindow.Kind.PROFILES) renderProfilesBody(w, wx, curY, alpha, mx, my);
        else if (w.kind == SlateWindow.Kind.MACROS) renderMacrosBody(w, wx, curY, alpha, mx, my);
        else if (w.kind == SlateWindow.Kind.UI_THEME) renderUiThemeBody(w, wx, curY, alpha, dt, mx, my);
        else if (w.kind == SlateWindow.Kind.CREDITS) renderCreditsBody(w, wx, curY, alpha);

        SlateRender2D.disableScissor();
    }

    private void renderMasterHubHeader(SlateFontRenderer bold, SlateFontRenderer small,
                                       double x, double y, double w, float alpha) {
        double h = SlateMetrics.HEADER_H;
        int bg = SlateTheme.withAlpha(SlateTheme.BG_HEADER, alpha);
        SlateRender2D.drawRoundedRect(x, y, w, h, SlateTheme.CORNER_RADIUS, bg);
        SlateRender2D.drawRect(x, y + h - SlateTheme.CORNER_RADIUS, w, SlateTheme.CORNER_RADIUS, bg);

        String brand = "SLATE";
        double bx = x + SlateMetrics.PAD_X;
        bold.drawString(brand, (float) bx, bold.centerY((float) y, (float) h), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));

        String ver = "v1.0";
        double vw = small.getStringWidth(ver) + 6.0D;
        double vx = bx + bold.getStringWidth(brand) + 4.0D;
        double vy = y + (h - 10.0D) * 0.5D;
        SlateRender2D.drawRoundedRect(vx, vy, vw, 10.0D, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        small.drawCenteredString(ver, (float) (vx + vw * 0.5D), small.centerY((float) vy, 10.0F), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));

        String prof = small.trimToWidth(ProfileManager.get().getActiveProfile(), 34.0F);
        double pw = small.getStringWidth(prof) + 6.0D;
        double px = x + w - SlateMetrics.PAD_X - pw;
        SlateRender2D.drawRoundedRect(px, vy, pw, 10.0D, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        small.drawCenteredString(prof, (float) (px + pw * 0.5D), small.centerY((float) vy, 10.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
    }

    private void renderMasterHubBody(SlateWindow w, double wx, double startY, float alpha, float dt, int mx, int my) {
        double y = startY;
        SlateFontRenderer reg = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();

        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            Category c = cats[i];
            SlateWindow cw = getWindowById("cat_" + c.name().toLowerCase());
            boolean isOpen = cw != null && cw.open;
            int enabledCount = SlateClient.get().countEnabledInCategory(c);

            boolean hov = SlateWidgets.inside(mx, my, wx, y, w.width, SlateMetrics.ROW_H);
            SlateMotion.Tween ht = tweenFor(hubHoverT, "cat_" + c.name(), 0.0F);
            ht.to(hov ? 1.0F : 0.0F, SlateMotion.HOVER_MS);
            float hv = ht.update(dt);

            SlateWidgets.hubRow(reg, small, wx, y, w.width, c.displayName, enabledCount, isOpen, hv, alpha);
            y += SlateMetrics.ROW_H;
        }

        y += 3.0D;
        SlateWidgets.divider(wx + SlateMetrics.PAD_X, y, w.width - SlateMetrics.PAD_X * 2.0D, alpha);
        y += 5.0D;
        small.drawString("OTHER", (float) (wx + SlateMetrics.PAD_X), (float) y, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
        y += 11.0D;

        String[][] other = new String[][]{
                {"profiles", "Profiles"},
                {"macros", "Macros"},
                {"ui_theme", "UI & Theme"},
                {"credits", "Credits"}
        };
        for (int i = 0; i < other.length; i++) {
            SlateWindow ow = getWindowById(other[i][0]);
            boolean isOpen = ow != null && ow.open;
            boolean hov = SlateWidgets.inside(mx, my, wx, y, w.width, SlateMetrics.ROW_H);
            SlateMotion.Tween ht = tweenFor(hubHoverT, other[i][0], 0.0F);
            ht.to(hov ? 1.0F : 0.0F, SlateMotion.HOVER_MS);
            float hv = ht.update(dt);

            if (hv > 0.01F) {
                SlateRender2D.drawRect(wx, y, w.width, SlateMetrics.ROW_H, SlateTheme.withAlpha(SlateTheme.BG_HOVER, hv * alpha));
            }
            int col = SlateTheme.lerpRgb(SlateTheme.TEXT_SECONDARY, SlateTheme.TEXT_PRIMARY, isOpen ? 1.0F : hv);
            reg.drawString(other[i][1], (float) (wx + SlateMetrics.PAD_X), reg.centerY((float) y, SlateMetrics.ROW_H), SlateTheme.withAlpha(col, alpha));
            double rx = wx + w.width - SlateMetrics.PAD_X - 3.0D;
            if (isOpen) {
                SlateRender2D.drawRect(rx - 2.5D, y + SlateMetrics.ROW_H * 0.5D - 0.25D, 5.0D, 0.5D, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            } else {
                SlateIcons.draw(Icon.CHEVRON_RIGHT, rx, y + SlateMetrics.ROW_H * 0.5D, 5.0D, 0.5F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            }
            y += SlateMetrics.ROW_H;
        }
    }

    private void renderCategoryBody(SlateWindow w, double wx, double startY, float alpha, float dt, int mx, int my) {
        List<Module> mods = SlateClient.get().getModulesByCategory(w.category);
        SlateFontRenderer reg = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();

        if (mods.isEmpty()) {
            small.drawCenteredString("No modules", (float) (wx + w.width * 0.5D), (float) (startY + 8.0D), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            return;
        }

        double y = startY;
        for (int i = 0; i < mods.size(); i++) {
            Module m = mods.get(i);
            boolean hov = SlateWidgets.inside(mx, my, wx, y, w.width, SlateMetrics.ROW_H);

            SlateMotion.Tween enT = tweenFor(modEnableT, m.id, m.isEnabled() ? 1.0F : 0.0F);
            SlateMotion.Tween hvT = tweenFor(modHoverT, m.id, 0.0F);
            SlateMotion.Tween exT = tweenFor(modExpandT, m.id, m.expanded ? 1.0F : 0.0F);

            enT.to(m.isEnabled() ? 1.0F : 0.0F, SlateMotion.TOGGLE_MS);
            hvT.to(hov ? 1.0F : 0.0F, SlateMotion.HOVER_MS);
            exT.to(m.expanded ? 1.0F : 0.0F, SlateMotion.DRAWER_MS);

            float en = enT.update(dt);
            float hv = hvT.update(dt);
            float ex = exT.update(dt);

            SlateWidgets.moduleRow(reg, wx, y, w.width, reg.trimToWidth(m.name, w.width - 24.0F), en, hv, alpha);
            y += SlateMetrics.ROW_H;

            if (ex > 0.005F) {
                double fullH = computeModuleDrawerHeight(m);
                double visH = SlateWidgets.beginDrawer(this.mc, wx, y, w.width, fullH, ex, alpha);
                double cx = wx + SlateMetrics.DRAWER_PAD_X;
                double cw = w.width - SlateMetrics.DRAWER_PAD_X * 2.0D;
                double cy = SlateWidgets.snap(y + SlateMetrics.DRAWER_PAD_TOP);

                renderDrawerContents(m, cx, cy, cw, alpha, dt, mx, my);

                SlateWidgets.endDrawer();
                y = SlateWidgets.snap(y + visH);
            }
        }
    }

    private void renderDrawerContents(Module m, double x, double startY, double w, float alpha, float dt, int mx, int my) {
        SlateFontRenderer small = SlateFontRenderer.small();
        double y = startY;
        boolean blink = ((System.currentTimeMillis() / 500L) % 2L == 0L);

        // 1. Drawer top micro-toolbar (Bind pill + Star / Shield / Info)
        String bindTxt = (listeningModuleBind == m) ? "Listening..." : ("Bind: " + SlateInput.getBindName(m.getKeyCode()));
        SlateWidgets.drawerToolbar(small, x, y, w, bindTxt, m.isFavorite(), m.isLegitMode(), alpha);

        if (SlateWidgets.hitBind(mx, my, small, x, y, bindTxt)) {
            proposeTooltip(m.id + ":bind", "Keybind", "Click to assign a key or mouse button.", "Right-click to clear.");
        } else if (SlateWidgets.hitStar(mx, my, x, y, w)) {
            proposeTooltip(m.id + ":star", "Favorite Pin", "Pins " + m.name + " to the top of its category.", null);
        } else if (SlateWidgets.hitShield(mx, my, x, y, w)) {
            proposeTooltip(m.id + ":shield", "Legit Preset",
                    m.hasLegitPreset() ? "Toggles tested legit settings (restores custom values when OFF)." : "No legit preset for this module.", null);
        } else if (SlateWidgets.hitInfo(mx, my, x, y, w)) {
            proposeTooltip(m.id + ":info", "Module Docs", "Open full documentation card for " + m.name + ".", null);
        }
        y += SlateMetrics.TOOLBAR_H + 2.0D;

        // 2. Settings controls
        List<Setting> sets = m.getSettings();
        for (int i = 0; i < sets.size(); i++) {
            Setting s = sets.get(i);
            String tipKey = m.id + ":" + s.id;

            if (s instanceof Setting.BoolSetting) {
                Setting.BoolSetting bs = (Setting.BoolSetting) s;
                SlateMotion.Tween bt = tweenFor(boolT, tipKey, bs.get() ? 1.0F : 0.0F);
                bt.to(bs.get() ? 1.0F : 0.0F, SlateMotion.TOGGLE_MS);
                float on = bt.update(dt);

                SlateWidgets.toggleRow(small, x, y, w, small.trimToWidth(bs.name, (float) (w - 22.0D)), on, alpha);
                if (SlateWidgets.hitToggleRow(mx, my, x, y, w)) {
                    proposeTooltip(tipKey, bs.name, bs.description, formatHints(bs, null));
                }
                y += SlateMetrics.TOGGLE_ROW_H;

            } else if (s instanceof Setting.NumberSetting) {
                Setting.NumberSetting ns = (Setting.NumberSetting) s;
                float pct = (float) Math.max(0.0D, Math.min(1.0D, (ns.get() - ns.min) / Math.max(0.0001D, ns.max - ns.min)));
                String valTxt = (editingNumber == ns) ? (numericEditBuffer + (blink ? "|" : "")) : ns.formatValue();

                SlateWidgets.singleSlider(small, x, y, w, small.trimToWidth(ns.name, (float) (w - small.getStringWidth(valTxt) - 6.0D)), valTxt, pct, alpha);
                if (SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.SINGLE_H)) {
                    proposeTooltip(tipKey, ns.name, ns.description, formatHints(ns, "Click the number to type an exact value."));
                }
                y += SlateMetrics.SINGLE_H;

            } else if (s instanceof Setting.RangeSetting) {
                Setting.RangeSetting rs = (Setting.RangeSetting) s;
                float lo = (float) Math.max(0.0D, Math.min(1.0D, (rs.getLow() - rs.min) / Math.max(0.0001D, rs.max - rs.min)));
                float hi = (float) Math.max(lo, Math.min(1.0D, (rs.getHigh() - rs.min) / Math.max(0.0001D, rs.max - rs.min)));
                String valTxt = (editingRange == rs)
                        ? (numericEditBuffer + (blink ? "|" : ""))
                        : (rs.formatNum(rs.getLow()) + " - " + rs.formatNum(rs.getHigh()));

                SlateWidgets.dualSlider(small, x, y, w, small.trimToWidth(rs.name, (float) (w - small.getStringWidth(valTxt) - 6.0D)), valTxt, lo, hi, alpha);
                if (SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.DUAL_H)) {
                    proposeTooltip(tipKey, rs.name, rs.description, formatHints(rs, "Drag > or < thumbs to set Min <-> Max."));
                }
                y += SlateMetrics.DUAL_H;

            } else if (s instanceof Setting.ColorSetting) {
                Setting.ColorSetting cs = (Setting.ColorSetting) s;
                String tag = cs.isChroma() ? "RGB" : (cs.isPureWhite() ? "WHT" : (cs.getOpacity() + "%"));
                int swatchRgb = cs.resolveRgb(0.0F);
                SlateWidgets.colorSlider(small, x, y, w, small.trimToWidth(cs.name, (float) (w - 34.0D)),
                        tag, swatchRgb, cs.getHue(), cs.getOpacity() / 100.0F, cs.isChroma(), alpha);
                if (SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.COLOR_H)) {
                    proposeTooltip(tipKey, cs.name, cs.description,
                            formatHints(cs, "Swatch LMB: White | RMB: Chroma | Bottom bar: Opacity."));
                }
                y += SlateMetrics.COLOR_H;

            } else if (s instanceof Setting.ModeSetting) {
                Setting.ModeSetting ms = (Setting.ModeSetting) s;
                SlateWidgets.dropdown(small, x, y, w, small.trimToWidth(ms.name, (float) (w - 46.0D)), ms.getMode(), alpha);
                if (SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.DROPDOWN_H)) {
                    proposeTooltip(tipKey, ms.name, ms.description, formatHints(ms, "LMB: dropdown | RMB: quick-cycle."));
                }
                y += SlateMetrics.DROPDOWN_H + 1.0D;

                if (ms.dropdownOpen) {
                    for (int k = 0; k < ms.modes.size(); k++) {
                        boolean mHov = SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.DROPDOWN_OPT_H);
                        SlateWidgets.dropdownOption(small, x, y, w, ms.modes.get(k), k == ms.getIndex(), mHov, alpha);
                        y += SlateMetrics.DROPDOWN_OPT_H;
                    }
                    y += 2.0D;
                }

            } else if (s instanceof Setting.ItemListSetting) {
                Setting.ItemListSetting ils = (Setting.ItemListSetting) s;
                boolean hov = SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.CARD_H);
                SlateWidgets.allowedItemsCard(small, x, y, w, ils.size(), ils.getPreviewSummary(), hov, alpha);
                if (hov) {
                    proposeTooltip(tipKey, ils.name, ils.description, formatHints(ils, "Click to open Allowed Items editor."));
                }
                y += SlateMetrics.CARD_H + 2.0D;

            } else if (s instanceof Setting.KeybindSetting) {
                Setting.KeybindSetting ks = (Setting.KeybindSetting) s;
                boolean hov = SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.TOGGLE_ROW_H);
                if (hov) proposeTooltip(tipKey, ks.name, ks.description, formatHints(ks, "RMB to clear bind."));
                small.drawString(small.trimToWidth(ks.name, (float) (w - 34.0D)), (float) x,
                        small.centerY((float) y, SlateMetrics.TOGGLE_ROW_H), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                String kt = (listeningKeySetting == ks) ? "..." : SlateInput.getBindName(ks.getKeyCode());
                small.drawString(kt, (float) (x + w - small.getStringWidth(kt)),
                        small.centerY((float) y, SlateMetrics.TOGGLE_ROW_H),
                        SlateTheme.withAlpha(listeningKeySetting == ks ? SlateTheme.accent : SlateTheme.TEXT_PRIMARY, alpha));
                y += SlateMetrics.TOGGLE_ROW_H;

            } else if (s instanceof Setting.TextSetting) {
                Setting.TextSetting ts = (Setting.TextSetting) s;
                small.drawString(ts.name, (float) x, (float) (y + 1.0D), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
                SlateWidgets.inputBox(small, x, y + 10.0D, w, 15.0D, ts.get(), "Empty...", focusedTextSetting == ts, blink, alpha);
                if (SlateWidgets.inside(mx, my, x, y, w, 26.0D)) {
                    proposeTooltip(tipKey, ts.name, ts.description, formatHints(ts, null));
                }
                y += 27.0D;

            } else if (s instanceof Setting.ChecklistSetting) {
                // Rendered via PanicModule dedicated checklist below; show compact count for any other module
                if (!(m instanceof PanicModule)) {
                    Setting.ChecklistSetting chk = (Setting.ChecklistSetting) s;
                    small.drawString(chk.name + " (" + chk.getSelected().size() + ")", (float) x,
                            small.centerY((float) y, SlateMetrics.TOGGLE_ROW_H), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                    y += SlateMetrics.TOGGLE_ROW_H;
                }
            }
        }

        // 3. Module-specific quick action widgets (Local Nicker & Panic)
        if (m instanceof LocalNickerModule) {
            double half = (w - 3.0D) * 0.5D;
            boolean hRnd = SlateWidgets.inside(mx, my, x, y, half, SlateMetrics.PRESET_BTN_H);
            boolean hClr = SlateWidgets.inside(mx, my, x + half + 3.0D, y, half, SlateMetrics.PRESET_BTN_H);
            SlateWidgets.microButton(small, x, y, half, SlateMetrics.PRESET_BTN_H, "Random Nick", SlateTheme.accent, hRnd, alpha);
            SlateWidgets.microButton(small, x + half + 3.0D, y, half, SlateMetrics.PRESET_BTN_H, "Clear Aliases", SlateTheme.TEXT_SECONDARY, hClr, alpha);
            y += SlateMetrics.PRESET_BTN_H + 3.0D;
        } else if (m instanceof PanicModule) {
            PanicModule pm = (PanicModule) m;
            double qw = (w - 9.0D) / 4.0D;
            String[] presets = new String[]{"Combat", "ESP", "Vis", "Clear"};
            for (int pIdx = 0; pIdx < presets.length; pIdx++) {
                double bx = x + pIdx * (qw + 3.0D);
                boolean hB = SlateWidgets.inside(mx, my, bx, y, qw, SlateMetrics.PRESET_BTN_H);
                SlateWidgets.microButton(small, bx, y, qw, SlateMetrics.PRESET_BTN_H, presets[pIdx], SlateTheme.TEXT_SECONDARY, hB, alpha);
            }
            y += SlateMetrics.PRESET_BTN_H + 3.0D;

            List<Module> reg = SlateClient.get().getModules();
            for (int rIdx = 0; rIdx < reg.size(); rIdx++) {
                Module target = reg.get(rIdx);
                if (target == pm) continue;
                boolean checked = pm.targetModules.isSelected(target.id);
                SlateWidgets.checkRow(small, x, y, w, small.trimToWidth(target.name, (float) (w - 14.0D)), checked, alpha);
                y += SlateMetrics.CHECK_ROW_H;
            }
            y += 2.0D;
        }

        // 4. Footer: Reset Defaults
        boolean hRst = SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.FOOTER_H);
        SlateWidgets.resetDefaults(small, x, y, w, hRst, alpha);
    }

    private void renderProfilesBody(SlateWindow w, double wx, double startY, float alpha, int mx, int my) {
        SlateFontRenderer reg = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();
        List<String> profiles = ProfileManager.get().listProfiles();
        String active = ProfileManager.get().getActiveProfile();
        boolean blink = ((System.currentTimeMillis() / 500L) % 2L == 0L);

        double y = startY;
        for (int i = 0; i < profiles.size(); i++) {
            String name = profiles.get(i);
            boolean isAct = name.equalsIgnoreCase(active);
            boolean hov = SlateWidgets.inside(mx, my, wx, y, w.width, SlateMetrics.ROW_H);

            int bg = isAct ? SlateTheme.accent : (hov ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE);
            SlateRender2D.drawRect(wx, y, w.width, SlateMetrics.ROW_H, SlateTheme.withAlpha(bg, alpha));
            int txtCol = isAct ? SlateTheme.onAccent : (hov ? SlateTheme.TEXT_HOVER : SlateTheme.TEXT_SECONDARY);
            reg.drawString(reg.trimToWidth(name, w.width - 36.0F), (float) (wx + SlateMetrics.PAD_X),
                    reg.centerY((float) y, SlateMetrics.ROW_H), SlateTheme.withAlpha(txtCol, alpha));

            if (isAct) {
                String tag = "active";
                small.drawString(tag, (float) (wx + w.width - SlateMetrics.PAD_X - small.getStringWidth(tag)),
                        small.centerY((float) y, SlateMetrics.ROW_H), SlateTheme.withAlpha(SlateTheme.onAccent, 0.85F * alpha));
            } else if (!"Default".equalsIgnoreCase(name)) {
                boolean hx = SlateWidgets.inside(mx, my, wx + w.width - 16.0D, y, 16.0D, SlateMetrics.ROW_H);
                SlateIcons.draw(Icon.CLOSE, wx + w.width - SlateMetrics.PAD_X - 3.0D, y + SlateMetrics.ROW_H * 0.5D,
                        5.5D, 0.55F, SlateTheme.withAlpha(hx ? SlateTheme.CLOSE_RED_HOVER : SlateTheme.TEXT_MUTED, alpha));
            }
            y += SlateMetrics.ROW_H;
        }

        double px = wx + SlateMetrics.PAD_X;
        double pw = w.width - SlateMetrics.PAD_X * 2.0D;
        y += 4.0D;

        // New profile input + Add
        double addW = 22.0D;
        SlateWidgets.inputBox(small, px, y, pw - addW - 3.0D, 15.0D, newProfileName, "New profile...", creatingProfileFocused, blink, alpha);
        boolean hAdd = SlateWidgets.inside(mx, my, px + pw - addW, y, addW, 15.0D);
        SlateWidgets.microButton(small, px + pw - addW, y, addW, 15.0D, "Add", SlateTheme.accent, hAdd, alpha);
        y += 19.0D;

        // Cycle key row
        boolean hCyc = SlateWidgets.inside(mx, my, px, y, pw, 15.0D);
        if (hCyc) proposeTooltip("prof:cycle", "Cycle Profile Key", "Rotates through saved profiles in-game.", "RMB to unbind.");
        small.drawString("Cycle Key", (float) px, small.centerY((float) y, 15.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        String cKey = listeningProfileCycleKey ? "Press..." : SlateInput.getBindName(SlateClient.get().profileCycleKeyCode);
        small.drawString(cKey, (float) (px + pw - small.getStringWidth(cKey)), small.centerY((float) y, 15.0F),
                SlateTheme.withAlpha(listeningProfileCycleKey ? SlateTheme.accent : SlateTheme.TEXT_PRIMARY, alpha));
        y += 17.0D;

        // Apply All Legit Presets button
        boolean anyLegit = SlateClient.get().isAnyLegitModeActive();
        boolean hLeg = SlateWidgets.inside(mx, my, px, y, pw, 15.0D);
        SlateWidgets.microButton(small, px, y, pw, 15.0D,
                anyLegit ? "Disable All Legit" : "Apply All Legit Presets", SlateTheme.LEGIT_CYAN, hLeg, alpha);
        y += 18.0D;

        // Export | Import 50/50
        double half = (pw - 3.0D) * 0.5D;
        boolean hExp = SlateWidgets.inside(mx, my, px, y, half, 15.0D);
        boolean hImp = SlateWidgets.inside(mx, my, px + half + 3.0D, y, half, 15.0D);
        SlateWidgets.microButton(small, px, y, half, 15.0D, "Export", SlateTheme.TEXT_SECONDARY, hExp, alpha);
        SlateWidgets.microButton(small, px + half + 3.0D, y, half, 15.0D, "Import", SlateTheme.TEXT_SECONDARY, hImp, alpha);
    }

    private void renderMacrosBody(SlateWindow w, double wx, double startY, float alpha, int mx, int my) {
        SlateFontRenderer small = SlateFontRenderer.small();
        boolean blink = ((System.currentTimeMillis() / 500L) % 2L == 0L);
        double px = wx + SlateMetrics.PAD_X;
        double pw = w.width - SlateMetrics.PAD_X * 2.0D;
        double y = startY + 4.0D;

        SlateWidgets.inputBox(small, px, y, pw, 15.0D, macroLabelInput, "Label (e.g. GG)...", macroInputField == 1, blink, alpha);
        y += 17.0D;
        SlateWidgets.inputBox(small, px, y, pw, 15.0D, macroMsgInput, "Chat / cmd (/who)...", macroInputField == 2, blink, alpha);
        y += 17.0D;

        double createW = 34.0D;
        SlateWidgets.inputBox(small, px, y, pw - createW - 3.0D, 15.0D,
                macroCooldownInput + "ms", "1000ms", macroInputField == 3, blink, alpha);
        boolean hCr = SlateWidgets.inside(mx, my, px + pw - createW, y, createW, 15.0D);
        SlateWidgets.microButton(small, px + pw - createW, y, createW, 15.0D, "Create", SlateTheme.accent, hCr, alpha);
        y += 19.0D;

        SlateWidgets.divider(px, y, pw, alpha);
        y += 4.0D;

        List<MacroManager.MacroEntry> macros = MacroManager.get().getMacros();
        if (macros.isEmpty()) {
            small.drawCenteredString("No macros yet", (float) (wx + w.width * 0.5D), (float) (y + 3.0D), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            return;
        }

        for (int i = 0; i < macros.size(); i++) {
            MacroManager.MacroEntry me = macros.get(i);
            boolean hov = SlateWidgets.inside(mx, my, wx, y, w.width, 16.0D);
            if (hov) SlateRender2D.drawRect(wx, y, w.width, 16.0D, SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
            small.drawString(small.trimToWidth(me.label, (float) (pw - 44.0D)), (float) px, small.centerY((float) y, 16.0F),
                    SlateTheme.withAlpha(me.enabled ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_MUTED, alpha));

            String kTxt = (listeningMacroIndex == i) ? "..." : SlateInput.getBindName(me.keyCode);
            small.drawString(kTxt, (float) (px + pw - 16.0D - small.getStringWidth(kTxt)), small.centerY((float) y, 16.0F),
                    SlateTheme.withAlpha(listeningMacroIndex == i ? SlateTheme.accent : SlateTheme.TEXT_SECONDARY, alpha));

            boolean hx = SlateWidgets.inside(mx, my, px + pw - 11.0D, y, 11.0D, 16.0D);
            SlateIcons.draw(Icon.CLOSE, px + pw - 4.0D, y + 8.0D, 5.5D, 0.55F,
                    SlateTheme.withAlpha(hx ? SlateTheme.CLOSE_RED_HOVER : SlateTheme.TEXT_MUTED, alpha));
            y += 16.0D;
        }
    }

    private void renderUiThemeBody(SlateWindow w, double wx, double startY, float alpha, float dt, int mx, int my) {
        SlateClient c = SlateClient.get();
        SlateFontRenderer small = SlateFontRenderer.small();
        double px = wx + SlateMetrics.PAD_X;
        double pw = w.width - SlateMetrics.PAD_X * 2.0D;
        double y = startY + 3.0D;

        String[] presets = new String[]{"Emerald", "Mono"};
        drawThemeValueRow(small, px, y, pw, "Accent Preset", presets[accentPresetIndex], SlateTheme.accent, alpha, mx, my);
        y += 16.0D;
        drawThemeValueRow(small, px, y, pw, "Menu Key", listeningMenuKey ? "Press..." : SlateInput.getBindName(c.menuKeyCode),
                listeningMenuKey ? SlateTheme.accent : SlateTheme.TEXT_PRIMARY, alpha, mx, my);
        y += 16.0D;

        y = drawThemeToggle(small, "ui:dtap", px, y, pw, "Double-Tap Key", c.menuDoubleTap, alpha, dt);
        y = drawThemeToggle(small, "ui:blur", px, y, pw, "Backdrop Blur", c.blurBackground, alpha, dt);
        y = drawThemeToggle(small, "ui:chroma", px, y, pw, "Chroma Accent", c.chromaActiveAccent, alpha, dt);
        y = drawThemeToggle(small, "ui:tips", px, y, pw, "Hover Tooltips", c.showTooltips, alpha, dt);

        String[] speeds = new String[]{"Snappy", "Smooth", "Instant"};
        drawThemeValueRow(small, px, y, pw, "Motion", speeds[Math.max(0, Math.min(2, c.animationSpeedMode))], SlateTheme.TEXT_PRIMARY, alpha, mx, my);
        y += 16.0D;

        y = drawThemeToggle(small, "ui:pos", px, y, pw, "Save Positions", c.rememberWindowPositions, alpha, dt);
        y += 3.0D;

        boolean hSort = SlateWidgets.inside(mx, my, px, y, pw, 15.0D);
        SlateWidgets.microButton(small, px, y, pw, 15.0D, "Align Grid", SlateTheme.accent, hSort, alpha);
    }

    private void drawThemeValueRow(SlateFontRenderer small, double x, double y, double w,
                                   String left, String right, int rightCol, float alpha, int mx, int my) {
        if (SlateWidgets.inside(mx, my, x, y, w, 16.0D)) {
            SlateRender2D.drawRoundedRect(x - 2.0D, y, w + 4.0D, 15.0D, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
        }
        small.drawString(left, (float) x, small.centerY((float) y, 15.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        small.drawString(right, (float) (x + w - small.getStringWidth(right)), small.centerY((float) y, 15.0F), SlateTheme.withAlpha(rightCol, alpha));
    }

    private double drawThemeToggle(SlateFontRenderer small, String key, double x, double y, double w,
                                   String label, boolean value, float alpha, float dt) {
        SlateMotion.Tween t = tweenFor(boolT, key, value ? 1.0F : 0.0F);
        t.to(value ? 1.0F : 0.0F, SlateMotion.TOGGLE_MS);
        SlateWidgets.toggleRow(small, x, y, w, label, t.update(dt), alpha);
        return y + SlateMetrics.TOGGLE_ROW_H;
    }

    private void renderCreditsBody(SlateWindow w, double wx, double startY, float alpha) {
        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer small = SlateFontRenderer.small();
        float cx = (float) (wx + w.width * 0.5D);
        bold.drawCenteredString("SlateOptimizer", cx, (float) (startY + 6.0D), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
        small.drawCenteredString("v" + SlateClient.CLIENT_VERSION + "  1.8.9 Forge", cx, (float) (startY + 20.0D), SlateTheme.withAlpha(SlateTheme.accent, alpha));
        small.drawCenteredString("Thewier / OnceBest", cx, (float) (startY + 34.0D), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        small.drawCenteredString("getslate.xyz", cx, (float) (startY + 46.0D), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
    }

    private void renderBottomSearchBar(float progress, int mx, int my) {
        double barW = SlateMetrics.SEARCH_W;
        double barH = SlateMetrics.SEARCH_H;
        double barX = SlateWidgets.snap((this.width - barW) * 0.5D);
        double barY = SlateWidgets.snap(this.height - barH - SlateMetrics.SEARCH_BOTTOM_GAP + 4.0D * (1.0F - progress));
        boolean blink = ((System.currentTimeMillis() / 500L) % 2L == 0L);

        String[] filters = new String[]{"All", "Mod", "Set"};
        String filter = filters[searchFilterMode];

        SlateFontRenderer reg = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();

        SlateWidgets.searchBar(reg, small, barX, barY, barW, searchQuery,
                "Search modules or settings...", filter, searchFocused, blink, progress);

        if (SlateWidgets.hitFilterPill(mx, my, small, barX, barY, barW, filter)) {
            proposeTooltip("search:filter", "Search Filter", "Cycles search scope: All -> Modules -> Settings.", null);
        }

        if (!searchQuery.trim().isEmpty()) {
            List<Module> matches = findSearchMatches(searchQuery.trim().toLowerCase());
            int count = Math.min(6, matches.size());
            double popH = Math.max(SlateMetrics.ROW_H + 4.0D, count * SlateMetrics.ROW_H + 4.0D);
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
                    reg.drawString(m.name, (float) (barX + SlateMetrics.PAD_X), reg.centerY((float) ry, SlateMetrics.ROW_H),
                            SlateTheme.withAlpha(m.isEnabled() ? SlateTheme.accent : SlateTheme.TEXT_PRIMARY, progress));
                    String cat = m.category.displayName;
                    small.drawString(cat, (float) (barX + barW - SlateMetrics.PAD_X - small.getStringWidth(cat)),
                            small.centerY((float) ry, SlateMetrics.ROW_H), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, progress));
                }
            }
        }
    }

    private void renderItemListModal(Setting.ItemListSetting ils, float alpha, int mx, int my) {
        SlateRender2D.drawRect(0, 0, this.width, this.height, SlateTheme.withAlpha(SlateTheme.BACKDROP, 0.45F * alpha));
        List<String> items = ils.getItems();
        int showCount = Math.min(9, items.size());
        double mw = SlateMetrics.MODAL_W;
        double mh = SlateMetrics.HEADER_H + 30.0D + Math.max(1, showCount) * SlateMetrics.MODAL_ROW_H + 6.0D;
        double px = SlateWidgets.snap((this.width - mw) * 0.5D);
        double py = SlateWidgets.snap((this.height - mh) * 0.5D + 4.0D * (1.0F - alpha));

        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer small = SlateFontRenderer.small();
        boolean blink = ((System.currentTimeMillis() / 500L) % 2L == 0L);

        boolean closeHov = SlateWidgets.hitClose(mx, my, px, py, mw);
        SlateWidgets.modalFrame(bold, px, py, mw, mh, ils.name, closeHov, alpha);

        double iy = py + SlateMetrics.HEADER_H + 6.0D;
        double inW = mw - SlateMetrics.PAD_X * 2.0D - 19.0D;
        SlateWidgets.inputBox(small, px + SlateMetrics.PAD_X, iy, inW, 16.0D,
                itemListInput, "Add entry (e.g. emerald, 144)...", itemListInputFocused, blink, alpha);

        double plusX = px + mw - SlateMetrics.PAD_X - 16.0D;
        boolean plusHov = SlateWidgets.inside(mx, my, plusX, iy, 16.0D, 16.0D);
        SlateRender2D.drawRoundedRect(plusX, iy, 16.0D, 16.0D, SlateTheme.SMALL_RADIUS,
                SlateTheme.withAlpha(plusHov ? SlateTheme.BG_CONTROL : SlateTheme.BG_INPUT, alpha));
        SlateIcons.draw(Icon.PLUS, plusX + 8.0D, iy + 8.0D, 7.0D, 0.6F, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));

        double ry = iy + 22.0D;
        if (items.isEmpty()) {
            small.drawCenteredString("Whitelist is empty", (float) (px + mw * 0.5D), (float) (ry + 3.0D),
                    SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
        } else {
            for (int i = 0; i < showCount; i++) {
                String entry = items.get(i);
                boolean rmHov = SlateWidgets.inside(mx, my, px + mw - 18.0D, ry, 14.0D, SlateMetrics.MODAL_ROW_H);
                SlateWidgets.listRow(small, px, ry, mw, small.trimToWidth(entry, (float) (mw - 36.0D)), rmHov, alpha);
                ry += SlateMetrics.MODAL_ROW_H;
            }
        }
    }

    private void renderDocsModal(Module m, float alpha, int mx, int my) {
        SlateRender2D.drawRect(0, 0, this.width, this.height, SlateTheme.withAlpha(SlateTheme.BACKDROP, 0.45F * alpha));
        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer reg = SlateFontRenderer.regular();

        double mw = 230.0D;
        List<String> wrapped = reg.wrapText(m.detailedDocs.isEmpty() ? "No documentation provided." : m.detailedDocs, (float) (mw - 18.0D));
        double mh = Math.max(76.0D, SlateMetrics.HEADER_H + 14.0D + wrapped.size() * (reg.getHeight() + 2.5D));
        double px = SlateWidgets.snap((this.width - mw) * 0.5D);
        double py = SlateWidgets.snap((this.height - mh) * 0.5D + 4.0D * (1.0F - alpha));

        boolean closeHov = SlateWidgets.hitClose(mx, my, px, py, mw);
        SlateWidgets.modalFrame(bold, px, py, mw, mh, m.name + "  [" + m.category.displayName + "]", closeHov, alpha);

        double ty = py + SlateMetrics.HEADER_H + 6.0D;
        for (int i = 0; i < wrapped.size(); i++) {
            reg.drawString(wrapped.get(i), (float) (px + SlateMetrics.PAD_X), (float) ty, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
            ty += reg.getHeight() + 2.5D;
        }
    }

    private void renderHoverTooltip(int mx, int my, float alpha) {
        if (pendingTipTitle == null || alpha <= 0.01F) return;
        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer small = SlateFontRenderer.small();
        double maxW = SlateMetrics.TOOLTIP_MAX_W;
        String desc = (pendingTipBody == null) ? "" : pendingTipBody;
        List<String> lines = small.wrapText(desc, (float) (maxW - 10.0D));
        double lh = small.getHeight() + 1.0D;
        double estH = 10.0D + bold.getHeight() + 2.0D + lines.size() * lh
                + ((pendingTipExtra == null || pendingTipExtra.isEmpty()) ? 0.0D : lh + 2.0D);

        double tx = mx + 10.0D;
        double ty = my + 10.0D;
        if (tx + maxW > this.width - 4.0D) tx = mx - maxW - 8.0D;
        if (ty + estH > this.height - 4.0D) ty = my - estH - 8.0D;

        SlateWidgets.tooltip(bold, small, SlateWidgets.snap(tx), SlateWidgets.snap(ty), maxW,
                pendingTipTitle, desc, pendingTipExtra, alpha);
    }

    private static String formatHints(Setting s, String shortcutTip) {
        if (shortcutTip != null && !shortcutTip.isEmpty()) return shortcutTip;
        if (!s.getExampleHint().isEmpty()) return "Ex: " + s.getExampleHint();
        if (!s.getComboHint().isEmpty()) return "Combo: " + s.getComboHint();
        return null;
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

    // -------------------------------------------------------------- layout math

    private float computeWindowContentHeight(SlateWindow w) {
        if (w.kind == SlateWindow.Kind.MASTER_HUB) {
            return Category.values().length * SlateMetrics.ROW_H + 19.0F + 4 * SlateMetrics.ROW_H + 4.0F;
        }
        if (w.kind == SlateWindow.Kind.PROFILES) {
            return ProfileManager.get().listProfiles().size() * SlateMetrics.ROW_H + 78.0F;
        }
        if (w.kind == SlateWindow.Kind.MACROS) {
            return 64.0F + Math.max(1, MacroManager.get().getMacros().size()) * 16.0F + 4.0F;
        }
        if (w.kind == SlateWindow.Kind.UI_THEME) {
            return 148.0F;
        }
        if (w.kind == SlateWindow.Kind.CREDITS) {
            return 62.0F;
        }
        if (w.kind == SlateWindow.Kind.CATEGORY) {
            List<Module> mods = SlateClient.get().getModulesByCategory(w.category);
            if (mods.isEmpty()) return 26.0F;
            float h = 0.0F;
            for (int i = 0; i < mods.size(); i++) {
                Module m = mods.get(i);
                h += SlateMetrics.ROW_H;
                float ex = tweenFor(modExpandT, m.id, m.expanded ? 1.0F : 0.0F).get();
                if (ex > 0.005F) {
                    h += (float) (computeModuleDrawerHeight(m) * ex);
                }
            }
            return h + 2.0F;
        }
        return 60.0F;
    }

    private double computeModuleDrawerHeight(Module m) {
        double h = SlateMetrics.DRAWER_PAD_TOP + SlateMetrics.TOOLBAR_H + 2.0D;
        List<Setting> sets = m.getSettings();
        for (int i = 0; i < sets.size(); i++) {
            Setting s = sets.get(i);
            if (s instanceof Setting.BoolSetting) h += SlateMetrics.TOGGLE_ROW_H;
            else if (s instanceof Setting.NumberSetting) h += SlateMetrics.SINGLE_H;
            else if (s instanceof Setting.RangeSetting) h += SlateMetrics.DUAL_H;
            else if (s instanceof Setting.ColorSetting) h += SlateMetrics.COLOR_H;
            else if (s instanceof Setting.ItemListSetting) h += SlateMetrics.CARD_H + 2.0D;
            else if (s instanceof Setting.TextSetting) h += 27.0D;
            else if (s instanceof Setting.ModeSetting) {
                h += SlateMetrics.DROPDOWN_H + 1.0D;
                if (((Setting.ModeSetting) s).dropdownOpen) {
                    h += ((Setting.ModeSetting) s).modes.size() * SlateMetrics.DROPDOWN_OPT_H + 2.0D;
                }
            } else if (s instanceof Setting.ChecklistSetting) {
                if (!(m instanceof PanicModule)) h += SlateMetrics.TOGGLE_ROW_H;
            } else {
                h += SlateMetrics.TOGGLE_ROW_H;
            }
        }
        if (m instanceof LocalNickerModule) {
            h += SlateMetrics.PRESET_BTN_H + 3.0D;
        } else if (m instanceof PanicModule) {
            h += SlateMetrics.PRESET_BTN_H + 3.0D
                    + Math.max(0, SlateClient.get().getModules().size() - 1) * SlateMetrics.CHECK_ROW_H + 2.0D;
        }
        h += SlateMetrics.FOOTER_H + SlateMetrics.DRAWER_PAD_BOTTOM;
        return h;
    }

    // ------------------------------------------------------------- mouse input

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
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
            handleItemListModalClick(mouseX, mouseY);
            return;
        }

        // Commit any open numeric edit before shifting focus
        commitNumericEdit();

        searchFocused = false;
        focusedTextSetting = null;
        creatingProfileFocused = false;
        macroInputField = 0;
        itemListInputFocused = false;

        // 1. Bottom-middle search bar & upward popover (top-most after modals)
        double barW = SlateMetrics.SEARCH_W;
        double barH = SlateMetrics.SEARCH_H;
        double barX = SlateWidgets.snap((this.width - barW) * 0.5D);
        double barY = SlateWidgets.snap(this.height - barH - SlateMetrics.SEARCH_BOTTOM_GAP);

        if (!searchQuery.trim().isEmpty()) {
            List<Module> matches = findSearchMatches(searchQuery.trim().toLowerCase());
            int count = Math.min(6, matches.size());
            double popH = Math.max(SlateMetrics.ROW_H + 4.0D, count * SlateMetrics.ROW_H + 4.0D);
            double popY = SlateWidgets.snap(barY - popH - 4.0D);
            if (SlateWidgets.inside(mouseX, mouseY, barX, popY, barW, popH)) {
                for (int i = 0; i < count; i++) {
                    double ry = popY + 2.0D + i * SlateMetrics.ROW_H;
                    if (SlateWidgets.inside(mouseX, mouseY, barX, ry, barW, SlateMetrics.ROW_H)) {
                        Module m = matches.get(i);
                        if (mouseButton == 0) {
                            m.toggle();
                        } else {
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

        String[] filters = new String[]{"All", "Mod", "Set"};
        if (SlateWidgets.inside(mouseX, mouseY, barX, barY, barW, barH)) {
            if (SlateWidgets.hitFilterPill(mouseX, mouseY, SlateFontRenderer.small(), barX, barY, barW, filters[searchFilterMode])) {
                searchFilterMode = (searchFilterMode + 1) % 3;
                return;
            }
            searchFocused = true;
            return;
        }

        // 2. Windows front-to-back
        for (int i = WINDOWS.size() - 1; i >= 0; i--) {
            SlateWindow w = WINDOWS.get(i);
            if (!w.open) continue;
            double wx = SlateWidgets.snap(w.x);
            double wy = SlateWidgets.snap(w.y);
            if (!SlateWidgets.inside(mouseX, mouseY, wx, wy, w.width, w.lastRenderedHeight)) continue;

            // Bring clicked window to front
            WINDOWS.remove(i);
            WINDOWS.add(w);

            if (mouseY <= wy + SlateMetrics.HEADER_H) {
                if (w.kind != SlateWindow.Kind.MASTER_HUB && SlateWidgets.hitClose(mouseX, mouseY, wx, wy, w.width)) {
                    toggleWindow(w);
                    return;
                }
                if (mouseButton == 0) {
                    draggingWindow = w;
                    w.manuallyPositioned = true;
                    dragOffsetX = mouseX - w.x;
                    dragOffsetY = mouseY - w.y;
                }
                return;
            }

            double curY = SlateWidgets.snap(wy + SlateMetrics.HEADER_H - w.scrollOffset);
            if (w.kind == SlateWindow.Kind.MASTER_HUB) handleMasterHubClick(w, wx, curY, mouseX, mouseY);
            else if (w.kind == SlateWindow.Kind.CATEGORY) handleCategoryClick(w, wx, curY, mouseX, mouseY, mouseButton);
            else if (w.kind == SlateWindow.Kind.PROFILES) handleProfilesClick(w, wx, curY, mouseX, mouseY, mouseButton);
            else if (w.kind == SlateWindow.Kind.MACROS) handleMacrosClick(w, wx, curY, mouseX, mouseY, mouseButton);
            else if (w.kind == SlateWindow.Kind.UI_THEME) handleUiThemeClick(w, wx, curY, mouseX, mouseY);
            return;
        }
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
        y += 19.0D;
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
                if (btn == 1) {
                    expandModuleExclusive(m);
                } else if (btn == 2) {
                    listeningModuleBind = m;
                } else if (btn == 0) {
                    m.toggle();
                }
                return;
            }
            y += SlateMetrics.ROW_H;

            float ex = tweenFor(modExpandT, m.id, m.expanded ? 1.0F : 0.0F).get();
            if (ex > 0.005F) {
                double fullH = computeModuleDrawerHeight(m);
                double visH = fullH * ex;
                if (ex > 0.5F && SlateWidgets.inside(mx, my, wx, y, w.width, visH)) {
                    double cx = wx + SlateMetrics.DRAWER_PAD_X;
                    double cw = w.width - SlateMetrics.DRAWER_PAD_X * 2.0D;
                    handleDrawerClick(m, cx, SlateWidgets.snap(y + SlateMetrics.DRAWER_PAD_TOP), cw, mx, my, btn);
                    return;
                }
                y = SlateWidgets.snap(y + visH);
            }
        }
    }

    private void handleDrawerClick(Module m, double x, double startY, double w, int mx, int my, int btn) {
        SlateFontRenderer small = SlateFontRenderer.small();
        double y = startY;
        String bindTxt = (listeningModuleBind == m) ? "Listening..." : ("Bind: " + SlateInput.getBindName(m.getKeyCode()));

        // 1. Drawer toolbar
        if (SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.TOOLBAR_H)) {
            if (SlateWidgets.hitBind(mx, my, small, x, y, bindTxt)) {
                if (btn == 1) m.setKeyCode(0);
                else listeningModuleBind = m;
            } else if (SlateWidgets.hitStar(mx, my, x, y, w)) {
                m.toggleFavorite();
            } else if (SlateWidgets.hitShield(mx, my, x, y, w)) {
                if (m.hasLegitPreset()) {
                    m.toggleLegitMode();
                    showStatus(m.name + (m.isLegitMode() ? " -> Legit ON" : " -> Custom"));
                }
            } else if (SlateWidgets.hitInfo(mx, my, x, y, w)) {
                docsModalModule = m;
            }
            return;
        }
        y += SlateMetrics.TOOLBAR_H + 2.0D;

        // 2. Settings
        List<Setting> sets = m.getSettings();
        for (int i = 0; i < sets.size(); i++) {
            Setting s = sets.get(i);
            if (s instanceof Setting.BoolSetting) {
                if (SlateWidgets.hitToggleRow(mx, my, x, y, w)) {
                    ((Setting.BoolSetting) s).toggle();
                    return;
                }
                y += SlateMetrics.TOGGLE_ROW_H;

            } else if (s instanceof Setting.NumberSetting) {
                Setting.NumberSetting ns = (Setting.NumberSetting) s;
                if (SlateWidgets.hitValue(mx, my, small, x, y, w, ns.formatValue())) {
                    editingNumber = ns;
                    numericEditBuffer = String.valueOf(ns.get());
                    return;
                }
                if (SlateWidgets.hitRail(mx, my, x, y, w)) {
                    draggingSlider = ns;
                    draggingSliderX = x;
                    draggingSliderW = w;
                    float pct = SlateWidgets.pctFromMouse(mx, x, w);
                    ns.set(ns.min + pct * (ns.max - ns.min));
                    return;
                }
                y += SlateMetrics.SINGLE_H;

            } else if (s instanceof Setting.RangeSetting) {
                Setting.RangeSetting rs = (Setting.RangeSetting) s;
                String valTxt = rs.formatNum(rs.getLow()) + " - " + rs.formatNum(rs.getHigh());
                if (SlateWidgets.hitValue(mx, my, small, x, y, w, valTxt)) {
                    editingRange = rs;
                    numericEditBuffer = rs.formatNum(rs.getLow()) + "-" + rs.formatNum(rs.getHigh());
                    return;
                }
                if (SlateWidgets.inside(mx, my, x - 3.0D, y + 10.0D, w + 6.0D, 12.0D)) {
                    draggingRange = rs;
                    draggingRangeX = x;
                    draggingRangeW = w;
                    float pct = SlateWidgets.dualPctFromMouse(mx, x, w);
                    float lo = (float) ((rs.getLow() - rs.min) / Math.max(0.0001D, rs.max - rs.min));
                    float hi = (float) ((rs.getHigh() - rs.min) / Math.max(0.0001D, rs.max - rs.min));
                    draggingRangeHigh = !SlateWidgets.closerToLow(pct, lo, hi);
                    double val = rs.min + pct * (rs.max - rs.min);
                    if (draggingRangeHigh) rs.setHigh(val);
                    else rs.setLow(val);
                    return;
                }
                y += SlateMetrics.DUAL_H;

            } else if (s instanceof Setting.ColorSetting) {
                Setting.ColorSetting cs = (Setting.ColorSetting) s;
                if (SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.COLOR_H)) {
                    if (btn == 1) {
                        cs.setChroma(!cs.isChroma());
                        return;
                    }
                    if (SlateWidgets.hitSwatch(mx, my, x, y, w)) {
                        cs.setPureWhite(!cs.isPureWhite());
                        return;
                    }
                    draggingColorX = x;
                    draggingColorW = w;
                    if (SlateWidgets.hitOpacityBar(mx, my, x, y, w)) {
                        draggingColorAlpha = cs;
                        cs.setOpacity(Math.round(SlateWidgets.pctFromMouse(mx, x, w) * 100.0F));
                    } else if (SlateWidgets.hitHueBar(mx, my, x, y, w)) {
                        draggingColorHue = cs;
                        cs.setHue(SlateWidgets.pctFromMouse(mx, x, w));
                    }
                    return;
                }
                y += SlateMetrics.COLOR_H;

            } else if (s instanceof Setting.ModeSetting) {
                Setting.ModeSetting ms = (Setting.ModeSetting) s;
                if (SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.DROPDOWN_H)) {
                    if (btn == 1) ms.cycle();
                    else ms.dropdownOpen = !ms.dropdownOpen;
                    return;
                }
                y += SlateMetrics.DROPDOWN_H + 1.0D;
                if (ms.dropdownOpen) {
                    for (int k = 0; k < ms.modes.size(); k++) {
                        if (SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.DROPDOWN_OPT_H)) {
                            ms.setIndex(k);
                            ms.dropdownOpen = false;
                            return;
                        }
                        y += SlateMetrics.DROPDOWN_OPT_H;
                    }
                    y += 2.0D;
                }

            } else if (s instanceof Setting.ItemListSetting) {
                if (SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.CARD_H)) {
                    activeItemList = (Setting.ItemListSetting) s;
                    itemListInput = "";
                    itemListInputFocused = true;
                    return;
                }
                y += SlateMetrics.CARD_H + 2.0D;

            } else if (s instanceof Setting.KeybindSetting) {
                if (SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.TOGGLE_ROW_H)) {
                    Setting.KeybindSetting ks = (Setting.KeybindSetting) s;
                    if (btn == 1) ks.setKeyCode(0);
                    else listeningKeySetting = ks;
                    return;
                }
                y += SlateMetrics.TOGGLE_ROW_H;

            } else if (s instanceof Setting.TextSetting) {
                if (SlateWidgets.inside(mx, my, x, y + 8.0D, w, 18.0D)) {
                    focusedTextSetting = (Setting.TextSetting) s;
                    return;
                }
                y += 27.0D;

            } else if (s instanceof Setting.ChecklistSetting) {
                if (!(m instanceof PanicModule)) {
                    y += SlateMetrics.TOGGLE_ROW_H;
                }
            }
        }

        // 3. Module-specific quick actions
        if (m instanceof LocalNickerModule) {
            LocalNickerModule ln = (LocalNickerModule) m;
            double half = (w - 3.0D) * 0.5D;
            if (SlateWidgets.inside(mx, my, x, y, half, SlateMetrics.PRESET_BTN_H)) {
                ln.randomizeNick();
                showStatus("Nick: " + ln.spoofedName.get());
                return;
            }
            if (SlateWidgets.inside(mx, my, x + half + 3.0D, y, half, SlateMetrics.PRESET_BTN_H)) {
                ln.resetAliases();
                showStatus("Aliases cleared");
                return;
            }
            y += SlateMetrics.PRESET_BTN_H + 3.0D;
        } else if (m instanceof PanicModule) {
            PanicModule pm = (PanicModule) m;
            double qw = (w - 9.0D) / 4.0D;
            for (int pIdx = 0; pIdx < 4; pIdx++) {
                double bx = x + pIdx * (qw + 3.0D);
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
                if (SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.CHECK_ROW_H)) {
                    pm.targetModules.toggle(target.id);
                    return;
                }
                y += SlateMetrics.CHECK_ROW_H;
            }
            y += 2.0D;
        }

        // 4. Reset Defaults footer
        if (SlateWidgets.inside(mx, my, x, y, w, SlateMetrics.FOOTER_H)) {
            m.resetSettings();
            showStatus(m.name + " reset");
        }
    }

    private void handleProfilesClick(SlateWindow w, double wx, double startY, int mx, int my, int btn) {
        double y = startY;
        List<String> profiles = ProfileManager.get().listProfiles();
        for (int i = 0; i < profiles.size(); i++) {
            String name = profiles.get(i);
            if (SlateWidgets.inside(mx, my, wx, y, w.width, SlateMetrics.ROW_H)) {
                if (!"Default".equalsIgnoreCase(name) && !name.equalsIgnoreCase(ProfileManager.get().getActiveProfile())
                        && mx >= wx + w.width - 16.0D) {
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
        y += 4.0D;

        double addW = 22.0D;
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
        y += 17.0D;

        if (SlateWidgets.inside(mx, my, px, y, pw, 15.0D)) {
            boolean next = !SlateClient.get().isAnyLegitModeActive();
            SlateClient.get().setAllLegitMode(next);
            showStatus(next ? "All Legit Presets ON" : "Custom settings restored");
            return;
        }
        y += 18.0D;

        double half = (pw - 3.0D) * 0.5D;
        if (SlateWidgets.inside(mx, my, px, y, half, 15.0D)) {
            try {
                String code = ProfileManager.get().exportActiveToBase64();
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(code), null);
                showStatus("Profile copied");
            } catch (Throwable ignored) {}
        } else if (SlateWidgets.inside(mx, my, px + half + 3.0D, y, half, 15.0D)) {
            try {
                String clip = (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
                showStatus(ProfileManager.get().importFromBase64(clip) ? "Profile imported" : "Invalid clipboard");
            } catch (Throwable ignored) {}
        }
    }

    private void handleMacrosClick(SlateWindow w, double wx, double startY, int mx, int my, int btn) {
        double px = wx + SlateMetrics.PAD_X;
        double pw = w.width - SlateMetrics.PAD_X * 2.0D;
        double y = startY + 4.0D;

        if (SlateWidgets.inside(mx, my, px, y, pw, 15.0D)) { macroInputField = 1; return; }
        y += 17.0D;
        if (SlateWidgets.inside(mx, my, px, y, pw, 15.0D)) { macroInputField = 2; return; }
        y += 17.0D;

        double createW = 34.0D;
        if (SlateWidgets.inside(mx, my, px, y, pw - createW - 3.0D, 15.0D)) { macroInputField = 3; return; }
        if (SlateWidgets.inside(mx, my, px + pw - createW, y, createW, 15.0D)) {
            createPendingMacro();
            return;
        }
        y += 23.0D;

        List<MacroManager.MacroEntry> macros = MacroManager.get().getMacros();
        for (int i = 0; i < macros.size(); i++) {
            MacroManager.MacroEntry me = macros.get(i);
            if (SlateWidgets.inside(mx, my, wx, y, w.width, 16.0D)) {
                if (mx >= px + pw - 12.0D) {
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
                }
                return;
            }
            y += 16.0D;
        }
    }

    private void handleUiThemeClick(SlateWindow w, double wx, double startY, int mx, int my) {
        SlateClient c = SlateClient.get();
        double px = wx + SlateMetrics.PAD_X;
        double pw = w.width - SlateMetrics.PAD_X * 2.0D;
        double y = startY + 3.0D;

        if (SlateWidgets.inside(mx, my, px, y, pw, 16.0D)) {
            accentPresetIndex = (accentPresetIndex + 1) % 2;
            c.chromaActiveAccent = false;
            syncThemeAccent();
            return;
        }
        y += 16.0D;
        if (SlateWidgets.inside(mx, my, px, y, pw, 16.0D)) { listeningMenuKey = true; return; }
        y += 16.0D;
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
        if (SlateWidgets.inside(mx, my, px, y, pw, 16.0D)) { c.animationSpeedMode = (c.animationSpeedMode + 1) % 3; return; }
        y += 16.0D;
        if (SlateWidgets.inside(mx, my, px, y, pw, SlateMetrics.TOGGLE_ROW_H)) { c.rememberWindowPositions = !c.rememberWindowPositions; return; }
        y += SlateMetrics.TOGGLE_ROW_H + 3.0D;
        if (SlateWidgets.inside(mx, my, px, y, pw, 15.0D)) { sortAllWindows(); }
    }

    private void handleItemListModalClick(int mx, int my) {
        List<String> items = activeItemList.getItems();
        int showCount = Math.min(9, items.size());
        double mw = SlateMetrics.MODAL_W;
        double mh = SlateMetrics.HEADER_H + 30.0D + Math.max(1, showCount) * SlateMetrics.MODAL_ROW_H + 6.0D;
        double px = SlateWidgets.snap((this.width - mw) * 0.5D);
        double py = SlateWidgets.snap((this.height - mh) * 0.5D);

        if (!SlateWidgets.inside(mx, my, px, py, mw, mh) || SlateWidgets.hitClose(mx, my, px, py, mw)) {
            activeItemList = null;
            itemListInputFocused = false;
            return;
        }

        double iy = py + SlateMetrics.HEADER_H + 6.0D;
        double inW = mw - SlateMetrics.PAD_X * 2.0D - 19.0D;
        if (SlateWidgets.inside(mx, my, px + SlateMetrics.PAD_X, iy, inW, 16.0D)) {
            itemListInputFocused = true;
            return;
        }
        double plusX = px + mw - SlateMetrics.PAD_X - 16.0D;
        if (SlateWidgets.inside(mx, my, plusX, iy, 16.0D, 16.0D)) {
            if (!itemListInput.trim().isEmpty()) {
                activeItemList.addItem(itemListInput.trim());
                itemListInput = "";
            }
            return;
        }

        double ry = iy + 22.0D;
        for (int i = 0; i < showCount; i++) {
            if (SlateWidgets.inside(mx, my, px + mw - 18.0D, ry, 14.0D, SlateMetrics.MODAL_ROW_H)) {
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
        // Release text focus if collapsing a drawer
        if (!next) {
            focusedTextSetting = null;
            editingNumber = null;
            editingRange = null;
        }
    }

    private void createPendingMacro() {
        String msg = macroMsgInput.trim();
        if (msg.isEmpty()) return;
        String lbl = macroLabelInput.trim().isEmpty() ? msg : macroLabelInput.trim();
        int cd = 1000;
        try { cd = Integer.parseInt(macroCooldownInput.trim()); } catch (Throwable ignored) {}
        MacroManager.get().addMacro(lbl, msg, 0, cd);
        macroLabelInput = "";
        macroMsgInput = "";
        macroInputField = 0;
        showStatus("Macro created");
    }

    private void commitNumericEdit() {
        if (editingNumber != null) {
            try {
                editingNumber.set(Double.parseDouble(numericEditBuffer.trim()));
            } catch (Throwable ignored) {}
            editingNumber = null;
            numericEditBuffer = "";
        } else if (editingRange != null) {
            try {
                String[] parts = numericEditBuffer.trim().split("[-,\\s]+");
                if (parts.length >= 2) {
                    editingRange.setLow(Double.parseDouble(parts[0]));
                    editingRange.setHigh(Double.parseDouble(parts[1]));
                }
            } catch (Throwable ignored) {}
            editingRange = null;
            numericEditBuffer = "";
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        draggingWindow = null;
        draggingSlider = null;
        draggingRange = null;
        draggingColorHue = null;
        draggingColorAlpha = null;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && activeItemList == null && docsModalModule == null) {
            int mx = Mouse.getEventX() * this.width / Math.max(1, this.mc.displayWidth);
            int my = this.height - Mouse.getEventY() * this.height / Math.max(1, this.mc.displayHeight) - 1;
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

    // ------------------------------------------------------------- keyboard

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
            if (editingNumber != null || editingRange != null) {
                editingNumber = null;
                editingRange = null;
                numericEditBuffer = "";
            } else if (activeItemList != null) {
                activeItemList = null;
                itemListInputFocused = false;
            } else if (docsModalModule != null) {
                docsModalModule = null;
            } else if (searchFocused && !searchQuery.isEmpty()) {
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

        if (editingNumber != null || editingRange != null) {
            if (keyCode == Keyboard.KEY_RETURN) {
                commitNumericEdit();
            } else {
                numericEditBuffer = applyTextEdit(numericEditBuffer, typedChar, keyCode, 16);
            }
            return;
        }

        if (macroInputField != 0) {
            if (keyCode == Keyboard.KEY_RETURN) {
                createPendingMacro();
                return;
            }
            if (macroInputField == 1) macroLabelInput = applyTextEdit(macroLabelInput, typedChar, keyCode, 18);
            else if (macroInputField == 2) macroMsgInput = applyTextEdit(macroMsgInput, typedChar, keyCode, 64);
            else if (macroInputField == 3) macroCooldownInput = applyTextEdit(macroCooldownInput, typedChar, keyCode, 5);
            return;
        }

        if (activeItemList != null && itemListInputFocused) {
            if (keyCode == Keyboard.KEY_RETURN && !itemListInput.trim().isEmpty()) {
                activeItemList.addItem(itemListInput.trim());
                itemListInput = "";
            } else {
                itemListInput = applyTextEdit(itemListInput, typedChar, keyCode, 28);
            }
            return;
        }

        if (searchFocused) {
            if (keyCode == Keyboard.KEY_RETURN && !searchQuery.trim().isEmpty()) {
                List<Module> hits = findSearchMatches(searchQuery.trim().toLowerCase());
                if (!hits.isEmpty()) hits.get(0).toggle();
                return;
            }
            searchQuery = applyTextEdit(searchQuery, typedChar, keyCode, 32);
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

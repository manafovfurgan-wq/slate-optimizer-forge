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

    // Macro window state
    private int listeningMacroIndex = -1;
    private int macroInputField = 0; // 0 = none, 1 = label, 2 = message, 3 = cooldown
    private String macroLabelInput = "";
    private String macroMsgInput = "";
    private String macroCooldownInput = "1000";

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
        macroInputField = 0;
        saveWindowLayout();
        ProfileManager.get().saveActiveProfile();
        MacroManager.get().save();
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
        menuSpring.setTarget(0.0F);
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
    }

    private void ensureWindowsCreated() {
        if (windowsInitialized) return;
        windowsInitialized = true;
        WINDOWS.clear();

        float hubH = 260.0F;
        float hubY = Math.max(20.0F, (this.height - hubH) * 0.5F);
        WINDOWS.add(new SlateWindow("hub", SlateClient.CLIENT_NAME, SlateWindow.Kind.MASTER_HUB, null, 14.0F, hubY, 138.0F, 320.0F, true));

        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            Category c = cats[i];
            WINDOWS.add(new SlateWindow("cat_" + c.name().toLowerCase(), c.displayName, SlateWindow.Kind.CATEGORY, c, 160.0F, 22.0F, 154.0F, 275.0F, false));
        }

        WINDOWS.add(new SlateWindow("profiles", "Profiles", SlateWindow.Kind.PROFILES, null, 160.0F, 22.0F, 154.0F, 250.0F, false));
        WINDOWS.add(new SlateWindow("macros", "Macros", SlateWindow.Kind.MACROS, null, 160.0F, 22.0F, 164.0F, 260.0F, false));
        WINDOWS.add(new SlateWindow("ui_theme", "UI & Theme", SlateWindow.Kind.UI_THEME, null, 160.0F, 22.0F, 162.0F, 260.0F, false));
        WINDOWS.add(new SlateWindow("credits", "Credits", SlateWindow.Kind.CREDITS, null, 160.0F, 22.0F, 148.0F, 150.0F, false));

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
        float startX = (hub != null) ? (hub.x + hub.width + 8.0F) : 160.0F;
        float curX = startX;
        float curY = 20.0F;
        float maxRowH = 0.0F;
        float gap = 8.0F;

        for (int i = 0; i < WINDOWS.size(); i++) {
            SlateWindow w = WINDOWS.get(i);
            if (w.kind == SlateWindow.Kind.MASTER_HUB || !w.open || w.manuallyPositioned) continue;

            if (curX + w.width > this.width - 10.0F && curX > startX) {
                curX = startX;
                curY += Math.max(96.0F, maxRowH) + gap;
                maxRowH = 0.0F;
            }

            if (snapNow || w.openSpring.value < 0.05F) w.snapPosition(curX, curY);
            else w.glideTo(curX, curY);

            curX += w.width + gap;
            float estH = Math.min(w.maxHeight, computeWindowContentHeight(w)) + 28.0F;
            if (estH > maxRowH) maxRowH = estH;
        }
    }

    private void sortAllWindows() {
        SlateWindow hub = getWindowById("hub");
        if (hub != null) {
            hub.manuallyPositioned = false;
            float hubH = Math.min(hub.maxHeight, computeWindowContentHeight(hub)) + 28.0F;
            hub.glideTo(14.0F, Math.max(20.0F, (this.height - hubH) * 0.5F));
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

    private void setTooltip(String title, String body, String extra) {
        if (!SlateClient.get().showTooltips) return;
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

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.nanoTime();
        float dt = (lastFrameNanos == 0L) ? 0.016F : Math.min(0.05F, (now - lastFrameNanos) / 1_000_000_000.0F);
        lastFrameNanos = now;

        tipTitle = null;
        tipBody = null;
        tipExtra = null;

        textInputFocused = searchFocused || focusedTextSetting != null || creatingProfileFocused || itemListInputFocused || macroInputField != 0;

        float p = menuSpring.update(dt, closing ? 0.18F : 0.26F);
        if (closing && p <= 0.02F) {
            this.mc.displayGuiScreen(null);
            return;
        }

        if (draggingWindow != null) {
            draggingWindow.snapPosition(mouseX - dragOffsetX, mouseY - dragOffsetY);
            draggingWindow.clampToScreen(this.width, this.height);
        }
        if (draggingSlider != null) {
            double pct = Math.max(0.0D, Math.min(1.0D, (mouseX - draggingSliderX) / Math.max(1.0D, draggingSliderW)));
            draggingSlider.set(draggingSlider.min + pct * (draggingSlider.max - draggingSlider.min));
        }
        if (draggingRange != null) {
            double pct = Math.max(0.0D, Math.min(1.0D, (mouseX - draggingRangeX) / Math.max(1.0D, draggingRangeW)));
            double val = draggingRange.min + pct * (draggingRange.max - draggingRange.min);
            if (draggingRangeHigh) draggingRange.setHigh(val);
            else draggingRange.setLow(val);
        }
        if (draggingColorHue != null) {
            float pct = (float) Math.max(0.0D, Math.min(1.0D, (mouseX - draggingColorX) / Math.max(1.0D, draggingColorW)));
            draggingColorHue.setHue(pct);
        }
        if (draggingColorAlpha != null) {
            double pct = Math.max(0.0D, Math.min(1.0D, (mouseX - draggingColorX) / Math.max(1.0D, draggingColorW)));
            draggingColorAlpha.setOpacity((int) Math.round(pct * 100.0D));
        }

        docsSpring.setTarget(docsModalModule != null ? 1.0F : 0.0F);
        float docsP = docsSpring.update(dt, docsModalModule != null ? 0.22F : 0.16F);

        if (SlateClient.get().blurBackground) {
            SlateRender2D.drawRect(0, 0, this.width, this.height, SlateTheme.withAlpha(0x0A0B0E, 0.42F * p));
        } else {
            SlateRender2D.drawRect(0, 0, this.width, this.height, SlateTheme.withAlpha(0x0A0B0E, 0.22F * p));
        }

        if (SlateClient.get().cursorGlow) {
            drawCursorGlowEffect(mouseX, mouseY, 26.0F, SlateTheme.activeAccentRgb(0.0F), 0.16F * p);
        }

        for (int i = 0; i < WINDOWS.size(); i++) {
            SlateWindow w = WINDOWS.get(i);
            if (w != draggingWindow) {
                w.x = w.xSpring.update(dt, 0.22F);
                w.y = w.ySpring.update(dt, 0.22F);
            }
            float wp = w.openSpring.update(dt, w.open ? 0.26F : 0.18F);
            float combined = wp * p;
            if (combined <= 0.02F) continue;
            renderWindow(w, combined, dt, mouseX, mouseY);
        }

        renderBottomSearchBar(p, mouseX, mouseY);

        if (activeItemList != null) {
            renderItemListModal(activeItemList, p, mouseX, mouseY);
        }

        if (!statusBanner.isEmpty() && System.currentTimeMillis() - statusBannerMs < 2200L) {
            SlateFontRenderer font = SlateFontRenderer.small();
            float tw = font.getStringWidth(statusBanner) + 18.0F;
            float tx = (this.width - tw) * 0.5F;
            float ty = 12.0F;
            int accent = SlateTheme.activeAccentRgb(0.0F);
            SlateRender2D.drawRoundedRect(tx, ty, tw, 16.0D, 5.0D, SlateTheme.withAlpha(SlateTheme.BG_HEADER, 0.94F * p));
            SlateRender2D.drawRoundedOutline(tx, ty, tw, 16.0D, 5.0D, 1.0F, SlateTheme.withAlpha(accent, 0.65F * p));
            font.drawCenteredString(statusBanner, this.width * 0.5F, font.centerY(ty, 16.0F), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, p));
        }

        if (docsP > 0.02F && docsModalModule != null) {
            renderDocsModal(docsModalModule, docsP * p, mouseX, mouseY);
        }

        if (tipTitle != null && docsModalModule == null && activeItemList == null && draggingWindow == null) {
            renderHoverTooltip(mouseX, mouseY, p);
        }
    }

    private void renderWindow(SlateWindow w, float progress, float dt, int mx, int my) {
        float alpha = closing ? progress : (0.35F + 0.65F * progress);
        float scale = closing ? (0.96F + 0.04F * progress) : (0.94F + 0.06F * progress);
        float yOff = closing ? (5.0F * (1.0F - progress)) : (8.0F * (1.0F - progress));

        float contentH = computeWindowContentHeight(w);
        float headerH = 22.0F;
        float visibleBodyH = Math.min(w.maxHeight, contentH);
        w.maxScroll = Math.max(0.0F, contentH - visibleBodyH);
        if (w.scrollOffset > w.maxScroll) w.scrollOffset = w.maxScroll;
        if (w.scrollOffset < 0.0F) w.scrollOffset = 0.0F;

        float totalH = headerH + visibleBodyH + 4.0F;
        w.lastRenderedHeight = totalH;

        float cx = w.x + w.width * 0.5F;
        float cy = w.y + totalH * 0.5F + yOff;

        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, cy, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        GlStateManager.translate(-w.width * 0.5F, -totalH * 0.5F, 0.0F);

        int lmx = mx - Math.round(w.x);
        int lmy = my - Math.round(w.y + yOff);

        SlateRender2D.drawFrostedWindowPanel(0, 0, w.width, totalH, SlateTheme.CORNER_RADIUS, progress, alpha);
        SlateRender2D.drawRect(6, headerH, w.width - 12, 1, SlateTheme.withAlpha(0xFFFFFF, 0.09F * alpha));

        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer small = SlateFontRenderer.small();

        bold.drawString(w.title, 9.0F, bold.centerY(0, headerH), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));

        if (w.kind == SlateWindow.Kind.MASTER_HUB) {
            String prof = ProfileManager.get().getActiveProfile();
            float pw = small.getStringWidth(prof);
            small.drawString(prof, w.width - pw - 20.0F, small.centerY(0, headerH), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
        }

        boolean hoverX = SlateRender2D.isInside(lmx, lmy, w.width - 17, 4, 13, 14);
        int xCol = hoverX ? SlateTheme.CLOSE_RED_HOVER : SlateTheme.TEXT_MUTED;
        bold.drawCenteredString("x", w.width - 10.5F, bold.centerY(0, headerH), SlateTheme.withAlpha(xCol, alpha));

        if (scale > 0.985F) {
            SlateRender2D.enableScissor(this.mc, w.x + 1, w.y + yOff + headerH + 1, w.width - 2, visibleBodyH + 2);
        }

        float curY = headerH + 3.0F - w.scrollOffset;
        if (w.kind == SlateWindow.Kind.MASTER_HUB) renderMasterHubBody(w, curY, progress, alpha, lmx, lmy);
        else if (w.kind == SlateWindow.Kind.CATEGORY) renderCategoryBody(w, curY, progress, alpha, dt, lmx, lmy);
        else if (w.kind == SlateWindow.Kind.PROFILES) renderProfilesBody(w, curY, alpha, lmx, lmy);
        else if (w.kind == SlateWindow.Kind.MACROS) renderMacrosBody(w, curY, alpha, lmx, lmy);
        else if (w.kind == SlateWindow.Kind.UI_THEME) renderUiThemeBody(w, curY, alpha, lmx, lmy);
        else if (w.kind == SlateWindow.Kind.CREDITS) renderCreditsBody(w, curY, alpha);

        if (scale > 0.985F) {
            SlateRender2D.disableScissor();
        }

        SlateRender2D.drawRoundedOutline(0, 0, w.width, totalH, SlateTheme.CORNER_RADIUS, SlateTheme.BORDER_WIDTH, SlateTheme.borderGlint(progress, alpha));
        GlStateManager.popMatrix();
    }

    private void renderMasterHubBody(SlateWindow w, float startY, float progress, float alpha, int lmx, int lmy) {
        float y = startY;
        SlateFontRenderer font = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();

        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            Category c = cats[i];
            SlateWindow cw = getWindowById("cat_" + c.name().toLowerCase());
            boolean isOpen = cw != null && cw.open;
            int enabledCount = SlateClient.get().countEnabledInCategory(c);
            int accent = SlateTheme.activeAccentRgb(i * 0.08F);

            float rowAlpha = rowCascadeAlpha(progress, i) * alpha;
            boolean hover = SlateRender2D.isInside(lmx, lmy, 4, y, w.width - 8, 18);

            if (isOpen) {
                SlateRender2D.drawRoundedRect(5, y, w.width - 10, 17, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, 0.85F * rowAlpha));
            } else if (hover) {
                SlateRender2D.drawRoundedRect(5, y, w.width - 10, 17, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_HOVER, 0.85F * rowAlpha));
            }

            if (enabledCount > 0) {
                SlateRender2D.drawRoundedRect(5, y + 3, 2, 11, 1, SlateTheme.withAlpha(accent, rowAlpha));
            }

            int txtCol = isOpen ? SlateTheme.TEXT_PRIMARY : (hover ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_SECONDARY);
            font.drawString(c.displayName, 11.0F, font.centerY(y, 17.0F), SlateTheme.withAlpha(txtCol, rowAlpha));

            if (enabledCount > 0) {
                String badge = String.valueOf(enabledCount);
                small.drawString(badge, w.width - small.getStringWidth(badge) - 18.0F, small.centerY(y, 17.0F), SlateTheme.withAlpha(accent, rowAlpha));
            }
            small.drawString(isOpen ? "-" : ">", w.width - 13.0F, small.centerY(y, 17.0F), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, rowAlpha));
            y += 19.0F;
        }

        SlateRender2D.drawRect(8, y + 2, w.width - 16, 1, SlateTheme.withAlpha(0xFFFFFF, 0.08F * alpha));
        y += 6.0F;
        small.drawString("OTHER", 10.0F, y, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
        y += 12.0F;

        String[][] mgmt = new String[][]{
                {"profiles", "Profiles"},
                {"macros", "Macros"},
                {"ui_theme", "UI & Theme"},
                {"credits", "Credits"}
        };
        for (int i = 0; i < mgmt.length; i++) {
            SlateWindow mw = getWindowById(mgmt[i][0]);
            boolean isOpen = mw != null && mw.open;
            boolean hover = SlateRender2D.isInside(lmx, lmy, 4, y, w.width - 8, 17);
            if (isOpen) {
                SlateRender2D.drawRoundedRect(5, y, w.width - 10, 16, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, 0.85F * alpha));
            } else if (hover) {
                SlateRender2D.drawRoundedRect(5, y, w.width - 10, 16, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_HOVER, 0.85F * alpha));
            }
            font.drawString(mgmt[i][1], 11.0F, font.centerY(y, 16.0F), SlateTheme.withAlpha(isOpen || hover ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_SECONDARY, alpha));
            small.drawString(isOpen ? "-" : ">", w.width - 13.0F, small.centerY(y, 16.0F), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            y += 18.0F;
        }
    }

    private void renderCategoryBody(SlateWindow w, float startY, float progress, float alpha, float dt, int lmx, int lmy) {
        List<Module> mods = SlateClient.get().getModulesByCategory(w.category);
        SlateFontRenderer font = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();

        if (mods.isEmpty()) {
            small.drawCenteredString("No modules yet", w.width * 0.5F, startY + 8.0F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            return;
        }

        float y = startY;
        for (int i = 0; i < mods.size(); i++) {
            Module m = mods.get(i);
            m.toggleAnim = SpringAnim.approach(m.toggleAnim, m.isEnabled() ? 1.0F : 0.0F, 16.0F, dt);
            m.expandAnim = SpringAnim.approach(m.expandAnim, m.expanded ? 1.0F : 0.0F, 14.0F, dt);

            float phase = i * 0.06F;
            int accent = SlateTheme.activeAccentRgb(phase);
            int rowTint = SlateTheme.activeRowTintRgb(phase);

            float rowAlpha = rowCascadeAlpha(progress, i) * alpha;
            boolean hover = SlateRender2D.isInside(lmx, lmy, 4, y, w.width - 8, 19);

            int rowBg = SlateTheme.lerpRgb(hover ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, rowTint, m.toggleAnim * 0.90F);
            SlateRender2D.drawRoundedRect(5, y, w.width - 10, 18, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(rowBg, 0.92F * rowAlpha));

            if (m.toggleAnim > 0.02F) {
                float barH = 12.0F * m.toggleAnim;
                SlateRender2D.drawRoundedRect(5, y + (18.0F - barH) * 0.5F, 2.0D, barH, 1.0D, SlateTheme.withAlpha(accent, rowAlpha));
            }

            boolean hoverStar = SlateRender2D.isInside(lmx, lmy, 8, y + 2, 11, 14);
            if (m.isFavorite() || hover) {
                int sCol = m.isFavorite() ? SlateTheme.FAVORITE_GOLD : (hoverStar ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_MUTED);
                drawMiniStar(13.5F, y + 9.0F, 3.3F, SlateTheme.withAlpha(sCol, rowAlpha));
                if (hoverStar) setTooltip("Favorite Pin", "Pins " + m.name + " to the top of " + w.title + ".", "Tip: Click again to unpin.");
            }

            float nameX = (m.isFavorite() || hover) ? 20.0F : 11.0F;
            float rightReserve = m.hasLegitPreset() ? 48.0F : 36.0F;
            int nameRgb = SlateTheme.lerpRgb(SlateTheme.TEXT_SECONDARY, accent, m.toggleAnim);
            font.drawString(font.trimToWidth(m.name, w.width - nameX - rightReserve), nameX, font.centerY(y, 18.0F), SlateTheme.withAlpha(nameRgb, rowAlpha));

            if (m.hasLegitPreset()) {
                boolean hoverLegit = SlateRender2D.isInside(lmx, lmy, w.width - 43, y + 2, 12, 14);
                int lCol = m.isLegitMode() ? SlateTheme.LEGIT_CYAN : (hoverLegit ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_MUTED);
                drawMiniShield(w.width - 37.0F, y + 9.0F, 4.0F, SlateTheme.withAlpha(lCol, rowAlpha));
                if (hoverLegit) {
                    setTooltip(m.name + " Legit Mode",
                            m.isLegitMode() ? "ON: Using subtle Hypixel/Minemen-safe settings." : "OFF: Click to snap to tested Legit settings.",
                            "Toggling OFF restores your custom values.");
                }
            }

            boolean hoverI = SlateRender2D.isInside(lmx, lmy, w.width - 29, y + 2, 11, 14);
            small.drawCenteredString("i", w.width - 23.5F, small.centerY(y, 18.0F),
                    SlateTheme.withAlpha(hoverI ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_MUTED, rowAlpha));
            if (hoverI) setTooltip("Module Docs", "Open full documentation for " + m.name + ".", "Tip: Right-click any module row to open settings.");

            boolean hoverExp = SlateRender2D.isInside(lmx, lmy, w.width - 17, y + 2, 11, 14);
            small.drawCenteredString(m.expanded ? "v" : ">", w.width - 11.5F, small.centerY(y, 18.0F),
                    SlateTheme.withAlpha(hoverExp ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_MUTED, rowAlpha));

            y += 20.0F;

            if (m.expandAnim > 0.02F) {
                float fullDrawerH = computeModuleDrawerHeight(m);
                float curDrawerH = fullDrawerH * m.expandAnim;
                SlateRender2D.drawRoundedRect(6, y, w.width - 12, curDrawerH, 4.0D, SlateTheme.withAlpha(SlateTheme.BG_DRAWER, 0.94F * alpha));
                if (m.expandAnim > 0.35F) {
                    renderModuleSettings(m, 9.0F, y + 3.0F, w.width - 18.0F, alpha * m.expandAnim, lmx, lmy, phase);
                }
                y += curDrawerH + 3.0F;
            }
        }
    }

    private void renderModuleSettings(Module m, float x, float startY, float width, float alpha, int lmx, int lmy, float phase) {
        float y = startY;
        SlateFontRenderer small = SlateFontRenderer.small();
        int accent = SlateTheme.activeAccentRgb(phase);

        boolean hoverKey = SlateRender2D.isInside(lmx, lmy, x, y, width, 15);
        if (hoverKey) {
            SlateRender2D.drawRoundedRect(x, y, width, 14, 3, SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
            setTooltip("Module Keybind", "Assign a keyboard or mouse key to toggle " + m.name + ".", "Tip: Right-click to clear keybind.");
        }
        small.drawString("Keybind", x + 3, small.centerY(y, 14.0F), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
        String bindTxt = (listeningModuleBind == m) ? "Listening..." : SlateInput.getBindName(m.getKeyCode());
        small.drawString(bindTxt, x + width - small.getStringWidth(bindTxt) - 3, small.centerY(y, 14.0F),
                SlateTheme.withAlpha(listeningModuleBind == m ? accent : SlateTheme.TEXT_PRIMARY, alpha));
        y += 16.0F;

        List<Setting> list = m.getSettings();
        for (int i = 0; i < list.size(); i++) {
            Setting s = list.get(i);
            int sAccent = SlateTheme.activeAccentRgb(phase + i * 0.03F);

            if (s instanceof Setting.BoolSetting) {
                Setting.BoolSetting bs = (Setting.BoolSetting) s;
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 15)) {
                    setTooltip(bs.name, bs.description, formatHints(bs, null));
                }
                small.drawString(small.trimToWidth(bs.name, width - 25), x + 3, small.centerY(y, 14.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                double pillX = x + width - 19;
                double pillY = y + 3.0D;
                SlateRender2D.drawRoundedRect(pillX, pillY, 16, 8, 4.0D, SlateTheme.withAlpha(bs.get() ? sAccent : SlateTheme.BG_CONTROL, alpha));
                SlateRender2D.drawRoundedRect(bs.get() ? (pillX + 9.0D) : (pillX + 1.5D), pillY + 1.2D, 5.5D, 5.5D, 2.75D, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
                y += 16.0F;

            } else if (s instanceof Setting.NumberSetting) {
                Setting.NumberSetting ns = (Setting.NumberSetting) s;
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 19)) {
                    setTooltip(ns.name, ns.description, formatHints(ns, null));
                }
                small.drawString(small.trimToWidth(ns.name, width - 34), x + 3, y + 1.0F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                String val = ns.formatValue();
                small.drawString(val, x + width - small.getStringWidth(val) - 3, y + 1.0F, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
                double trackX = x + 3;
                double trackW = width - 6;
                double pct = (ns.get() - ns.min) / Math.max(0.0001D, ns.max - ns.min);
                SlateRender2D.drawRoundedRect(trackX, y + 13.0D, trackW, 2.5D, 1.25D, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
                SlateRender2D.drawRoundedRect(trackX, y + 13.0D, trackW * pct, 2.5D, 1.25D, SlateTheme.withAlpha(sAccent, alpha));
                double kx = trackX + trackW * pct;
                SlateRender2D.drawRoundedRect(kx - 2.5D, y + 11.7D, 5.0D, 5.0D, 2.5D, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
                y += 20.0F;

            } else if (s instanceof Setting.RangeSetting) {
                Setting.RangeSetting rs = (Setting.RangeSetting) s;
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 21)) {
                    setTooltip(rs.name, rs.description, formatHints(rs, "Drag either triangle thumb (> or <) to set Min <-> Max."));
                }
                String loStr = rs.formatNum(rs.getLow());
                String hiStr = rs.formatNum(rs.getHigh());
                String rangeTxt = loStr + " <-> " + hiStr;
                small.drawString(small.trimToWidth(rs.name, width - small.getStringWidth(rangeTxt) - 8), x + 3, y + 1.0F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                small.drawString(rangeTxt, x + width - small.getStringWidth(rangeTxt) - 3, y + 1.0F, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
                double trackX = x + 4;
                double trackW = width - 8;
                double loPct = (rs.getLow() - rs.min) / Math.max(0.0001D, rs.max - rs.min);
                double hiPct = (rs.getHigh() - rs.min) / Math.max(0.0001D, rs.max - rs.min);
                drawDualRangeControl(trackX, y + 14.0D, trackW, loPct, hiPct, sAccent, alpha);
                y += 22.0F;

            } else if (s instanceof Setting.ModeSetting) {
                Setting.ModeSetting ms = (Setting.ModeSetting) s;
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 15)) {
                    setTooltip(ms.name, ms.description, formatHints(ms, "Left-click: dropdown | Right-click: quick-cycle."));
                }
                boolean hov = SlateRender2D.isInside(lmx, lmy, x, y, width, 15);
                if (hov || ms.dropdownOpen) SlateRender2D.drawRoundedRect(x, y, width, 14, 3, SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
                small.drawString(small.trimToWidth(ms.name, width - 52), x + 3, small.centerY(y, 14.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                String mv = ms.getMode() + (ms.dropdownOpen ? " v" : "");
                small.drawString(mv, x + width - small.getStringWidth(mv) - 3, small.centerY(y, 14.0F), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
                y += 16.0F;

                if (ms.dropdownOpen) {
                    for (int k = 0; k < ms.modes.size(); k++) {
                        boolean sel = (k == ms.getIndex());
                        boolean mHov = SlateRender2D.isInside(lmx, lmy, x + 4, y, width - 8, 13);
                        int bg = sel ? SlateTheme.activeRowTintRgb(phase) : (mHov ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE);
                        SlateRender2D.drawRoundedRect(x + 4, y, width - 8, 12, 2.5D, SlateTheme.withAlpha(bg, alpha));
                        small.drawString(ms.modes.get(k), x + 8, small.centerY(y, 12.0F),
                                SlateTheme.withAlpha(sel ? sAccent : SlateTheme.TEXT_SECONDARY, alpha));
                        y += 13.0F;
                    }
                    y += 2.0F;
                }

            } else if (s instanceof Setting.ColorSetting) {
                Setting.ColorSetting cs = (Setting.ColorSetting) s;
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 28)) {
                    setTooltip(cs.name, cs.description,
                            formatHints(cs, "Drag rainbow bar for hue | Drag bottom bar for opacity | Right-click for Chroma."));
                }
                small.drawString(small.trimToWidth(cs.name, width - 38), x + 3, y + 1.0F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                String tag = cs.isChroma() ? "RGB" : (cs.isPureWhite() ? "WHT" : (cs.getOpacity() + "%"));
                small.drawString(tag, x + width - 16 - small.getStringWidth(tag), y + 1.0F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
                SlateRender2D.drawRoundedRect(x + width - 12, y + 1.0D, 9, 8, 2.5D, SlateTheme.withAlpha(cs.resolveRgb(0.0F), alpha));
                drawRainbowSliderControl(x + 3, y + 12.5D, width - 6, cs, alpha);
                double opPct = cs.getOpacity() / 100.0D;
                SlateRender2D.drawRoundedRect(x + 3, y + 22.0D, width - 6, 2.2D, 1.0D, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
                SlateRender2D.drawRoundedRect(x + 3, y + 22.0D, (width - 6) * opPct, 2.2D, 1.0D, SlateTheme.withAlpha(cs.resolveRgb(0.0F), 0.85F * alpha));
                y += 28.0F;

            } else if (s instanceof Setting.KeybindSetting) {
                Setting.KeybindSetting ks = (Setting.KeybindSetting) s;
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 15)) {
                    setTooltip(ks.name, ks.description, formatHints(ks, "Tip: Right-click to clear bind."));
                }
                small.drawString(small.trimToWidth(ks.name, width - 36), x + 3, small.centerY(y, 14.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                String kt = (listeningKeySetting == ks) ? "..." : SlateInput.getBindName(ks.getKeyCode());
                small.drawString(kt, x + width - small.getStringWidth(kt) - 3, small.centerY(y, 14.0F), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
                y += 16.0F;

            } else if (s instanceof Setting.TextSetting) {
                Setting.TextSetting ts = (Setting.TextSetting) s;
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 27)) {
                    setTooltip(ts.name, ts.description, formatHints(ts, null));
                }
                small.drawString(ts.name, x + 3, y + 1.0F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
                boolean foc = (focusedTextSetting == ts);
                SlateRender2D.drawRoundedRect(x + 2, y + 11, width - 4, 14, 3, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
                if (foc) SlateRender2D.drawRoundedOutline(x + 2, y + 11, width - 4, 14, 3, 1.0F, SlateTheme.withAlpha(sAccent, alpha));
                String disp = ts.get() + (foc && ((System.currentTimeMillis() / 500L) % 2L == 0L) ? "|" : "");
                small.drawString(small.trimToWidth(disp, width - 10), x + 5, small.centerY(y + 11, 14.0F), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
                y += 28.0F;

            } else if (s instanceof Setting.ItemListSetting) {
                Setting.ItemListSetting ils = (Setting.ItemListSetting) s;
                boolean hov = SlateRender2D.isInside(lmx, lmy, x, y, width, 24);
                if (hov) setTooltip(ils.name, ils.description, formatHints(ils, "Click to open Allowed Items editor (names or numeric IDs)."));
                SlateRender2D.drawRoundedRect(x + 1, y + 1, width - 2, 22, 3.5D, SlateTheme.withAlpha(hov ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, alpha));
                SlateRender2D.drawRoundedOutline(x + 1, y + 1, width - 2, 22, 3.5D, 0.8F, SlateTheme.withAlpha(SlateTheme.BORDER_RGB, 0.16F * alpha));
                small.drawString(small.trimToWidth(ils.name, width - 24), x + 5, y + 3.0F, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
                String cnt = String.valueOf(ils.size());
                small.drawString(cnt, x + width - small.getStringWidth(cnt) - 5, y + 3.0F, SlateTheme.withAlpha(sAccent, alpha));
                small.drawString(small.trimToWidth(ils.getPreviewSummary(), width - 10), x + 5, y + 13.0F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
                y += 26.0F;

            } else if (s instanceof Setting.ChecklistSetting) {
                Setting.ChecklistSetting chk = (Setting.ChecklistSetting) s;
                boolean hov = SlateRender2D.isInside(lmx, lmy, x, y, width, 15);
                if (hov) setTooltip(chk.name, chk.description, "Click to cycle/toggle target modules.");
                small.drawString(chk.name + " (" + chk.getSelected().size() + ")", x + 3, small.centerY(y, 14.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                y += 16.0F;
            }
        }

        if (m instanceof LocalNickerModule) {
            float half = (width - 4.0F) * 0.5F;
            boolean hRnd = SlateRender2D.isInside(lmx, lmy, x, y, half, 14);
            boolean hClr = SlateRender2D.isInside(lmx, lmy, x + half + 4.0F, y, half, 14);
            SlateRender2D.drawRoundedRect(x, y, half, 14, 3, SlateTheme.withAlpha(hRnd ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, alpha));
            SlateRender2D.drawRoundedRect(x + half + 4.0F, y, half, 14, 3, SlateTheme.withAlpha(hClr ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, alpha));
            small.drawCenteredString("Random Nick", x + half * 0.5F, small.centerY(y, 14.0F), SlateTheme.withAlpha(accent, alpha));
            small.drawCenteredString("Clear Aliases", x + half + 4.0F + half * 0.5F, small.centerY(y, 14.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
            y += 16.0F;
        } else if (m instanceof PanicModule) {
            PanicModule pm = (PanicModule) m;
            float qw = (width - 12.0F) / 4.0F;
            String[] presets = new String[]{"Combat", "ESP", "Vis", "Clear"};
            for (int pIdx = 0; pIdx < presets.length; pIdx++) {
                float bx = x + pIdx * (qw + 4.0F);
                boolean hB = SlateRender2D.isInside(lmx, lmy, bx, y, qw, 13);
                SlateRender2D.drawRoundedRect(bx, y, qw, 13, 3, SlateTheme.withAlpha(hB ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, alpha));
                small.drawCenteredString(presets[pIdx], bx + qw * 0.5F, small.centerY(y, 13.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
            }
            y += 15.0F;

            List<Module> reg = SlateClient.get().getModules();
            for (int rIdx = 0; rIdx < reg.size(); rIdx++) {
                Module target = reg.get(rIdx);
                if (target == pm) continue;
                boolean checked = pm.targetModules.isSelected(target.id);
                boolean hRow = SlateRender2D.isInside(lmx, lmy, x, y, width, 13);
                if (hRow) SlateRender2D.drawRoundedRect(x, y, width, 13, 3, SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
                SlateRender2D.drawRoundedRect(x + 3, y + 3, 7, 7, 2, SlateTheme.withAlpha(checked ? accent : SlateTheme.BG_CONTROL, alpha));
                small.drawString(small.trimToWidth(target.name, width - 16.0F), x + 13, small.centerY(y, 13.0F),
                        SlateTheme.withAlpha(checked ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_MUTED, alpha));
                y += 14.0F;
            }
        }

        boolean hoverRst = SlateRender2D.isInside(lmx, lmy, x, y, width, 14);
        if (hoverRst) SlateRender2D.drawRoundedRect(x, y, width, 14, 3, SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
        small.drawCenteredString("Reset Defaults", x + width * 0.5F, small.centerY(y, 14.0F), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
    }

    private void renderMacrosBody(SlateWindow w, float startY, float alpha, int lmx, int lmy) {
        float y = startY;
        SlateFontRenderer small = SlateFontRenderer.small();
        int accent = SlateTheme.activeAccentRgb(0.0F);
        float x = 6.0F;
        float bw = w.width - 12.0F;
        boolean blink = ((System.currentTimeMillis() / 500L) % 2L == 0L);

        SlateRender2D.drawRoundedRect(x, y, bw, 15, 3.5D, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        if (macroInputField == 1) SlateRender2D.drawRoundedOutline(x, y, bw, 15, 3.5D, 1.0F, SlateTheme.withAlpha(accent, alpha));
        String lDisp = macroLabelInput.isEmpty() && macroInputField != 1 ? "Label (e.g. GG)..." : macroLabelInput + (macroInputField == 1 && blink ? "|" : "");
        small.drawString(small.trimToWidth(lDisp, bw - 6), x + 4, small.centerY(y, 15.0F),
                SlateTheme.withAlpha(macroLabelInput.isEmpty() && macroInputField != 1 ? SlateTheme.TEXT_MUTED : SlateTheme.TEXT_PRIMARY, alpha));
        y += 17.0F;

        SlateRender2D.drawRoundedRect(x, y, bw, 15, 3.5D, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        if (macroInputField == 2) SlateRender2D.drawRoundedOutline(x, y, bw, 15, 3.5D, 1.0F, SlateTheme.withAlpha(accent, alpha));
        String mDisp = macroMsgInput.isEmpty() && macroInputField != 2 ? "Chat / cmd (e.g. /who)..." : macroMsgInput + (macroInputField == 2 && blink ? "|" : "");
        small.drawString(small.trimToWidth(mDisp, bw - 6), x + 4, small.centerY(y, 15.0F),
                SlateTheme.withAlpha(macroMsgInput.isEmpty() && macroInputField != 2 ? SlateTheme.TEXT_MUTED : SlateTheme.TEXT_PRIMARY, alpha));
        y += 17.0F;

        float cw = bw - 42.0F;
        SlateRender2D.drawRoundedRect(x, y, cw, 15, 3.5D, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        if (macroInputField == 3) SlateRender2D.drawRoundedOutline(x, y, cw, 15, 3.5D, 1.0F, SlateTheme.withAlpha(accent, alpha));
        String cDisp = (macroCooldownInput.isEmpty() ? "0" : macroCooldownInput) + "ms" + (macroInputField == 3 && blink ? "|" : "");
        small.drawString(small.trimToWidth(cDisp, cw - 6), x + 4, small.centerY(y, 15.0F), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));

        boolean hCreate = SlateRender2D.isInside(lmx, lmy, x + cw + 4.0F, y, 38.0F, 15);
        SlateRender2D.drawRoundedRect(x + cw + 4.0F, y, 38.0F, 15, 3.5D, SlateTheme.withAlpha(hCreate ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, alpha));
        small.drawCenteredString("Create", x + cw + 4.0F + 19.0F, small.centerY(y, 15.0F), SlateTheme.withAlpha(accent, alpha));
        y += 19.0F;

        List<MacroManager.MacroEntry> macros = MacroManager.get().getMacros();
        if (macros.isEmpty()) {
            small.drawCenteredString("No macros created yet", w.width * 0.5F, y + 4.0F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            return;
        }

        for (int i = 0; i < macros.size(); i++) {
            MacroManager.MacroEntry me = macros.get(i);
            boolean hRow = SlateRender2D.isInside(lmx, lmy, x, y, bw, 16);
            SlateRender2D.drawRoundedRect(x, y, bw, 15, 3.5D, SlateTheme.withAlpha(hRow ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, alpha));
            small.drawString(small.trimToWidth(me.label, bw - 56.0F), x + 4, small.centerY(y, 15.0F),
                    SlateTheme.withAlpha(me.enabled ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_MUTED, alpha));

            String kTxt = (listeningMacroIndex == i) ? "..." : SlateInput.getBindName(me.keyCode);
            small.drawString(kTxt, x + bw - 28.0F - small.getStringWidth(kTxt), small.centerY(y, 15.0F),
                    SlateTheme.withAlpha(listeningMacroIndex == i ? accent : SlateTheme.TEXT_SECONDARY, alpha));
            small.drawCenteredString("x", x + bw - 8.0F, small.centerY(y, 15.0F), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            y += 17.0F;
        }
    }

    private void renderProfilesBody(SlateWindow w, float startY, float alpha, int lmx, int lmy) {
        float y = startY;
        SlateFontRenderer font = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();
        List<String> profiles = ProfileManager.get().listProfiles();
        String active = ProfileManager.get().getActiveProfile();
        int accent = SlateTheme.activeAccentRgb(0.0F);

        for (int i = 0; i < profiles.size(); i++) {
            String name = profiles.get(i);
            boolean isAct = name.equalsIgnoreCase(active);
            boolean hover = SlateRender2D.isInside(lmx, lmy, 5, y, w.width - 10, 17);
            int bg = isAct ? SlateTheme.activeRowTintRgb(i * 0.06F) : (hover ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE);
            SlateRender2D.drawRoundedRect(5, y, w.width - 10, 16, 4, SlateTheme.withAlpha(bg, alpha));
            font.drawString(name, 10.0F, font.centerY(y, 16.0F), SlateTheme.withAlpha(isAct ? accent : SlateTheme.TEXT_PRIMARY, alpha));
            if (!"Default".equalsIgnoreCase(name)) {
                small.drawString("x", w.width - 14.0F, small.centerY(y, 16.0F), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            }
            y += 18.0F;
        }

        y += 3.0F;
        SlateRender2D.drawRoundedRect(5, y, w.width - 40, 16, 4, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        if (creatingProfileFocused) {
            SlateRender2D.drawRoundedOutline(5, y, w.width - 40, 16, 4, 1.0F, SlateTheme.withAlpha(accent, alpha));
        }
        String disp = newProfileName.isEmpty() && !creatingProfileFocused ? "New profile..." : newProfileName;
        small.drawString(small.trimToWidth(disp, w.width - 48), 9.0F, small.centerY(y, 16.0F),
                SlateTheme.withAlpha(newProfileName.isEmpty() ? SlateTheme.TEXT_MUTED : SlateTheme.TEXT_PRIMARY, alpha));

        boolean hoverAdd = SlateRender2D.isInside(lmx, lmy, w.width - 32, y, 27, 16);
        SlateRender2D.drawRoundedRect(w.width - 32, y, 27, 16, 4, SlateTheme.withAlpha(hoverAdd ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, alpha));
        small.drawCenteredString("Add", w.width - 18.5F, small.centerY(y, 16.0F), SlateTheme.withAlpha(accent, alpha));
        y += 20.0F;

        boolean hovCycle = SlateRender2D.isInside(lmx, lmy, 5, y, w.width - 10, 16);
        if (hovCycle) {
            SlateRender2D.drawRoundedRect(5, y, w.width - 10, 16, 4, SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
            setTooltip("Cycle Profile Key", "Press this key in-game to rotate through saved profiles.", "Tip: Right-click to unbind.");
        }
        small.drawString("Cycle Key", 9.0F, small.centerY(y, 16.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        String cKey = listeningProfileCycleKey ? "Press..." : SlateInput.getBindName(SlateClient.get().profileCycleKeyCode);
        small.drawString(cKey, w.width - small.getStringWidth(cKey) - 9.0F, small.centerY(y, 16.0F),
                SlateTheme.withAlpha(listeningProfileCycleKey ? accent : SlateTheme.TEXT_PRIMARY, alpha));
        y += 18.0F;

        boolean anyLegit = SlateClient.get().isAnyLegitModeActive();
        boolean hovLegit = SlateRender2D.isInside(lmx, lmy, 5, y, w.width - 10, 16);
        SlateRender2D.drawRoundedRect(5, y, w.width - 10, 16, 4, SlateTheme.withAlpha(hovLegit ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, alpha));
        small.drawCenteredString(anyLegit ? "Disable All Legit Presets" : "Apply All Legit Presets", w.width * 0.5F, small.centerY(y, 16.0F),
                SlateTheme.withAlpha(SlateTheme.LEGIT_CYAN, alpha));
        if (hovLegit) setTooltip("Global Legit Presets", "Snaps every supported module to safe Hypixel/Minemen settings in one click.", null);
        y += 20.0F;

        float half = (w.width - 14) * 0.5F;
        SlateRender2D.drawRoundedRect(5, y, half, 16, 4, SlateTheme.withAlpha(SlateTheme.BG_SURFACE, alpha));
        small.drawCenteredString("Export", 5 + half * 0.5F, small.centerY(y, 16.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        SlateRender2D.drawRoundedRect(9 + half, y, half, 16, 4, SlateTheme.withAlpha(SlateTheme.BG_SURFACE, alpha));
        small.drawCenteredString("Import", 9 + half * 1.5F, small.centerY(y, 16.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
    }

    private void renderUiThemeBody(SlateWindow w, float startY, float alpha, int lmx, int lmy) {
        SlateClient c = SlateClient.get();
        SlateFontRenderer small = SlateFontRenderer.small();
        int accent = SlateTheme.activeAccentRgb(0.0F);
        float y = startY;
        float x = 7.0F;
        float bw = w.width - 14.0F;

        drawSimpleRow(x, y, bw, "Menu Key", listeningMenuKey ? "Press key..." : SlateInput.getBindName(c.menuKeyCode),
                listeningMenuKey ? accent : SlateTheme.TEXT_PRIMARY, alpha, lmx, lmy);
        y += 18.0F;
        drawToggleRow(x, y, bw, "Double-Tap Key", c.menuDoubleTap, alpha, accent);
        y += 18.0F;
        drawToggleRow(x, y, bw, "Backdrop Blur", c.blurBackground, alpha, accent);
        y += 18.0F;
        drawToggleRow(x, y, bw, "Chroma RGB Accent", c.chromaActiveAccent, alpha, accent);
        y += 18.0F;
        drawToggleRow(x, y, bw, "Cursor Glow", c.cursorGlow, alpha, accent);
        y += 18.0F;
        drawToggleRow(x, y, bw, "Hover Tooltips", c.showTooltips, alpha, accent);
        y += 18.0F;
        String[] speeds = new String[]{"Snappy", "Smooth", "Instant"};
        drawSimpleRow(x, y, bw, "Animations", speeds[Math.max(0, Math.min(2, c.animationSpeedMode))], SlateTheme.TEXT_PRIMARY, alpha, lmx, lmy);
        y += 18.0F;
        drawToggleRow(x, y, bw, "Save Positions", c.rememberWindowPositions, alpha, accent);
        y += 20.0F;

        boolean hoverSort = SlateRender2D.isInside(lmx, lmy, x, y, bw, 16);
        SlateRender2D.drawRoundedRect(x, y, bw, 16, 4, SlateTheme.withAlpha(hoverSort ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, alpha));
        small.drawCenteredString("Sort / Align GUI", x + bw * 0.5F, small.centerY(y, 16.0F), SlateTheme.withAlpha(accent, alpha));
    }

    private void renderCreditsBody(SlateWindow w, float startY, float alpha) {
        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer small = SlateFontRenderer.small();
        bold.drawCenteredString("SlateOptimizer", w.width * 0.5F, startY + 4.0F, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
        small.drawCenteredString("v" + SlateClient.CLIENT_VERSION + " (1.8.9 Forge)", w.width * 0.5F, startY + 20.0F, SlateTheme.withAlpha(SlateTheme.activeAccentRgb(0.0F), alpha));
        small.drawCenteredString("Author: Thewier / OnceBest", w.width * 0.5F, startY + 35.0F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        small.drawCenteredString("getslate.xyz", w.width * 0.5F, startY + 48.0F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
    }

    private void drawSimpleRow(float x, float y, float w, String left, String right, int rightCol, float alpha, int lmx, int lmy) {
        SlateFontRenderer small = SlateFontRenderer.small();
        boolean hover = SlateRender2D.isInside(lmx, lmy, x, y, w, 16);
        if (hover) SlateRender2D.drawRoundedRect(x, y, w, 16, 4, SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
        small.drawString(left, x + 4, small.centerY(y, 16.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        small.drawString(right, x + w - small.getStringWidth(right) - 4, small.centerY(y, 16.0F), SlateTheme.withAlpha(rightCol, alpha));
    }

    private void drawToggleRow(float x, float y, float w, String label, boolean on, float alpha, int accent) {
        SlateFontRenderer small = SlateFontRenderer.small();
        small.drawString(label, x + 4, small.centerY(y, 16.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        double px = x + w - 20;
        double py = y + 4.0D;
        SlateRender2D.drawRoundedRect(px, py, 16, 8, 4.0D, SlateTheme.withAlpha(on ? accent : SlateTheme.BG_CONTROL, alpha));
        SlateRender2D.drawRoundedRect(on ? (px + 9.0D) : (px + 1.5D), py + 1.2D, 5.5D, 5.5D, 2.75D, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
    }

    private void renderBottomSearchBar(float progress, int mx, int my) {
        float barW = 228.0F;
        float barH = 22.0F;
        float barX = (this.width - barW) * 0.5F;
        float barY = this.height - barH - 42.0F + 10.0F * (1.0F - progress);
        float alpha = closing ? progress : (0.35F + 0.65F * progress);
        int accent = SlateTheme.activeAccentRgb(0.0F);

        SlateRender2D.drawElevationShadow(barX, barY, barW, barH, 7.0D, progress, alpha);
        SlateRender2D.drawRoundedRect(barX, barY, barW, barH, 7.0D, SlateTheme.withAlpha(SlateTheme.BG_SEARCH, 0.94F * alpha));
        int borderCol = searchFocused ? SlateTheme.withAlpha(accent, 0.65F * alpha) : SlateTheme.borderGlint(progress, alpha);
        SlateRender2D.drawRoundedOutline(barX, barY, barW, barH, 7.0D, 1.1F, borderCol);

        SlateFontRenderer font = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();

        String placeholder = "Search modules or settings...";
        String text = searchQuery.isEmpty() && !searchFocused ? placeholder : searchQuery;
        if (searchFocused && ((System.currentTimeMillis() / 500L) % 2L == 0L)) text = text + "|";
        int txtCol = (searchQuery.isEmpty() && !searchFocused) ? SlateTheme.TEXT_MUTED : SlateTheme.TEXT_PRIMARY;
        font.drawString(font.trimToWidth(text, barW - 58.0F), barX + 10.0F, font.centerY(barY, barH), SlateTheme.withAlpha(txtCol, alpha));

        String[] labels = new String[]{"All", "Mod", "Set"};
        float btnW = 36.0F;
        float btnX = barX + barW - btnW - 4.0F;
        boolean hovBtn = SlateRender2D.isInside(mx, my, btnX, barY + 3, btnW, 16);
        SlateRender2D.drawRoundedRect(btnX, barY + 3, btnW, 16, 4.0D,
                SlateTheme.withAlpha(hovBtn ? SlateTheme.BG_HOVER : SlateTheme.BG_CONTROL, alpha));
        small.drawCenteredString(labels[searchFilterMode], btnX + btnW * 0.5F, small.centerY(barY + 3, 16.0F),
                SlateTheme.withAlpha(accent, alpha));
        if (hovBtn) setTooltip("Search Filter", "Click to cycle filter: All -> Modules -> Settings.", null);

        if (!searchQuery.trim().isEmpty()) {
            List<Module> matches = findSearchMatches(searchQuery.trim().toLowerCase());
            int count = Math.min(6, matches.size());
            float popH = Math.max(22.0F, count * 19.0F + 8.0F);
            float popY = barY - popH - 6.0F;
            SlateRender2D.drawRoundedRect(barX, popY, barW, popH, 7.0D, SlateTheme.withAlpha(SlateTheme.BG_WINDOW, 0.95F * alpha));
            SlateRender2D.drawRoundedOutline(barX, popY, barW, popH, 7.0D, 1.0F, SlateTheme.borderGlint(progress, alpha));

            if (matches.isEmpty()) {
                small.drawCenteredString("No matching modules or settings", barX + barW * 0.5F, small.centerY(popY, popH), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            } else {
                for (int i = 0; i < count; i++) {
                    Module m = matches.get(i);
                    float ry = popY + 4.0F + i * 19.0F;
                    boolean hov = SlateRender2D.isInside(mx, my, barX + 4, ry, barW - 8, 17);
                    if (hov) SlateRender2D.drawRoundedRect(barX + 4, ry, barW - 8, 17, 4, SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
                    font.drawString(m.name, barX + 10, font.centerY(ry, 17.0F), SlateTheme.withAlpha(m.isEnabled() ? accent : SlateTheme.TEXT_PRIMARY, alpha));
                    small.drawString(m.category.displayName, barX + barW - small.getStringWidth(m.category.displayName) - 10, small.centerY(ry, 17.0F),
                            SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
                }
            }
        }
    }

    private void renderItemListModal(Setting.ItemListSetting ils, float progress, int mx, int my) {
        SlateRender2D.drawRect(0, 0, this.width, this.height, SlateTheme.withAlpha(0x06070A, 0.45F * progress));
        List<String> items = ils.getItems();
        float mw = 190.0F;
        float mh = Math.min(220.0F, 64.0F + Math.max(1, items.size()) * 17.0F);
        float px = (this.width - mw) * 0.5F;
        float py = (this.height - mh) * 0.5F;
        int accent = SlateTheme.activeAccentRgb(0.0F);

        SlateRender2D.drawFrostedWindowPanel(px, py, mw, mh, 8.0D, progress, progress);
        SlateRender2D.drawRoundedOutline(px, py, mw, mh, 8.0D, 1.1F, SlateTheme.borderGlint(progress, progress));

        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer small = SlateFontRenderer.small();
        bold.drawString(ils.name, px + 10, bold.centerY(py, 22.0F), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, progress));

        boolean hovX = SlateRender2D.isInside(mx, my, px + mw - 18, py + 4, 14, 14);
        bold.drawCenteredString("x", px + mw - 11, bold.centerY(py, 22.0F),
                SlateTheme.withAlpha(hovX ? SlateTheme.CLOSE_RED_HOVER : SlateTheme.TEXT_MUTED, progress));

        SlateRender2D.drawRect(px + 8, py + 22, mw - 16, 1, SlateTheme.withAlpha(0xFFFFFF, 0.08F * progress));

        float iy = py + 28.0F;
        SlateRender2D.drawRoundedRect(px + 8, iy, mw - 38, 16, 4, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, progress));
        if (itemListInputFocused) SlateRender2D.drawRoundedOutline(px + 8, iy, mw - 38, 16, 4, 1.0F, SlateTheme.withAlpha(accent, progress));
        String disp = itemListInput.isEmpty() && !itemListInputFocused ? "Add entry (e.g. emerald, 144)..." : itemListInput;
        if (itemListInputFocused && ((System.currentTimeMillis() / 500L) % 2L == 0L)) disp = disp + "|";
        small.drawString(small.trimToWidth(disp, mw - 46), px + 12, small.centerY(iy, 16.0F),
                SlateTheme.withAlpha(itemListInput.isEmpty() ? SlateTheme.TEXT_MUTED : SlateTheme.TEXT_PRIMARY, progress));

        boolean hovPlus = SlateRender2D.isInside(mx, my, px + mw - 26, iy, 18, 16);
        SlateRender2D.drawRoundedRect(px + mw - 26, iy, 18, 16, 4, SlateTheme.withAlpha(hovPlus ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, progress));
        bold.drawCenteredString("+", px + mw - 17, bold.centerY(iy, 16.0F), SlateTheme.withAlpha(accent, progress));

        float ry = iy + 22.0F;
        if (items.isEmpty()) {
            small.drawCenteredString("Whitelist is empty", px + mw * 0.5F, ry + 2.0F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, progress));
        } else {
            int maxShow = Math.min(items.size(), 9);
            for (int i = 0; i < maxShow; i++) {
                String entry = items.get(i);
                SlateRender2D.drawRoundedRect(px + 8, ry, mw - 16, 15, 3, SlateTheme.withAlpha(SlateTheme.BG_SURFACE, progress));
                SlateRender2D.drawRoundedRect(px + 12, ry + 5, 5, 5, 2.5D, SlateTheme.withAlpha(accent, progress));
                small.drawString(small.trimToWidth(entry, mw - 42), px + 21, small.centerY(ry, 15.0F), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, progress));
                small.drawCenteredString("x", px + mw - 15, small.centerY(ry, 15.0F), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, progress));
                ry += 17.0F;
            }
        }
    }

    private void renderHoverTooltip(int mx, int my, float alpha) {
        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer small = SlateFontRenderer.small();
        float maxW = 188.0F;
        List<String> lines = new ArrayList<String>();
        if (tipBody != null && !tipBody.isEmpty()) lines.addAll(small.wrapText(tipBody, maxW - 14.0F));
        List<String> extraLines = (tipExtra != null && !tipExtra.isEmpty()) ? small.wrapText(tipExtra, maxW - 14.0F) : new ArrayList<String>();

        float contentW = bold.getStringWidth(tipTitle);
        for (int i = 0; i < lines.size(); i++) contentW = Math.max(contentW, small.getStringWidth(lines.get(i)));
        for (int i = 0; i < extraLines.size(); i++) contentW = Math.max(contentW, small.getStringWidth(extraLines.get(i)));

        float w = Math.min(maxW, contentW + 16.0F);
        float h = 18.0F + lines.size() * 10.5F + (extraLines.isEmpty() ? 0.0F : (4.0F + extraLines.size() * 10.5F));
        float tx = mx + 12.0F;
        float ty = my + 12.0F;
        if (tx + w > this.width - 6.0F) tx = mx - w - 8.0F;
        if (ty + h > this.height - 6.0F) ty = my - h - 8.0F;

        SlateRender2D.drawRoundedRect(tx, ty, w, h, 5.0D, SlateTheme.withAlpha(0x101216, 0.95F * alpha));
        SlateRender2D.drawRoundedOutline(tx, ty, w, h, 5.0D, 0.9F, SlateTheme.withAlpha(SlateTheme.activeAccentRgb(0.0F), 0.45F * alpha));

        bold.drawString(tipTitle, tx + 7.0F, ty + 4.5F, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
        float cy = ty + 16.0F;
        for (int i = 0; i < lines.size(); i++) {
            small.drawString(lines.get(i), tx + 7.0F, cy, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
            cy += 10.5F;
        }
        if (!extraLines.isEmpty()) {
            cy += 2.5F;
            for (int i = 0; i < extraLines.size(); i++) {
                small.drawString(extraLines.get(i), tx + 7.0F, cy, SlateTheme.withAlpha(SlateTheme.LEGIT_CYAN, 0.92F * alpha));
                cy += 10.5F;
            }
        }
    }

    private static String formatHints(Setting s, String shortcutTip) {
        StringBuilder sb = new StringBuilder();
        if (!s.getExampleHint().isEmpty()) sb.append("Ex: ").append(s.getExampleHint());
        if (!s.getComboHint().isEmpty()) {
            if (sb.length() > 0) sb.append("\n");
            sb.append("Combo: ").append(s.getComboHint());
        }
        if (shortcutTip != null && !shortcutTip.isEmpty()) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(shortcutTip);
        }
        return sb.toString();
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

    private void renderDocsModal(Module m, float progress, int mx, int my) {
        SlateRender2D.drawRect(0, 0, this.width, this.height, SlateTheme.withAlpha(0x06070A, 0.55F * progress));

        float mw = 260.0F;
        List<String> wrapped = SlateFontRenderer.regular().wrapText(m.detailedDocs.isEmpty() ? "No documentation provided." : m.detailedDocs, mw - 24.0F);
        float mh = Math.max(88.0F, 44.0F + wrapped.size() * 13.0F);
        float mxPos = (this.width - mw) * 0.5F;
        float myPos = (this.height - mh) * 0.5F + 8.0F * (1.0F - progress);

        SlateRender2D.drawFrostedWindowPanel(mxPos, myPos, mw, mh, 10.0D, progress, progress);
        SlateRender2D.drawRoundedOutline(mxPos, myPos, mw, mh, 10.0D, 1.2F, SlateTheme.borderGlint(progress, progress));

        SlateFontRenderer bold = SlateFontRenderer.bold();
        bold.drawString(m.name + "  [" + m.category.displayName + "]", mxPos + 12, bold.centerY(myPos, 24.0F),
                SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, progress));

        boolean hoverX = SlateRender2D.isInside(mx, my, mxPos + mw - 20, myPos + 5, 14, 14);
        bold.drawCenteredString("x", mxPos + mw - 13, bold.centerY(myPos, 24.0F),
                SlateTheme.withAlpha(hoverX ? SlateTheme.CLOSE_RED_HOVER : SlateTheme.TEXT_MUTED, progress));

        SlateRender2D.drawRect(mxPos + 10, myPos + 24, mw - 20, 1, SlateTheme.withAlpha(0xFFFFFF, 0.08F * progress));

        float ty = myPos + 31.0F;
        for (int i = 0; i < wrapped.size(); i++) {
            SlateFontRenderer.regular().drawString(wrapped.get(i), mxPos + 12, ty, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, progress));
            ty += 13.0F;
        }
    }

    private float rowCascadeAlpha(float windowProgress, int rowIndex) {
        float delay = 0.08F + rowIndex * 0.03F;
        float local = (windowProgress - delay) / Math.max(0.05F, 1.0F - delay);
        return Math.max(0.0F, Math.min(1.0F, local));
    }

    private float computeWindowContentHeight(SlateWindow w) {
        if (w.kind == SlateWindow.Kind.MASTER_HUB) return Category.values().length * 19.0F + 94.0F;
        if (w.kind == SlateWindow.Kind.PROFILES) return ProfileManager.get().listProfiles().size() * 18.0F + 86.0F;
        if (w.kind == SlateWindow.Kind.MACROS) return 56.0F + MacroManager.get().getMacros().size() * 17.0F;
        if (w.kind == SlateWindow.Kind.UI_THEME) return 170.0F;
        if (w.kind == SlateWindow.Kind.CREDITS) return 66.0F;
        if (w.kind == SlateWindow.Kind.CATEGORY) {
            List<Module> mods = SlateClient.get().getModulesByCategory(w.category);
            if (mods.isEmpty()) return 30.0F;
            float h = 6.0F;
            for (int i = 0; i < mods.size(); i++) {
                Module m = mods.get(i);
                h += 20.0F;
                if (m.expandAnim > 0.02F) h += computeModuleDrawerHeight(m) * m.expandAnim + 3.0F;
            }
            return h;
        }
        return 60.0F;
    }

    private float computeModuleDrawerHeight(Module m) {
        float h = 22.0F;
        List<Setting> sets = m.getSettings();
        for (int i = 0; i < sets.size(); i++) {
            Setting s = sets.get(i);
            if (s instanceof Setting.NumberSetting) h += 20.0F;
            else if (s instanceof Setting.RangeSetting) h += 22.0F;
            else if (s instanceof Setting.ColorSetting) h += 28.0F;
            else if (s instanceof Setting.TextSetting) h += 28.0F;
            else if (s instanceof Setting.ItemListSetting) h += 26.0F;
            else if (s instanceof Setting.ModeSetting) {
                h += 16.0F;
                if (((Setting.ModeSetting) s).dropdownOpen) {
                    h += ((Setting.ModeSetting) s).modes.size() * 13.0F + 2.0F;
                }
            } else {
                h += 16.0F;
            }
        }
        if (m instanceof LocalNickerModule) h += 16.0F;
        if (m instanceof PanicModule) h += 15.0F + (SlateClient.get().getModules().size() - 1) * 14.0F;
        h += 17.0F;
        return h;
    }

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

        searchFocused = false;
        focusedTextSetting = null;
        creatingProfileFocused = false;
        macroInputField = 0;
        itemListInputFocused = false;

        float barW = 228.0F;
        float barH = 22.0F;
        float barX = (this.width - barW) * 0.5F;
        float barY = this.height - barH - 42.0F;

        if (!searchQuery.trim().isEmpty()) {
            List<Module> matches = findSearchMatches(searchQuery.trim().toLowerCase());
            int count = Math.min(6, matches.size());
            float popH = Math.max(22.0F, count * 19.0F + 8.0F);
            float popY = barY - popH - 6.0F;
            if (SlateRender2D.isInside(mouseX, mouseY, barX, popY, barW, popH)) {
                for (int i = 0; i < count; i++) {
                    float ry = popY + 4.0F + i * 19.0F;
                    if (SlateRender2D.isInside(mouseX, mouseY, barX + 4, ry, barW - 8, 17)) {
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

        if (SlateRender2D.isInside(mouseX, mouseY, barX, barY, barW, barH)) {
            float btnW = 36.0F;
            float btnX = barX + barW - btnW - 4.0F;
            if (SlateRender2D.isInside(mouseX, mouseY, btnX, barY + 3, btnW, 16)) {
                searchFilterMode = (searchFilterMode + 1) % 3;
                return;
            }
            searchFocused = true;
            return;
        }

        for (int i = WINDOWS.size() - 1; i >= 0; i--) {
            SlateWindow w = WINDOWS.get(i);
            if (!w.open) continue;
            if (!SlateRender2D.isInside(mouseX, mouseY, w.x, w.y, w.width, w.lastRenderedHeight)) continue;

            WINDOWS.remove(i);
            WINDOWS.add(w);

            int lmx = mouseX - Math.round(w.x);
            int lmy = mouseY - Math.round(w.y);

            if (lmy <= 22) {
                if (SlateRender2D.isInside(lmx, lmy, w.width - 17, 4, 13, 14)) {
                    if (w.kind == SlateWindow.Kind.MASTER_HUB) requestClose();
                    else toggleWindow(w);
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

            float curY = 25.0F - w.scrollOffset;
            if (w.kind == SlateWindow.Kind.MASTER_HUB) handleMasterHubClick(w, curY, lmx, lmy);
            else if (w.kind == SlateWindow.Kind.CATEGORY) handleCategoryClick(w, curY, lmx, lmy, mouseX, mouseButton);
            else if (w.kind == SlateWindow.Kind.PROFILES) handleProfilesClick(w, curY, lmx, lmy, mouseButton);
            else if (w.kind == SlateWindow.Kind.MACROS) handleMacrosClick(w, curY, lmx, lmy, mouseButton);
            else if (w.kind == SlateWindow.Kind.UI_THEME) handleUiThemeClick(w, curY, lmx, lmy);
            return;
        }
    }

    private void handleItemListModalClick(int mx, int my) {
        List<String> items = activeItemList.getItems();
        float mw = 190.0F;
        float mh = Math.min(220.0F, 64.0F + Math.max(1, items.size()) * 17.0F);
        float px = (this.width - mw) * 0.5F;
        float py = (this.height - mh) * 0.5F;

        if (!SlateRender2D.isInside(mx, my, px, py, mw, mh)
                || SlateRender2D.isInside(mx, my, px + mw - 18, py + 4, 14, 14)) {
            activeItemList = null;
            itemListInputFocused = false;
            return;
        }

        float iy = py + 28.0F;
        if (SlateRender2D.isInside(mx, my, px + 8, iy, mw - 38, 16)) {
            itemListInputFocused = true;
            return;
        }
        if (SlateRender2D.isInside(mx, my, px + mw - 26, iy, 18, 16)) {
            if (!itemListInput.trim().isEmpty()) {
                activeItemList.addItem(itemListInput);
                itemListInput = "";
            }
            return;
        }

        float ry = iy + 22.0F;
        int maxShow = Math.min(items.size(), 9);
        for (int i = 0; i < maxShow; i++) {
            if (SlateRender2D.isInside(mx, my, px + mw - 24, ry, 16, 15)) {
                activeItemList.removeItem(items.get(i));
                return;
            }
            ry += 17.0F;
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

    private void handleMasterHubClick(SlateWindow w, float startY, int lmx, int lmy) {
        float y = startY;
        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            if (SlateRender2D.isInside(lmx, lmy, 4, y, w.width - 8, 18)) {
                toggleWindow(getWindowById("cat_" + cats[i].name().toLowerCase()));
                return;
            }
            y += 19.0F;
        }
        y += 18.0F;
        String[] ids = new String[]{"profiles", "macros", "ui_theme", "credits"};
        for (int i = 0; i < ids.length; i++) {
            if (SlateRender2D.isInside(lmx, lmy, 4, y, w.width - 8, 17)) {
                toggleWindow(getWindowById(ids[i]));
                return;
            }
            y += 18.0F;
        }
    }

    private void handleCategoryClick(SlateWindow w, float startY, int lmx, int lmy, int absMouseX, int btn) {
        List<Module> mods = SlateClient.get().getModulesByCategory(w.category);
        float y = startY;
        for (int i = 0; i < mods.size(); i++) {
            Module m = mods.get(i);
            if (SlateRender2D.isInside(lmx, lmy, 4, y, w.width - 8, 19)) {
                if (SlateRender2D.isInside(lmx, lmy, 8, y + 2, 11, 14)) {
                    m.toggleFavorite();
                    return;
                }
                if (m.hasLegitPreset() && SlateRender2D.isInside(lmx, lmy, w.width - 43, y + 2, 12, 14)) {
                    m.toggleLegitMode();
                    showStatus(m.name + (m.isLegitMode() ? " -> Legit Mode ON" : " -> Custom Mode"));
                    return;
                }
                if (SlateRender2D.isInside(lmx, lmy, w.width - 29, y + 2, 11, 14)) {
                    docsModalModule = m;
                    return;
                }
                if (btn == 1 || SlateRender2D.isInside(lmx, lmy, w.width - 17, y + 2, 11, 14)) {
                    expandModuleExclusive(m);
                } else if (btn == 0) {
                    m.toggle();
                }
                return;
            }
            y += 20.0F;

            if (m.expandAnim > 0.35F) {
                float dh = computeModuleDrawerHeight(m);
                if (SlateRender2D.isInside(lmx, lmy, 6, y, w.width - 12, dh)) {
                    handleModuleSettingsClick(m, w.x + 9.0F, 9.0F, y + 3.0F, w.width - 18.0F, lmx, lmy, absMouseX, btn);
                    return;
                }
                y += dh * m.expandAnim + 3.0F;
            }
        }
    }

    private void handleModuleSettingsClick(Module m, float absX, float x, float startY, float width, int lmx, int lmy, int absMouseX, int btn) {
        float y = startY;
        if (SlateRender2D.isInside(lmx, lmy, x, y, width, 15)) {
            if (btn == 1) m.setKeyCode(0);
            else listeningModuleBind = m;
            return;
        }
        y += 16.0F;

        List<Setting> sets = m.getSettings();
        for (int i = 0; i < sets.size(); i++) {
            Setting s = sets.get(i);
            if (s instanceof Setting.BoolSetting) {
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 15)) {
                    ((Setting.BoolSetting) s).toggle();
                    return;
                }
                y += 16.0F;

            } else if (s instanceof Setting.NumberSetting) {
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 19)) {
                    Setting.NumberSetting ns = (Setting.NumberSetting) s;
                    draggingSlider = ns;
                    draggingSliderX = absX + 3.0D;
                    draggingSliderW = width - 6.0D;
                    double pct = Math.max(0.0D, Math.min(1.0D, (absMouseX - draggingSliderX) / Math.max(1.0D, draggingSliderW)));
                    ns.set(ns.min + pct * (ns.max - ns.min));
                    return;
                }
                y += 20.0F;

            } else if (s instanceof Setting.RangeSetting) {
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 21)) {
                    Setting.RangeSetting rs = (Setting.RangeSetting) s;
                    draggingRange = rs;
                    draggingRangeX = absX + 4.0D;
                    draggingRangeW = width - 8.0D;
                    double pct = Math.max(0.0D, Math.min(1.0D, (absMouseX - draggingRangeX) / Math.max(1.0D, draggingRangeW)));
                    double val = rs.min + pct * (rs.max - rs.min);
                    draggingRangeHigh = Math.abs(val - rs.getHigh()) <= Math.abs(val - rs.getLow());
                    if (draggingRangeHigh) rs.setHigh(val);
                    else rs.setLow(val);
                    return;
                }
                y += 22.0F;

            } else if (s instanceof Setting.ModeSetting) {
                Setting.ModeSetting ms = (Setting.ModeSetting) s;
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 15)) {
                    if (btn == 1) ms.cycle();
                    else ms.dropdownOpen = !ms.dropdownOpen;
                    return;
                }
                y += 16.0F;
                if (ms.dropdownOpen) {
                    for (int k = 0; k < ms.modes.size(); k++) {
                        if (SlateRender2D.isInside(lmx, lmy, x + 4, y, width - 8, 13)) {
                            ms.setIndex(k);
                            ms.dropdownOpen = false;
                            return;
                        }
                        y += 13.0F;
                    }
                    y += 2.0F;
                }

            } else if (s instanceof Setting.ColorSetting) {
                Setting.ColorSetting cs = (Setting.ColorSetting) s;
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 27)) {
                    if (btn == 1) {
                        cs.setChroma(!cs.isChroma());
                        return;
                    }
                    if (SlateRender2D.isInside(lmx, lmy, x + width - 14, y, 14, 10)) {
                        cs.setPureWhite(!cs.isPureWhite());
                        return;
                    }
                    draggingColorX = absX + 3.0D;
                    draggingColorW = width - 6.0D;
                    double pct = Math.max(0.0D, Math.min(1.0D, (absMouseX - draggingColorX) / Math.max(1.0D, draggingColorW)));
                    if (lmy >= y + 19.0F) {
                        draggingColorAlpha = cs;
                        cs.setOpacity((int) Math.round(pct * 100.0D));
                    } else {
                        draggingColorHue = cs;
                        cs.setHue((float) pct);
                    }
                    return;
                }
                y += 28.0F;

            } else if (s instanceof Setting.KeybindSetting) {
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 15)) {
                    Setting.KeybindSetting ks = (Setting.KeybindSetting) s;
                    if (btn == 1) ks.setKeyCode(0);
                    else listeningKeySetting = ks;
                    return;
                }
                y += 16.0F;

            } else if (s instanceof Setting.TextSetting) {
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 27)) {
                    focusedTextSetting = (Setting.TextSetting) s;
                    return;
                }
                y += 28.0F;

            } else if (s instanceof Setting.ItemListSetting) {
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 25)) {
                    activeItemList = (Setting.ItemListSetting) s;
                    itemListInput = "";
                    itemListInputFocused = true;
                    return;
                }
                y += 26.0F;

            } else if (s instanceof Setting.ChecklistSetting) {
                Setting.ChecklistSetting chk = (Setting.ChecklistSetting) s;
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 15)) {
                    if (chk.getSelected().isEmpty()) {
                        for (Module mod : SlateClient.get().getModules()) {
                            if (!mod.id.equals(m.id)) chk.setSelected(mod.id, true);
                        }
                    } else {
                        chk.clear();
                    }
                    return;
                }
                y += 16.0F;
            }
        }

        if (m instanceof LocalNickerModule) {
            float half = (width - 4.0F) * 0.5F;
            if (SlateRender2D.isInside(lmx, lmy, x, y, half, 14)) {
                ((LocalNickerModule) m).randomizeNick();
                showStatus("Generated random local nick");
                return;
            }
            if (SlateRender2D.isInside(lmx, lmy, x + half + 4.0F, y, half, 14)) {
                ((LocalNickerModule) m).clearAliases();
                showStatus("Cleared aliases");
                return;
            }
            y += 16.0F;
        } else if (m instanceof PanicModule) {
            PanicModule pm = (PanicModule) m;
            float qw = (width - 12.0F) / 4.0F;
            for (int pIdx = 0; pIdx < 4; pIdx++) {
                float bx = x + pIdx * (qw + 4.0F);
                if (SlateRender2D.isInside(lmx, lmy, bx, y, qw, 13)) {
                    if (pIdx == 0) pm.applyPresetCombat();
                    else if (pIdx == 1) pm.applyPresetEsp();
                    else if (pIdx == 2) pm.applyPresetVisuals();
                    else pm.targetModules.clear();
                    return;
                }
            }
            y += 15.0F;

            List<Module> reg = SlateClient.get().getModules();
            for (int rIdx = 0; rIdx < reg.size(); rIdx++) {
                Module target = reg.get(rIdx);
                if (target == pm) continue;
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 13)) {
                    pm.targetModules.toggle(target.id);
                    return;
                }
                y += 14.0F;
            }
        }

        if (SlateRender2D.isInside(lmx, lmy, x, y, width, 14)) {
            m.resetSettings();
            showStatus(m.name + " reset to defaults");
        }
    }

    private void handleMacrosClick(SlateWindow w, float startY, int lmx, int lmy, int btn) {
        float y = startY;
        float x = 6.0F;
        float bw = w.width - 12.0F;
        float cw = bw - 42.0F;

        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 15)) {
            macroInputField = 1;
            return;
        }
        y += 17.0F;
        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 15)) {
            macroInputField = 2;
            return;
        }
        y += 17.0F;
        if (SlateRender2D.isInside(lmx, lmy, x, y, cw, 15)) {
            macroInputField = 3;
            return;
        }
        if (SlateRender2D.isInside(lmx, lmy, x + cw + 4.0F, y, 38.0F, 15)) {
            String msg = macroMsgInput.trim();
            if (!msg.isEmpty()) {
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
            return;
        }
        y += 19.0F;

        List<MacroManager.MacroEntry> macros = MacroManager.get().getMacros();
        for (int i = 0; i < macros.size(); i++) {
            MacroManager.MacroEntry me = macros.get(i);
            if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 16)) {
                if (lmx >= x + bw - 15) {
                    MacroManager.get().removeMacro(i);
                    showStatus("Macro removed");
                } else if (lmx >= x + bw - 44) {
                    if (btn == 1) {
                        me.keyCode = 0;
                        MacroManager.get().save();
                    } else {
                        listeningMacroIndex = i;
                    }
                } else {
                    MacroManager.get().toggleMacro(i);
                    showStatus(me.label + (me.enabled ? " enabled" : " disabled"));
                }
                return;
            }
            y += 17.0F;
        }
    }

    private void handleProfilesClick(SlateWindow w, float startY, int lmx, int lmy, int btn) {
        float y = startY;
        List<String> profiles = ProfileManager.get().listProfiles();
        for (int i = 0; i < profiles.size(); i++) {
            String name = profiles.get(i);
            if (SlateRender2D.isInside(lmx, lmy, 5, y, w.width - 10, 17)) {
                if (!"Default".equalsIgnoreCase(name) && lmx >= w.width - 18) {
                    ProfileManager.get().deleteProfile(name);
                    showStatus("Deleted " + name);
                } else {
                    ProfileManager.get().loadProfile(name);
                    showStatus("Loaded " + name);
                }
                return;
            }
            y += 18.0F;
        }
        y += 3.0F;
        if (SlateRender2D.isInside(lmx, lmy, 5, y, w.width - 40, 16)) {
            creatingProfileFocused = true;
            return;
        }
        if (SlateRender2D.isInside(lmx, lmy, w.width - 32, y, 27, 16)) {
            if (!newProfileName.trim().isEmpty()) {
                ProfileManager.get().saveProfile(newProfileName.trim());
                ProfileManager.get().loadProfile(newProfileName.trim());
                showStatus("Created " + newProfileName.trim());
                newProfileName = "";
            }
            return;
        }
        y += 20.0F;

        if (SlateRender2D.isInside(lmx, lmy, 5, y, w.width - 10, 16)) {
            if (btn == 1) SlateClient.get().profileCycleKeyCode = 0;
            else listeningProfileCycleKey = true;
            return;
        }
        y += 18.0F;

        if (SlateRender2D.isInside(lmx, lmy, 5, y, w.width - 10, 16)) {
            boolean next = !SlateClient.get().isAnyLegitModeActive();
            SlateClient.get().setAllLegitMode(next);
            showStatus(next ? "All Legit Presets applied" : "Restored custom settings");
            return;
        }
        y += 20.0F;

        float half = (w.width - 14) * 0.5F;
        if (SlateRender2D.isInside(lmx, lmy, 5, y, half, 16)) {
            try {
                String code = ProfileManager.get().exportActiveToBase64();
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(code), null);
                showStatus("Profile copied to clipboard");
            } catch (Throwable ignored) {}
        } else if (SlateRender2D.isInside(lmx, lmy, 9 + half, y, half, 16)) {
            try {
                String clip = (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
                if (ProfileManager.get().importFromBase64(clip)) showStatus("Profile imported");
                else showStatus("Invalid clipboard profile");
            } catch (Throwable ignored) {}
        }
    }

    private void handleUiThemeClick(SlateWindow w, float startY, int lmx, int lmy) {
        SlateClient c = SlateClient.get();
        float y = startY;
        float x = 7.0F;
        float bw = w.width - 14.0F;
        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 16)) { listeningMenuKey = true; return; }
        y += 18.0F;
        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 16)) { c.menuDoubleTap = !c.menuDoubleTap; return; }
        y += 18.0F;
        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 16)) {
            c.blurBackground = !c.blurBackground;
            applyBlurShader(c.blurBackground);
            return;
        }
        y += 18.0F;
        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 16)) { c.chromaActiveAccent = !c.chromaActiveAccent; return; }
        y += 18.0F;
        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 16)) { c.cursorGlow = !c.cursorGlow; return; }
        y += 18.0F;
        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 16)) { c.showTooltips = !c.showTooltips; return; }
        y += 18.0F;
        String[] speeds = new String[]{"Snappy", "Smooth", "Instant"};
        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 16)) { c.animationSpeedMode = (c.animationSpeedMode + 1) % 3; return; }
        y += 18.0F;
        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 16)) { c.rememberWindowPositions = !c.rememberWindowPositions; return; }
        y += 20.0F;
        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 16)) { sortAllWindows(); }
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
        if (wheel != 0 && activeItemList == null) {
            int mx = Mouse.getEventX() * this.width / Math.max(1, this.mc.displayWidth);
            int my = this.height - Mouse.getEventY() * this.height / Math.max(1, this.mc.displayHeight) - 1;
            for (int i = WINDOWS.size() - 1; i >= 0; i--) {
                SlateWindow w = WINDOWS.get(i);
                if (w.open && SlateRender2D.isInside(mx, my, w.x, w.y, w.width, w.lastRenderedHeight)) {
                    w.scrollOffset -= (wheel > 0 ? 18.0F : -18.0F);
                    w.scrollOffset = Math.max(0.0F, Math.min(w.maxScroll, w.scrollOffset));
                    break;
                }
            }
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (listeningMacroIndex >= 0) {
            List<MacroManager.MacroEntry> list = MacroManager.get().getMacros();
            if (listeningMacroIndex < list.size()) {
                if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_BACK) list.get(listeningMacroIndex).keyCode = 0;
                else list.get(listeningMacroIndex).keyCode = keyCode;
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
            if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_BACK) SlateClient.get().profileCycleKeyCode = 0;
            else SlateClient.get().profileCycleKeyCode = keyCode;
            listeningProfileCycleKey = false;
            return;
        }
        if (listeningModuleBind != null) {
            if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_BACK) listeningModuleBind.setKeyCode(0);
            else listeningModuleBind.setKeyCode(keyCode);
            listeningModuleBind = null;
            return;
        }
        if (listeningKeySetting != null) {
            if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_BACK) listeningKeySetting.setKeyCode(0);
            else listeningKeySetting.setKeyCode(keyCode);
            listeningKeySetting = null;
            return;
        }

        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (activeItemList != null) {
                activeItemList = null;
                itemListInputFocused = false;
            } else if (docsModalModule != null) {
                docsModalModule = null;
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

        if (macroInputField != 0) {
            if (keyCode == Keyboard.KEY_RETURN && !macroMsgInput.trim().isEmpty()) {
                String lbl = macroLabelInput.trim().isEmpty() ? macroMsgInput.trim() : macroLabelInput.trim();
                int cd = 1000;
                try {
                    cd = Integer.parseInt(macroCooldownInput.trim());
                } catch (Throwable ignored) {}
                MacroManager.get().addMacro(lbl, macroMsgInput.trim(), 0, cd);
                macroLabelInput = "";
                macroMsgInput = "";
                macroInputField = 0;
                showStatus("Macro created");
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

    private static void drawDualRangeControl(double x, double y, double w, double loPct, double hiPct, int accentRgb, float alpha) {
        double loX = x + w * Math.max(0.0D, Math.min(1.0D, loPct));
        double hiX = x + w * Math.max(0.0D, Math.min(1.0D, hiPct));

        SlateRender2D.drawRoundedRect(x, y, w, 2.2D, 1.0D, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        SlateRender2D.drawRoundedRect(loX, y, Math.max(2.0D, hiX - loX), 2.2D, 1.0D, SlateTheme.withAlpha(accentRgb, alpha));

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        SlateRender2D.setColor(SlateTheme.withAlpha(accentRgb, alpha));

        double cy = y + 1.1D;
        GL11.glBegin(GL11.GL_TRIANGLES);
        GL11.glVertex2d(loX - 4.0D, cy - 3.6D);
        GL11.glVertex2d(loX - 4.0D, cy + 3.6D);
        GL11.glVertex2d(loX + 0.5D, cy);
        GL11.glVertex2d(hiX + 4.0D, cy - 3.6D);
        GL11.glVertex2d(hiX + 4.0D, cy + 3.6D);
        GL11.glVertex2d(hiX - 0.5D, cy);
        GL11.glEnd();

        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    private static void drawRainbowSliderControl(double x, double y, double w, Setting.ColorSetting cs, float alpha) {
        int dashes = 18;
        double gap = 1.2D;
        double segW = Math.max(1.0D, (w - gap * (dashes - 1)) / dashes);
        for (int i = 0; i < dashes; i++) {
            float hue = i / (float) (dashes - 1);
            int rgb = Color.HSBtoRGB(hue, 0.85F, 0.96F) & 0xFFFFFF;
            SlateRender2D.drawRoundedRect(x + i * (segW + gap), y, segW, 3.2D, 1.0D, SlateTheme.withAlpha(rgb, 0.92F * alpha));
        }
        double knobX = x + w * (cs.isChroma() ? ((System.currentTimeMillis() % 4000L) / 4000.0D) : cs.getHue());
        SlateRender2D.drawRoundedRect(knobX - 2.6D, y - 1.2D, 5.2D, 5.6D, 2.6D, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
    }

    private static void drawCursorGlowEffect(float cx, float cy, float radius, int rgb, float maxAlpha) {
        if (maxAlpha <= 0.01F) return;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);

        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;

        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glColor4f(r, g, b, maxAlpha);
        GL11.glVertex2f(cx, cy);
        GL11.glColor4f(r, g, b, 0.0F);
        int segs = 28;
        for (int i = 0; i <= segs; i++) {
            double a = (Math.PI * 2.0D * i) / segs;
            GL11.glVertex2d(cx + Math.cos(a) * radius, cy + Math.sin(a) * radius);
        }
        GL11.glEnd();

        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    private static void drawMiniStar(float cx, float cy, float r, int argb) {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        SlateRender2D.setColor(argb);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex2f(cx, cy);
        for (int i = 0; i <= 10; i++) {
            double a = -Math.PI * 0.5D + i * (Math.PI / 5.0D);
            double rad = (i % 2 == 0) ? r : (r * 0.45D);
            GL11.glVertex2d(cx + Math.cos(a) * rad, cy + Math.sin(a) * rad);
        }
        GL11.glEnd();
        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    private static void drawMiniShield(float cx, float cy, float r, int argb) {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        SlateRender2D.setColor(argb);
        GL11.glBegin(GL11.GL_POLYGON);
        GL11.glVertex2f(cx - r * 0.75F, cy - r * 0.85F);
        GL11.glVertex2f(cx + r * 0.75F, cy - r * 0.85F);
        GL11.glVertex2f(cx + r * 0.75F, cy + r * 0.15F);
        GL11.glVertex2f(cx, cy + r * 0.95F);
        GL11.glVertex2f(cx - r * 0.75F, cy + r * 0.15F);
        GL11.glEnd();
        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }
}

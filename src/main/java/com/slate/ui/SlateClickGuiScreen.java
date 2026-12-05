package com.slate.ui;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateClient;
import com.slate.core.SlateInput;
import com.slate.manager.ProfileManager;
import com.slate.mixin.ISlateEntityRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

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

    // Master menu open/close critically damped spring (0.26s open, 0.18s close)
    private final SpringAnim menuSpring = new SpringAnim(0.0F);
    private boolean closing = false;
    private long lastFrameNanos = 0L;
    private boolean blurShaderActive = false;
    private static final ResourceLocation BLUR_SHADER = new ResourceLocation("shaders/post/blur.json");

    // Dragging state
    private SlateWindow draggingWindow = null;
    private float dragOffsetX = 0.0F;
    private float dragOffsetY = 0.0F;
    private Setting.NumberSetting draggingSlider = null;
    private double draggingSliderX = 0.0D;
    private double draggingSliderW = 100.0D;

    // Bottom-Middle Search Bar state
    private String searchQuery = "";
    private boolean searchFocused = false;
    private int searchFilterMode = 0; // 0 = All, 1 = Modules, 2 = Settings

    // Active input bindings
    private Module listeningModuleBind = null;
    private Setting.KeybindSetting listeningKeySetting = null;
    private boolean listeningMenuKey = false;
    private Setting.TextSetting focusedTextSetting = null;
    private boolean creatingProfileFocused = false;
    private String newProfileName = "";
    private String statusBanner = "";
    private long statusBannerMs = 0L;

    // Detailed "i" Docs Modal
    private Module docsModalModule = null;
    private final SpringAnim docsSpring = new SpringAnim(0.0F);

    // Curated color swatches for ColorSetting
    private static final int[] COLOR_SWATCHES = new int[]{
            0x5ED695, 0x38BDF8, 0xF472B6, 0xFACC15, 0xEF4444, 0xA78BFA, 0xFFFFFF
    };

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

        // Trigger smooth entry on already-open windows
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
        saveWindowLayout();
        ProfileManager.get().saveActiveProfile();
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
        searchFocused = false;
        focusedTextSetting = null;
        creatingProfileFocused = false;
        listeningModuleBind = null;
        listeningKeySetting = null;
        listeningMenuKey = false;
    }

    private void ensureWindowsCreated() {
        if (windowsInitialized) return;
        windowsInitialized = true;
        WINDOWS.clear();

        // Master Hub anchored at Left-Middle by default
        float hubH = 265.0F;
        float hubY = Math.max(24.0F, (this.height - hubH) * 0.5F);
        WINDOWS.add(new SlateWindow("hub", SlateClient.CLIENT_NAME, SlateWindow.Kind.MASTER_HUB, null, 18.0F, hubY, 148.0F, 320.0F, true));

        // Category Windows (free-floating, closed by default until opened from Hub)
        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            Category c = cats[i];
            float wx = 180.0F + (i % 3) * 156.0F;
            float wy = 28.0F + (i / 3) * 42.0F;
            WINDOWS.add(new SlateWindow("cat_" + c.name().toLowerCase(), c.displayName, SlateWindow.Kind.CATEGORY, c, wx, wy, 148.0F, 260.0F, false));
        }

        // Management Windows
        WINDOWS.add(new SlateWindow("profiles", "Profiles", SlateWindow.Kind.PROFILES, null, 180.0F, 64.0F, 158.0F, 240.0F, false));
        WINDOWS.add(new SlateWindow("macros", "Macros", SlateWindow.Kind.MACROS, null, 196.0F, 80.0F, 158.0F, 200.0F, false));
        WINDOWS.add(new SlateWindow("ui_theme", "UI & Theme", SlateWindow.Kind.UI_THEME, null, 212.0F, 64.0F, 168.0F, 250.0F, false));
        WINDOWS.add(new SlateWindow("credits", "Credits", SlateWindow.Kind.CREDITS, null, 228.0F, 96.0F, 156.0F, 150.0F, false));

        // Restore saved coordinates if enabled
        if (SlateClient.get().rememberWindowPositions) {
            for (int i = 0; i < WINDOWS.size(); i++) {
                SlateWindow w = WINDOWS.get(i);
                int[] saved = ProfileManager.get().windowStates.get(w.id);
                if (saved != null && saved.length >= 3) {
                    w.x = saved[0];
                    w.y = saved[1];
                    if (w.kind != SlateWindow.Kind.MASTER_HUB) {
                        w.open = (saved[2] == 1);
                    }
                }
            }
        }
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

    private void resetWindowPositions() {
        windowsInitialized = false;
        ProfileManager.get().windowStates.clear();
        ensureWindowsCreated();
        for (int i = 0; i < WINDOWS.size(); i++) {
            SlateWindow w = WINDOWS.get(i);
            w.openSpring.snap(w.open ? 1.0F : 0.0F);
        }
        showStatus("Window positions reset");
    }

    private void showStatus(String msg) {
        this.statusBanner = msg;
        this.statusBannerMs = System.currentTimeMillis();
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

        textInputFocused = searchFocused || focusedTextSetting != null || creatingProfileFocused;

        float p = menuSpring.update(dt, closing ? 0.18F : 0.26F);
        if (closing && p <= 0.02F) {
            this.mc.displayGuiScreen(null);
            return;
        }

        // Update dragging
        if (draggingWindow != null) {
            draggingWindow.x = mouseX - dragOffsetX;
            draggingWindow.y = mouseY - dragOffsetY;
            draggingWindow.clampToScreen(this.width, this.height);
        }
        if (draggingSlider != null) {
            double pct = Math.max(0.0D, Math.min(1.0D, (mouseX - draggingSliderX) / Math.max(1.0D, draggingSliderW)));
            draggingSlider.set(draggingSlider.min + pct * (draggingSlider.max - draggingSlider.min));
        }

        // Update docs modal spring
        docsSpring.setTarget(docsModalModule != null ? 1.0F : 0.0F);
        float docsP = docsSpring.update(dt, docsModalModule != null ? 0.22F : 0.16F);

        // 1. Frosted Backdrop Dim & Blur Veil (scales cleanly with spring progress)
        if (SlateClient.get().blurBackground) {
            SlateRender2D.drawRect(0, 0, this.width, this.height, SlateTheme.withAlpha(0x0A0B0E, 0.42F * p));
        } else {
            SlateRender2D.drawRect(0, 0, this.width, this.height, SlateTheme.withAlpha(0x0A0B0E, 0.22F * p));
        }

        // 2. Render all open/animating windows
        for (int i = 0; i < WINDOWS.size(); i++) {
            SlateWindow w = WINDOWS.get(i);
            float wp = w.openSpring.update(dt, w.open ? 0.26F : 0.18F);
            float combined = wp * p;
            if (combined <= 0.02F) continue;
            renderWindow(w, combined, dt, mouseX, mouseY);
        }

        // 3. Render Bottom-Middle Search Bar & Live Search Results
        renderBottomSearchBar(p, mouseX, mouseY);

        // 4. Render Status Toast if active
        if (!statusBanner.isEmpty() && System.currentTimeMillis() - statusBannerMs < 2200L) {
            SlateFontRenderer font = SlateFontRenderer.small();
            float tw = font.getStringWidth(statusBanner) + 18.0F;
            float tx = (this.width - tw) * 0.5F;
            float ty = 14.0F;
            SlateRender2D.drawRoundedRect(tx, ty, tw, 18.0D, 6.0D, SlateTheme.withAlpha(SlateTheme.BG_HEADER, 0.94F * p));
            SlateRender2D.drawRoundedOutline(tx, ty, tw, 18.0D, 6.0D, 1.0F, SlateTheme.withAlpha(SlateTheme.ACTIVE_GREEN, 0.55F * p));
            font.drawCenteredString(statusBanner, this.width * 0.5F, ty + 5.0F, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, p));
        }

        // 5. Render Detailed "i" Docs Modal on top
        if (docsP > 0.02F && docsModalModule != null) {
            renderDocsModal(docsModalModule, docsP * p, mouseX, mouseY);
        }
    }

    private void renderWindow(SlateWindow w, float progress, float dt, int mx, int my) {
        // DOC-03 choreography: Opacity 0.35 -> 1.0 (on open), Scale 0.94 -> 1.00, Y-Offset +8px -> 0px
        float alpha = closing ? progress : (0.35F + 0.65F * progress);
        float scale = closing ? (0.96F + 0.04F * progress) : (0.94F + 0.06F * progress);
        float yOff = closing ? (5.0F * (1.0F - progress)) : (8.0F * (1.0F - progress));

        float contentH = computeWindowContentHeight(w, dt);
        float headerH = 24.0F;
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

        // Local mouse coordinates for crisp hit-testing
        int lmx = mx - Math.round(w.x);
        int lmy = my - Math.round(w.y + yOff);

        // Frosted Glass Panel + Subtle Header Divider
        SlateRender2D.drawFrostedWindowPanel(0, 0, w.width, totalH, SlateTheme.CORNER_RADIUS, progress, alpha);
        SlateRender2D.drawRect(6, headerH, w.width - 12, 1, SlateTheme.withAlpha(0xFFFFFF, 0.09F * alpha));

        // Title
        SlateFontRenderer.bold().drawString(w.title, 9.0F, 7.5F, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));

        // Header Right: Profile Badge (on Hub) + "X" Exit Button
        if (w.kind == SlateWindow.Kind.MASTER_HUB) {
            String prof = ProfileManager.get().getActiveProfile();
            SlateFontRenderer small = SlateFontRenderer.small();
            float pw = small.getStringWidth(prof);
            small.drawString(prof, w.width - pw - 22.0F, 8.5F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
        }

        boolean hoverX = SlateRender2D.isInside(lmx, lmy, w.width - 18, 5, 13, 13);
        int xCol = hoverX ? SlateTheme.CLOSE_RED_HOVER : SlateTheme.TEXT_MUTED;
        SlateFontRenderer.bold().drawCenteredString("x", w.width - 11.5F, 6.5F, SlateTheme.withAlpha(xCol, alpha));

        // Scissor-clipped body
        GlStateManager.popMatrix();
        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, cy, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        GlStateManager.translate(-w.width * 0.5F, -totalH * 0.5F, 0.0F);

        if (scale > 0.985F) {
            SlateRender2D.enableScissor(this.mc, w.x + 1, w.y + yOff + headerH + 1, w.width - 2, visibleBodyH + 2);
        }

        float curY = headerH + 3.0F - w.scrollOffset;
        if (w.kind == SlateWindow.Kind.MASTER_HUB) {
            renderMasterHubBody(w, curY, progress, alpha, lmx, lmy);
        } else if (w.kind == SlateWindow.Kind.CATEGORY) {
            renderCategoryBody(w, curY, progress, alpha, dt, lmx, lmy);
        } else if (w.kind == SlateWindow.Kind.PROFILES) {
            renderProfilesBody(w, curY, alpha, lmx, lmy);
        } else if (w.kind == SlateWindow.Kind.MACROS) {
            renderMacrosBody(w, curY, alpha);
        } else if (w.kind == SlateWindow.Kind.UI_THEME) {
            renderUiThemeBody(w, curY, alpha, lmx, lmy);
        } else if (w.kind == SlateWindow.Kind.CREDITS) {
            renderCreditsBody(w, curY, alpha);
        }

        if (scale > 0.985F) {
            SlateRender2D.disableScissor();
        }

        // Crisp Hairline Border with Opening Glint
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

            float rowAlpha = rowCascadeAlpha(progress, i) * alpha;
            boolean hover = SlateRender2D.isInside(lmx, lmy, 4, y, w.width - 8, 19);

            if (isOpen) {
                SlateRender2D.drawRoundedRect(5, y, w.width - 10, 18, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, 0.85F * rowAlpha));
            } else if (hover) {
                SlateRender2D.drawRoundedRect(5, y, w.width - 10, 18, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_HOVER, 0.85F * rowAlpha));
            }

            if (enabledCount > 0) {
                SlateRender2D.drawRoundedRect(5, y + 3, 2, 12, 1, SlateTheme.withAlpha(SlateTheme.ACTIVE_GREEN, rowAlpha));
            }

            int txtCol = isOpen ? SlateTheme.TEXT_PRIMARY : (hover ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_SECONDARY);
            font.drawString(c.displayName, 12.0F, y + 4.5F, SlateTheme.withAlpha(txtCol, rowAlpha));

            if (enabledCount > 0) {
                String badge = String.valueOf(enabledCount);
                small.drawString(badge, w.width - small.getStringWidth(badge) - 18.0F, y + 5.5F, SlateTheme.withAlpha(SlateTheme.ACTIVE_GREEN, rowAlpha));
            }
            small.drawString(isOpen ? "-" : ">", w.width - 13.0F, y + 5.5F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, rowAlpha));
            y += 20.0F;
        }

        // Divider + OTHER Management Section
        SlateRender2D.drawRect(8, y + 2, w.width - 16, 1, SlateTheme.withAlpha(0xFFFFFF, 0.08F * alpha));
        y += 7.0F;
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
            boolean hover = SlateRender2D.isInside(lmx, lmy, 4, y, w.width - 8, 18);
            if (isOpen) {
                SlateRender2D.drawRoundedRect(5, y, w.width - 10, 17, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, 0.85F * alpha));
            } else if (hover) {
                SlateRender2D.drawRoundedRect(5, y, w.width - 10, 17, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(SlateTheme.BG_HOVER, 0.85F * alpha));
            }
            font.drawString(mgmt[i][1], 12.0F, y + 4.0F, SlateTheme.withAlpha(isOpen || hover ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_SECONDARY, alpha));
            small.drawString(isOpen ? "-" : ">", w.width - 13.0F, y + 5.0F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            y += 19.0F;
        }
    }

    private void renderCategoryBody(SlateWindow w, float startY, float progress, float alpha, float dt, int lmx, int lmy) {
        List<Module> mods = SlateClient.get().getModulesByCategory(w.category);
        SlateFontRenderer font = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();

        if (mods.isEmpty()) {
            small.drawCenteredString("Coming in Stage 4+", w.width * 0.5F, startY + 12.0F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            return;
        }

        float y = startY;
        for (int i = 0; i < mods.size(); i++) {
            Module m = mods.get(i);
            m.toggleAnim = SpringAnim.approach(m.toggleAnim, m.isEnabled() ? 1.0F : 0.0F, 16.0F, dt);
            m.expandAnim = SpringAnim.approach(m.expandAnim, m.expanded ? 1.0F : 0.0F, 14.0F, dt);

            float rowAlpha = rowCascadeAlpha(progress, i) * alpha;
            boolean hover = SlateRender2D.isInside(lmx, lmy, 4, y, w.width - 8, 20);

            int rowBg = SlateTheme.lerpRgb(hover ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, SlateTheme.ACTIVE_GREEN_BG, m.toggleAnim * 0.85F);
            SlateRender2D.drawRoundedRect(5, y, w.width - 10, 19, SlateTheme.SMALL_RADIUS, SlateTheme.withAlpha(rowBg, 0.90F * rowAlpha));

            // Left 2px active accent bar morphing from vertical center (DOC-03)
            if (m.toggleAnim > 0.02F) {
                float barH = 13.0F * m.toggleAnim;
                SlateRender2D.drawRoundedRect(5, y + (19.0F - barH) * 0.5F, 2.0D, barH, 1.0D,
                        SlateTheme.withAlpha(SlateTheme.ACTIVE_GREEN, rowAlpha));
            }

            int nameRgb = SlateTheme.lerpRgb(SlateTheme.TEXT_SECONDARY, SlateTheme.ACTIVE_GREEN, m.toggleAnim);
            font.drawString(font.trimToWidth(m.name, w.width - 44.0F), 11.0F, y + 5.0F, SlateTheme.withAlpha(nameRgb, rowAlpha));

            // Minimal "i" Docs icon (replaces hover tooltip clutter)
            boolean hoverI = SlateRender2D.isInside(lmx, lmy, w.width - 30, y + 3, 12, 13);
            small.drawCenteredString("i", w.width - 24.0F, y + 5.5F,
                    SlateTheme.withAlpha(hoverI ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_MUTED, rowAlpha));

            // Minimal expand chevron (no ugly 3 vertical dots!)
            boolean hoverExp = SlateRender2D.isInside(lmx, lmy, w.width - 17, y + 3, 11, 13);
            small.drawCenteredString(m.expanded ? "v" : ">", w.width - 11.5F, y + 5.5F,
                    SlateTheme.withAlpha(hoverExp ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_MUTED, rowAlpha));

            y += 21.0F;

            // Smooth inline settings drawer
            if (m.expandAnim > 0.02F) {
                float fullDrawerH = computeModuleDrawerHeight(m);
                float curDrawerH = fullDrawerH * m.expandAnim;
                SlateRender2D.drawRoundedRect(6, y, w.width - 12, curDrawerH, 4.0D, SlateTheme.withAlpha(SlateTheme.BG_DRAWER, 0.92F * alpha));
                if (m.expandAnim > 0.35F) {
                    renderModuleSettings(m, 9.0F, y + 3.0F, w.width - 18.0F, alpha * m.expandAnim, lmx, lmy);
                }
                y += curDrawerH + 3.0F;
            }
        }
    }

    private void renderModuleSettings(Module m, float x, float startY, float width, float alpha, int lmx, int lmy) {
        float y = startY;
        SlateFontRenderer small = SlateFontRenderer.small();

        // Keybind Row
        boolean hoverKey = SlateRender2D.isInside(lmx, lmy, x, y, width, 15);
        if (hoverKey) SlateRender2D.drawRoundedRect(x, y, width, 14, 3, SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
        small.drawString("Keybind", x + 3, y + 3.5F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
        String bindTxt = (listeningModuleBind == m) ? "Listening..." : SlateInput.getBindName(m.getKeyCode());
        small.drawString(bindTxt, x + width - small.getStringWidth(bindTxt) - 3, y + 3.5F,
                SlateTheme.withAlpha(listeningModuleBind == m ? SlateTheme.ACTIVE_GREEN : SlateTheme.TEXT_PRIMARY, alpha));
        y += 16.0F;

        List<Setting> list = m.getSettings();
        for (int i = 0; i < list.size(); i++) {
            Setting s = list.get(i);
            if (s instanceof Setting.BoolSetting) {
                Setting.BoolSetting bs = (Setting.BoolSetting) s;
                small.drawString(small.trimToWidth(bs.name, width - 26), x + 3, y + 3.5F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                double pillX = x + width - 20;
                double pillY = y + 3;
                int pillBg = bs.get() ? SlateTheme.ACTIVE_GREEN : SlateTheme.BG_CONTROL;
                SlateRender2D.drawRoundedRect(pillX, pillY, 18, 9, 4.5D, SlateTheme.withAlpha(pillBg, alpha));
                double knobX = bs.get() ? (pillX + 10.5D) : (pillX + 1.5D);
                SlateRender2D.drawRoundedRect(knobX, pillY + 1.5D, 6, 6, 3.0D, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
                y += 16.0F;
            } else if (s instanceof Setting.NumberSetting) {
                Setting.NumberSetting ns = (Setting.NumberSetting) s;
                small.drawString(small.trimToWidth(ns.name, width - 34), x + 3, y + 2.0F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                String val = ns.formatValue();
                small.drawString(val, x + width - small.getStringWidth(val) - 3, y + 2.0F, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
                double trackX = x + 3;
                double trackW = width - 6;
                double pct = (ns.get() - ns.min) / Math.max(0.0001D, ns.max - ns.min);
                SlateRender2D.drawRoundedRect(trackX, y + 13.0D, trackW, 3.0D, 1.5D, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
                SlateRender2D.drawRoundedRect(trackX, y + 13.0D, trackW * pct, 3.0D, 1.5D, SlateTheme.withAlpha(SlateTheme.ACTIVE_GREEN, alpha));
                y += 20.0F;
            } else if (s instanceof Setting.ModeSetting) {
                Setting.ModeSetting ms = (Setting.ModeSetting) s;
                small.drawString(small.trimToWidth(ms.name, width - 48), x + 3, y + 3.5F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                String mv = ms.getMode();
                small.drawString(mv, x + width - small.getStringWidth(mv) - 3, y + 3.5F, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
                y += 16.0F;
            } else if (s instanceof Setting.ColorSetting) {
                Setting.ColorSetting cs = (Setting.ColorSetting) s;
                small.drawString(small.trimToWidth(cs.name, width - 40), x + 3, y + 3.5F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                SlateRender2D.drawRoundedRect(x + width - 15, y + 2.5D, 12, 10, 3, SlateTheme.withAlpha(cs.resolveRgb(0.0F), alpha));
                String chTxt = cs.isChroma() ? "CH" : (cs.getOpacity() + "%");
                small.drawString(chTxt, x + width - 19 - small.getStringWidth(chTxt), y + 3.5F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
                y += 16.0F;
            } else if (s instanceof Setting.KeybindSetting) {
                Setting.KeybindSetting ks = (Setting.KeybindSetting) s;
                small.drawString(small.trimToWidth(ks.name, width - 38), x + 3, y + 3.5F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                String kt = (listeningKeySetting == ks) ? "..." : SlateInput.getBindName(ks.getKeyCode());
                small.drawString(kt, x + width - small.getStringWidth(kt) - 3, y + 3.5F, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
                y += 16.0F;
            } else if (s instanceof Setting.TextSetting) {
                Setting.TextSetting ts = (Setting.TextSetting) s;
                small.drawString(ts.name, x + 3, y + 1.5F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
                boolean foc = (focusedTextSetting == ts);
                SlateRender2D.drawRoundedRect(x + 2, y + 11, width - 4, 14, 3, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
                if (foc) SlateRender2D.drawRoundedOutline(x + 2, y + 11, width - 4, 14, 3, 1.0F, SlateTheme.withAlpha(SlateTheme.ACTIVE_GREEN, alpha));
                String disp = ts.get() + (foc && ((System.currentTimeMillis() / 500L) % 2L == 0L) ? "|" : "");
                small.drawString(small.trimToWidth(disp, width - 10), x + 5, y + 14.5F, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
                y += 28.0F;
            } else if (s instanceof Setting.ChecklistSetting) {
                small.drawString(s.name + " (" + ((Setting.ChecklistSetting) s).getSelected().size() + ")", x + 3, y + 3.5F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                y += 16.0F;
            }
        }

        // Reset Defaults row
        boolean hoverRst = SlateRender2D.isInside(lmx, lmy, x, y, width, 14);
        if (hoverRst) SlateRender2D.drawRoundedRect(x, y, width, 14, 3, SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
        small.drawCenteredString("Reset Defaults", x + width * 0.5F, y + 3.5F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
    }

    private void renderProfilesBody(SlateWindow w, float startY, float alpha, int lmx, int lmy) {
        float y = startY;
        SlateFontRenderer font = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();
        List<String> profiles = ProfileManager.get().listProfiles();
        String active = ProfileManager.get().getActiveProfile();

        for (int i = 0; i < profiles.size(); i++) {
            String name = profiles.get(i);
            boolean isAct = name.equalsIgnoreCase(active);
            boolean hover = SlateRender2D.isInside(lmx, lmy, 5, y, w.width - 10, 18);
            int bg = isAct ? SlateTheme.ACTIVE_GREEN_BG : (hover ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE);
            SlateRender2D.drawRoundedRect(5, y, w.width - 10, 17, 4, SlateTheme.withAlpha(bg, alpha));
            font.drawString(name, 11.0F, y + 4.0F, SlateTheme.withAlpha(isAct ? SlateTheme.ACTIVE_GREEN : SlateTheme.TEXT_PRIMARY, alpha));
            if (!"Default".equalsIgnoreCase(name)) {
                small.drawString("x", w.width - 14.0F, y + 4.5F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            }
            y += 19.0F;
        }

        // New Profile Input
        y += 3.0F;
        SlateRender2D.drawRoundedRect(5, y, w.width - 42, 16, 4, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        if (creatingProfileFocused) {
            SlateRender2D.drawRoundedOutline(5, y, w.width - 42, 16, 4, 1.0F, SlateTheme.withAlpha(SlateTheme.ACTIVE_GREEN, alpha));
        }
        String disp = newProfileName.isEmpty() && !creatingProfileFocused ? "New profile..." : newProfileName;
        small.drawString(small.trimToWidth(disp, w.width - 50), 9.0F, y + 4.5F,
                SlateTheme.withAlpha(newProfileName.isEmpty() ? SlateTheme.TEXT_MUTED : SlateTheme.TEXT_PRIMARY, alpha));

        boolean hoverAdd = SlateRender2D.isInside(lmx, lmy, w.width - 34, y, 29, 16);
        SlateRender2D.drawRoundedRect(w.width - 34, y, 29, 16, 4, SlateTheme.withAlpha(hoverAdd ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, alpha));
        small.drawCenteredString("Add", w.width - 19.5F, y + 4.5F, SlateTheme.withAlpha(SlateTheme.ACTIVE_GREEN, alpha));
        y += 21.0F;

        // Export / Import Clipboard
        float half = (w.width - 14) * 0.5F;
        SlateRender2D.drawRoundedRect(5, y, half, 16, 4, SlateTheme.withAlpha(SlateTheme.BG_SURFACE, alpha));
        small.drawCenteredString("Export", 5 + half * 0.5F, y + 4.5F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        SlateRender2D.drawRoundedRect(9 + half, y, half, 16, 4, SlateTheme.withAlpha(SlateTheme.BG_SURFACE, alpha));
        small.drawCenteredString("Import", 9 + half * 1.5F, y + 4.5F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
    }

    private void renderMacrosBody(SlateWindow w, float startY, float alpha) {
        SlateFontRenderer small = SlateFontRenderer.small();
        small.drawCenteredString("Macro Creator mounts", w.width * 0.5F, startY + 12.0F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        small.drawCenteredString("in Stage 5 (Utility)", w.width * 0.5F, startY + 24.0F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
    }

    private void renderUiThemeBody(SlateWindow w, float startY, float alpha, int lmx, int lmy) {
        SlateClient c = SlateClient.get();
        SlateFontRenderer small = SlateFontRenderer.small();
        float y = startY;
        float x = 7.0F;
        float bw = w.width - 14.0F;

        // 1. Menu Key
        drawSimpleRow(x, y, bw, "Menu Key", listeningMenuKey ? "Press key..." : SlateInput.getBindName(c.menuKeyCode),
                listeningMenuKey ? SlateTheme.ACTIVE_GREEN : SlateTheme.TEXT_PRIMARY, alpha, lmx, lmy);
        y += 18.0F;

        // 2. Double-Tap Menu Key
        drawToggleRow(x, y, bw, "Double-Tap Key", c.menuDoubleTap, alpha);
        y += 18.0F;

        // 3. Backdrop Veil / Blur
        drawToggleRow(x, y, bw, "Backdrop Dim/Blur", c.blurBackground, alpha);
        y += 18.0F;

        // 4. Animation Speed
        String[] speeds = new String[]{"Snappy", "Smooth", "Instant"};
        drawSimpleRow(x, y, bw, "Animations", speeds[Math.max(0, Math.min(2, c.animationSpeedMode))], SlateTheme.TEXT_PRIMARY, alpha, lmx, lmy);
        y += 18.0F;

        // 5. Remember Positions
        drawToggleRow(x, y, bw, "Save Positions", c.rememberWindowPositions, alpha);
        y += 22.0F;

        // 6. Reset Positions Button
        boolean hoverRst = SlateRender2D.isInside(lmx, lmy, x, y, bw, 17);
        SlateRender2D.drawRoundedRect(x, y, bw, 17, 4, SlateTheme.withAlpha(hoverRst ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, alpha));
        small.drawCenteredString("Reset Window Positions", x + bw * 0.5F, y + 5.0F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
    }

    private void renderCreditsBody(SlateWindow w, float startY, float alpha) {
        SlateFontRenderer bold = SlateFontRenderer.bold();
        SlateFontRenderer small = SlateFontRenderer.small();
        bold.drawCenteredString("SlateOptimizer", w.width * 0.5F, startY + 6.0F, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
        small.drawCenteredString("v" + SlateClient.CLIENT_VERSION + " (1.8.9 Forge)", w.width * 0.5F, startY + 19.0F, SlateTheme.withAlpha(SlateTheme.ACTIVE_GREEN, alpha));
        small.drawCenteredString("Author: Thewier / OnceBest", w.width * 0.5F, startY + 36.0F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        small.drawCenteredString("getslate.xyz", w.width * 0.5F, startY + 49.0F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
    }

    private void drawSimpleRow(float x, float y, float w, String left, String right, int rightCol, float alpha, int lmx, int lmy) {
        SlateFontRenderer small = SlateFontRenderer.small();
        boolean hover = SlateRender2D.isInside(lmx, lmy, x, y, w, 16);
        if (hover) SlateRender2D.drawRoundedRect(x, y, w, 16, 4, SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
        small.drawString(left, x + 4, y + 4.5F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        small.drawString(right, x + w - small.getStringWidth(right) - 4, y + 4.5F, SlateTheme.withAlpha(rightCol, alpha));
    }

    private void drawToggleRow(float x, float y, float w, String label, boolean on, float alpha) {
        SlateFontRenderer small = SlateFontRenderer.small();
        small.drawString(label, x + 4, y + 4.5F, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
        double px = x + w - 21;
        double py = y + 3.5D;
        SlateRender2D.drawRoundedRect(px, py, 18, 9, 4.5D, SlateTheme.withAlpha(on ? SlateTheme.ACTIVE_GREEN : SlateTheme.BG_CONTROL, alpha));
        SlateRender2D.drawRoundedRect(on ? (px + 10.5D) : (px + 1.5D), py + 1.5D, 6, 6, 3.0D, SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha));
    }

    /**
     * Bottom-Middle Search Box with All / Modules / Settings filters + live results popup.
     */
    private void renderBottomSearchBar(float progress, int mx, int my) {
        float barW = 248.0F;
        float barH = 24.0F;
        float barX = (this.width - barW) * 0.5F;
        float barY = this.height - barH - 30.0F + 10.0F * (1.0F - progress);
        float alpha = closing ? progress : (0.35F + 0.65F * progress);

        SlateRender2D.drawElevationShadow(barX, barY, barW, barH, 8.0D, progress, alpha);
        SlateRender2D.drawRoundedRect(barX, barY, barW, barH, 8.0D, SlateTheme.withAlpha(SlateTheme.BG_SEARCH, 0.94F * alpha));
        int borderCol = searchFocused ? SlateTheme.withAlpha(SlateTheme.ACTIVE_GREEN, 0.60F * alpha) : SlateTheme.borderGlint(progress, alpha);
        SlateRender2D.drawRoundedOutline(barX, barY, barW, barH, 8.0D, 1.15F, borderCol);

        SlateFontRenderer font = SlateFontRenderer.regular();
        SlateFontRenderer small = SlateFontRenderer.small();

        String placeholder = "Search modules or settings...";
        String text = searchQuery.isEmpty() && !searchFocused ? placeholder : searchQuery;
        if (searchFocused && ((System.currentTimeMillis() / 500L) % 2L == 0L)) text = text + "|";
        int txtCol = (searchQuery.isEmpty() && !searchFocused) ? SlateTheme.TEXT_MUTED : SlateTheme.TEXT_PRIMARY;
        font.drawString(font.trimToWidth(text, 134.0F), barX + 10.0F, barY + 7.5F, SlateTheme.withAlpha(txtCol, alpha));

        // Filter Chips: All | Mod | Set
        String[] chips = new String[]{"All", "Mod", "Set"};
        float chipX = barX + barW - 96.0F;
        for (int i = 0; i < chips.length; i++) {
            float cw = 28.0F;
            boolean sel = (searchFilterMode == i);
            boolean hov = SlateRender2D.isInside(mx, my, chipX, barY + 4, cw, 16);
            int cBg = sel ? SlateTheme.ACTIVE_GREEN_BG : (hov ? SlateTheme.BG_HOVER : SlateTheme.BG_CONTROL);
            SlateRender2D.drawRoundedRect(chipX, barY + 4, cw, 16, 4.0D, SlateTheme.withAlpha(cBg, alpha));
            small.drawCenteredString(chips[i], chipX + cw * 0.5F, barY + 8.5F,
                    SlateTheme.withAlpha(sel ? SlateTheme.ACTIVE_GREEN : SlateTheme.TEXT_SECONDARY, alpha));
            chipX += cw + 3.0F;
        }

        // Live Results Popup above the bottom search bar when query is non-empty
        if (!searchQuery.trim().isEmpty()) {
            List<Module> matches = findSearchMatches(searchQuery.trim().toLowerCase());
            int count = Math.min(6, matches.size());
            float popH = Math.max(22.0F, count * 20.0F + 8.0F);
            float popY = barY - popH - 6.0F;
            SlateRender2D.drawRoundedRect(barX, popY, barW, popH, 7.0D, SlateTheme.withAlpha(SlateTheme.BG_WINDOW, 0.95F * alpha));
            SlateRender2D.drawRoundedOutline(barX, popY, barW, popH, 7.0D, 1.0F, SlateTheme.borderGlint(progress, alpha));

            if (matches.isEmpty()) {
                small.drawCenteredString("No matching modules or settings", barX + barW * 0.5F, popY + 7.0F, SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            } else {
                for (int i = 0; i < count; i++) {
                    Module m = matches.get(i);
                    float ry = popY + 4.0F + i * 20.0F;
                    boolean hov = SlateRender2D.isInside(mx, my, barX + 4, ry, barW - 8, 18);
                    if (hov) SlateRender2D.drawRoundedRect(barX + 4, ry, barW - 8, 18, 4, SlateTheme.withAlpha(SlateTheme.BG_HOVER, alpha));
                    font.drawString(m.name, barX + 10, ry + 4.5F, SlateTheme.withAlpha(m.isEnabled() ? SlateTheme.ACTIVE_GREEN : SlateTheme.TEXT_PRIMARY, alpha));
                    small.drawString(m.category.displayName, barX + barW - small.getStringWidth(m.category.displayName) - 10, ry + 5.5F,
                            SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
                }
            }
        }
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
        float mh = Math.max(88.0F, 44.0F + wrapped.size() * 12.0F);
        float mxPos = (this.width - mw) * 0.5F;
        float myPos = (this.height - mh) * 0.5F + 8.0F * (1.0F - progress);

        SlateRender2D.drawElevationShadow(mxPos, myPos, mw, mh, 10.0D, progress, progress);
        SlateRender2D.drawRoundedRect(mxPos, myPos, mw, mh, 10.0D, SlateTheme.withAlpha(SlateTheme.BG_WINDOW, 0.97F * progress));
        SlateRender2D.drawRoundedOutline(mxPos, myPos, mw, mh, 10.0D, 1.2F, SlateTheme.borderGlint(progress, progress));

        SlateFontRenderer.bold().drawString(m.name + "  [" + m.category.displayName + "]", mxPos + 12, myPos + 10,
                SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, progress));

        boolean hoverX = SlateRender2D.isInside(mx, my, mxPos + mw - 20, myPos + 7, 14, 14);
        SlateFontRenderer.bold().drawCenteredString("x", mxPos + mw - 13, myPos + 9,
                SlateTheme.withAlpha(hoverX ? SlateTheme.CLOSE_RED_HOVER : SlateTheme.TEXT_MUTED, progress));

        SlateRender2D.drawRect(mxPos + 10, myPos + 25, mw - 20, 1, SlateTheme.withAlpha(0xFFFFFF, 0.08F * progress));

        float ty = myPos + 32.0F;
        for (int i = 0; i < wrapped.size(); i++) {
            SlateFontRenderer.regular().drawString(wrapped.get(i), mxPos + 12, ty, SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, progress));
            ty += 12.0F;
        }
    }

    private float rowCascadeAlpha(float windowProgress, int rowIndex) {
        float delay = 0.08F + rowIndex * 0.03F;
        float local = (windowProgress - delay) / Math.max(0.05F, 1.0F - delay);
        return Math.max(0.0F, Math.min(1.0F, local));
    }

    private float computeWindowContentHeight(SlateWindow w, float dt) {
        if (w.kind == SlateWindow.Kind.MASTER_HUB) return Category.values().length * 20.0F + 98.0F;
        if (w.kind == SlateWindow.Kind.PROFILES) return ProfileManager.get().listProfiles().size() * 19.0F + 48.0F;
        if (w.kind == SlateWindow.Kind.MACROS) return 52.0F;
        if (w.kind == SlateWindow.Kind.UI_THEME) return 118.0F;
        if (w.kind == SlateWindow.Kind.CREDITS) return 68.0F;
        if (w.kind == SlateWindow.Kind.CATEGORY) {
            List<Module> mods = SlateClient.get().getModulesByCategory(w.category);
            if (mods.isEmpty()) return 34.0F;
            float h = 6.0F;
            for (int i = 0; i < mods.size(); i++) {
                Module m = mods.get(i);
                h += 21.0F;
                if (m.expandAnim > 0.02F) h += computeModuleDrawerHeight(m) * m.expandAnim + 3.0F;
            }
            return h;
        }
        return 60.0F;
    }

    private float computeModuleDrawerHeight(Module m) {
        float h = 22.0F; // Keybind + padding
        List<Setting> sets = m.getSettings();
        for (int i = 0; i < sets.size(); i++) {
            Setting s = sets.get(i);
            if (s instanceof Setting.NumberSetting) h += 20.0F;
            else if (s instanceof Setting.TextSetting) h += 28.0F;
            else h += 16.0F;
        }
        h += 17.0F; // Reset Defaults
        return h;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        // Capture mouse button binds if listening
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

        // Docs Modal absorbs clicks when open
        if (docsModalModule != null) {
            docsModalModule = null;
            return;
        }

        // Reset text focus unless clicking back inside
        searchFocused = false;
        focusedTextSetting = null;
        creatingProfileFocused = false;

        // 1. Check Bottom-Middle Search Bar & Results Popup
        float barW = 248.0F;
        float barH = 24.0F;
        float barX = (this.width - barW) * 0.5F;
        float barY = this.height - barH - 30.0F;

        if (!searchQuery.trim().isEmpty()) {
            List<Module> matches = findSearchMatches(searchQuery.trim().toLowerCase());
            int count = Math.min(6, matches.size());
            float popH = Math.max(22.0F, count * 20.0F + 8.0F);
            float popY = barY - popH - 6.0F;
            if (SlateRender2D.isInside(mouseX, mouseY, barX, popY, barW, popH)) {
                for (int i = 0; i < count; i++) {
                    float ry = popY + 4.0F + i * 20.0F;
                    if (SlateRender2D.isInside(mouseX, mouseY, barX + 4, ry, barW - 8, 18)) {
                        Module m = matches.get(i);
                        if (mouseButton == 0) {
                            m.toggle();
                        } else {
                            SlateWindow cw = getWindowById("cat_" + m.category.name().toLowerCase());
                            if (cw != null) cw.setOpen(true);
                            m.expanded = true;
                        }
                        return;
                    }
                }
                return;
            }
        }

        if (SlateRender2D.isInside(mouseX, mouseY, barX, barY, barW, barH)) {
            float chipX = barX + barW - 96.0F;
            for (int i = 0; i < 3; i++) {
                if (SlateRender2D.isInside(mouseX, mouseY, chipX, barY + 4, 28, 16)) {
                    searchFilterMode = i;
                    return;
                }
                chipX += 31.0F;
            }
            searchFocused = true;
            return;
        }

        // 2. Check Windows top-to-bottom (reverse render order)
        for (int i = WINDOWS.size() - 1; i >= 0; i--) {
            SlateWindow w = WINDOWS.get(i);
            if (!w.open) continue;
            if (!SlateRender2D.isInside(mouseX, mouseY, w.x, w.y, w.width, w.lastRenderedHeight)) continue;

            // Bring clicked window to front
            WINDOWS.remove(i);
            WINDOWS.add(w);

            int lmx = mouseX - Math.round(w.x);
            int lmy = mouseY - Math.round(w.y);

            // Header X button or Drag
            if (lmy <= 24) {
                if (SlateRender2D.isInside(lmx, lmy, w.width - 18, 5, 13, 13)) {
                    if (w.kind == SlateWindow.Kind.MASTER_HUB) requestClose();
                    else w.setOpen(false);
                    return;
                }
                if (mouseButton == 0) {
                    draggingWindow = w;
                    dragOffsetX = mouseX - w.x;
                    dragOffsetY = mouseY - w.y;
                }
                return;
            }

            float curY = 27.0F - w.scrollOffset;
            if (w.kind == SlateWindow.Kind.MASTER_HUB) {
                handleMasterHubClick(w, curY, lmx, lmy);
            } else if (w.kind == SlateWindow.Kind.CATEGORY) {
                handleCategoryClick(w, curY, lmx, lmy, mouseX, mouseButton);
            } else if (w.kind == SlateWindow.Kind.PROFILES) {
                handleProfilesClick(w, curY, lmx, lmy);
            } else if (w.kind == SlateWindow.Kind.UI_THEME) {
                handleUiThemeClick(w, curY, lmx, lmy);
            }
            return;
        }
    }

    private void handleMasterHubClick(SlateWindow w, float startY, int lmx, int lmy) {
        float y = startY;
        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            if (SlateRender2D.isInside(lmx, lmy, 4, y, w.width - 8, 19)) {
                SlateWindow cw = getWindowById("cat_" + cats[i].name().toLowerCase());
                if (cw != null) cw.setOpen(!cw.open);
                return;
            }
            y += 20.0F;
        }
        y += 19.0F; // Divider + OTHER label
        String[] ids = new String[]{"profiles", "macros", "ui_theme", "credits"};
        for (int i = 0; i < ids.length; i++) {
            if (SlateRender2D.isInside(lmx, lmy, 4, y, w.width - 8, 18)) {
                SlateWindow mw = getWindowById(ids[i]);
                if (mw != null) mw.setOpen(!mw.open);
                return;
            }
            y += 19.0F;
        }
    }

    private void handleCategoryClick(SlateWindow w, float startY, int lmx, int lmy, int absMouseX, int btn) {
        List<Module> mods = SlateClient.get().getModulesByCategory(w.category);
        float y = startY;
        for (int i = 0; i < mods.size(); i++) {
            Module m = mods.get(i);
            if (SlateRender2D.isInside(lmx, lmy, 4, y, w.width - 8, 20)) {
                if (SlateRender2D.isInside(lmx, lmy, w.width - 30, y + 2, 12, 15)) {
                    docsModalModule = m;
                    return;
                }
                if (btn == 1 || SlateRender2D.isInside(lmx, lmy, w.width - 17, y + 2, 12, 15)) {
                    m.expanded = !m.expanded;
                } else if (btn == 0) {
                    m.toggle();
                }
                return;
            }
            y += 21.0F;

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
            } else if (s instanceof Setting.ModeSetting) {
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 15)) {
                    ((Setting.ModeSetting) s).cycle();
                    return;
                }
                y += 16.0F;
            } else if (s instanceof Setting.ColorSetting) {
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 15)) {
                    Setting.ColorSetting cs = (Setting.ColorSetting) s;
                    if (btn == 1) {
                        cs.setChroma(!cs.isChroma());
                    } else {
                        int nextIdx = 0;
                        for (int k = 0; k < COLOR_SWATCHES.length; k++) {
                            if (COLOR_SWATCHES[k] == cs.getRgb()) {
                                nextIdx = (k + 1) % COLOR_SWATCHES.length;
                                break;
                            }
                        }
                        cs.setRgb(COLOR_SWATCHES[nextIdx]);
                    }
                    return;
                }
                y += 16.0F;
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
            } else if (s instanceof Setting.ChecklistSetting) {
                y += 16.0F;
            }
        }

        if (SlateRender2D.isInside(lmx, lmy, x, y, width, 15)) {
            m.resetSettings();
            showStatus(m.name + " reset to defaults");
        }
    }

    private void handleProfilesClick(SlateWindow w, float startY, int lmx, int lmy) {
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
            y += 19.0F;
        }
        y += 3.0F;
        if (SlateRender2D.isInside(lmx, lmy, 5, y, w.width - 42, 16)) {
            creatingProfileFocused = true;
            return;
        }
        if (SlateRender2D.isInside(lmx, lmy, w.width - 34, y, 29, 16)) {
            if (!newProfileName.trim().isEmpty()) {
                ProfileManager.get().saveProfile(newProfileName.trim());
                ProfileManager.get().loadProfile(newProfileName.trim());
                showStatus("Created " + newProfileName.trim());
                newProfileName = "";
            }
            return;
        }
        y += 21.0F;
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
        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 16)) { c.animationSpeedMode = (c.animationSpeedMode + 1) % 3; return; }
        y += 18.0F;
        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 16)) { c.rememberWindowPositions = !c.rememberWindowPositions; return; }
        y += 22.0F;
        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 17)) { resetWindowPositions(); }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        draggingWindow = null;
        draggingSlider = null;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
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
        if (listeningMenuKey) {
            if (keyCode != Keyboard.KEY_ESCAPE) SlateClient.get().menuKeyCode = keyCode;
            listeningMenuKey = false;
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
            if (docsModalModule != null) {
                docsModalModule = null;
            } else if (searchFocused || focusedTextSetting != null || creatingProfileFocused) {
                searchFocused = false;
                focusedTextSetting = null;
                creatingProfileFocused = false;
            } else {
                requestClose();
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
}

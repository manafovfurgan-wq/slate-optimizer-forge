// ... existing code ...
import com.slate.core.SlateClient;
import com.slate.core.SlateInput;
import com.slate.manager.MacroManager;
import com.slate.manager.ProfileManager;
import com.slate.module.utility.LocalNickerModule;
import com.slate.module.utility.PanicModule;
import com.slate.mixin.ISlateEntityRenderer;
// ... existing code ...
    // Active keybind / text listening
    private Module listeningModuleBind = null;
    private Setting.KeybindSetting listeningKeySetting = null;
    private boolean listeningMenuKey = false;
    private boolean listeningProfileCycleKey = false;
    private Setting.TextSetting focusedTextSetting = null;
    private boolean creatingProfileFocused = false;
    private String newProfileName = "";

    // Macro Creator window inputs & binding state
    private int listeningMacroIndex = -1;
    private int macroInputField = 0; // 0 = none, 1 = label, 2 = message, 3 = cooldown
    private String macroLabelInput = "";
    private String macroMsgInput = "";
    private String macroCooldownInput = "1000";

    // Allowed Items Floating Whitelist Panel
// ... existing code ...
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

// ... existing existing code ...
        float curY = headerH + 3.0F - w.scrollOffset;
        if (w.kind == SlateWindow.Kind.MASTER_HUB) renderMasterHubBody(w, curY, progress, alpha, lmx, lmy);
        else if (w.kind == SlateWindow.Kind.CATEGORY) renderCategoryBody(w, curY, progress, alpha, dt, lmx, lmy);
        else if (w.kind == SlateWindow.Kind.PROFILES) renderProfilesBody(w, curY, alpha, lmx, lmy);
        else if (w.kind == SlateWindow.Kind.MACROS) renderMacrosBody(w, curY, alpha, lmx, lmy);
        else if (w.kind == SlateWindow.Kind.UI_THEME) renderUiThemeBody(w, curY, alpha, lmx, lmy);
        else if (w.kind == SlateWindow.Kind.CREDITS) renderCreditsBody(w, curY, alpha);

        if (scale > 0.985F) {
// ... existing code ...
            } else if (s instanceof Setting.ChecklistSetting) {
                Setting.ChecklistSetting chk = (Setting.ChecklistSetting) s;
                boolean hov = SlateRender2D.isInside(lmx, lmy, x, y, width, 15);
                if (hov) setTooltip(chk.name, chk.description, "Click to cycle/toggle target modules.");
                small.drawString(chk.name + " (" + chk.getSelected().size() + ")", x + 3, small.centerY(y, 14.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));
                y += 16.0F;
            }
        }

        // Quick helper actions for Local Nicker & Panic drawers
        if (m instanceof LocalNickerModule) {
            float half = (width - 4.0F) * 0.5F;
            boolean hRnd = SlateRender2D.isInside(lmx, lmy, x, y, half, 14);
            boolean hClr = SlateRender2D.isInside(lmx, lmy, x + half + 4.0F, y, half, 14);
            SlateRender2D.drawRoundedRect(x, y, half, 14, 3, SlateTheme.withAlpha(hRnd ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, alpha));
            SlateRender2D.drawRoundedRect(x + half + 4.0F, y, half, 14, 3, SlateTheme.withAlpha(hClr ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, alpha));
            small.drawCenteredString("Random Nick", x + half * 0.5F, small.centerY(y, 14.0F), SlateTheme.withAlpha(sAccent, alpha));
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
                SlateRender2D.drawRoundedRect(x + 3, y + 3, 7, 7, 2, SlateTheme.withAlpha(checked ? sAccent : SlateTheme.BG_CONTROL, alpha));
                small.drawString(small.trimToWidth(target.name, width - 16.0F), x + 13, small.centerY(y, 13.0F),
                        SlateTheme.withAlpha(checked ? SlateTheme.TEXT_PRIMARY : SlateTheme.TEXT_MUTED, alpha));
                y += 14.0F;
            }
        }

        boolean hoverRst = SlateRender2D.isInside(lmx, lmy, x, y, width, 14);
// ... existing code ...
    private void renderMacrosBody(SlateWindow w, float startY, float alpha, int lmx, int lmy) {
        float y = startY;
        SlateFontRenderer small = SlateFontRenderer.small();
        int accent = SlateTheme.activeAccentRgb(0.0F);
        float x = 6.0F;
        float bw = w.width - 12.0F;
        boolean blink = ((System.currentTimeMillis() / 500L) % 2L == 0L);

        // Label field
        SlateRender2D.drawRoundedRect(x, y, bw, 15, 3.5D, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        if (macroInputField == 1) SlateRender2D.drawRoundedOutline(x, y, bw, 15, 3.5D, 1.0F, SlateTheme.withAlpha(accent, alpha));
        String lDisp = (macroLabelInput.isEmpty() && macroInputField != 1) ? "Label (e.g. GG)..." : (macroLabelInput + (macroInputField == 1 && blink ? "|" : ""));
        small.drawString(small.trimToWidth(lDisp, bw - 8), x + 4, small.centerY(y, 15.0F),
                SlateTheme.withAlpha(macroLabelInput.isEmpty() ? SlateTheme.TEXT_MUTED : SlateTheme.TEXT_PRIMARY, alpha));
        y += 17.0F;

        // Command / Message field
        SlateRender2D.drawRoundedRect(x, y, bw, 15, 3.5D, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        if (macroInputField == 2) SlateRender2D.drawRoundedOutline(x, y, bw, 15, 3.5D, 1.0F, SlateTheme.withAlpha(accent, alpha));
        String mDisp = (macroMsgInput.isEmpty() && macroInputField != 2) ? "Message (/ping, gg)..." : (macroMsgInput + (macroInputField == 2 && blink ? "|" : ""));
        small.drawString(small.trimToWidth(mDisp, bw - 8), x + 4, small.centerY(y, 15.0F),
                SlateTheme.withAlpha(macroMsgInput.isEmpty() ? SlateTheme.TEXT_MUTED : SlateTheme.TEXT_PRIMARY, alpha));
        y += 17.0F;

        // Cooldown (ms) + Add button
        float cdW = (bw - 4.0F) * 0.58F;
        float addW = bw - cdW - 4.0F;
        SlateRender2D.drawRoundedRect(x, y, cdW, 15, 3.5D, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        if (macroInputField == 3) SlateRender2D.drawRoundedOutline(x, y, cdW, 15, 3.5D, 1.0F, SlateTheme.withAlpha(accent, alpha));
        String cDisp = macroCooldownInput + (macroInputField == 3 && blink ? "|" : "") + "ms";
        small.drawString(cDisp, x + 4, small.centerY(y, 15.0F), SlateTheme.withAlpha(SlateTheme.TEXT_SECONDARY, alpha));

        boolean hovAdd = SlateRender2D.isInside(lmx, lmy, x + cdW + 4.0F, y, addW, 15);
        SlateRender2D.drawRoundedRect(x + cdW + 4.0F, y, addW, 15, 3.5D, SlateTheme.withAlpha(hovAdd ? SlateTheme.BG_HOVER : SlateTheme.BG_SURFACE, alpha));
        small.drawCenteredString("Add", x + cdW + 4.0F + addW * 0.5F, small.centerY(y, 15.0F), SlateTheme.withAlpha(accent, alpha));
        y += 19.0F;

        List<MacroManager.MacroEntry> list = MacroManager.get().getMacros();
        for (int i = 0; i < list.size(); i++) {
            MacroManager.MacroEntry entry = list.get(i);
            boolean hovRow = SlateRender2D.isInside(lmx, lmy, x, y, bw, 16);
            int bg = entry.enabled ? SlateTheme.activeRowTintRgb(i * 0.05F) : SlateTheme.BG_SURFACE;
            SlateRender2D.drawRoundedRect(x, y, bw, 15, 3.5D, SlateTheme.withAlpha(hovRow ? SlateTheme.BG_HOVER : bg, alpha));
            small.drawString(small.trimToWidth(entry.label, bw - 54.0F), x + 4, small.centerY(y, 15.0F),
                    SlateTheme.withAlpha(entry.enabled ? accent : SlateTheme.TEXT_MUTED, alpha));

            String kTxt = (listeningMacroIndex == i) ? "..." : SlateInput.getBindName(entry.keyCode);
            small.drawString(kTxt, x + bw - 26.0F - small.getStringWidth(kTxt), small.centerY(y, 15.0F),
                    SlateTheme.withAlpha(listeningMacroIndex == i ? accent : SlateTheme.TEXT_SECONDARY, alpha));
            small.drawCenteredString("x", x + bw - 8.0F, small.centerY(y, 15.0F), SlateTheme.withAlpha(SlateTheme.TEXT_MUTED, alpha));
            y += 17.0F;
        }
    }

// ... existing code ...
    private float computeWindowContentHeight(SlateWindow w) {
        if (w.kind == SlateWindow.Kind.MASTER_HUB) return Category.values().length * 19.0F + 94.0F;
        if (w.kind == SlateWindow.Kind.PROFILES) return ProfileManager.get().listProfiles().size() * 18.0F + 86.0F;
        if (w.kind == SlateWindow.Kind.MACROS) return 58.0F + MacroManager.get().getMacros().size() * 17.0F;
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
        if (m instanceof LocalNickerModule) {
            h += 16.0F;
        } else if (m instanceof PanicModule) {
            h += 15.0F + Math.max(0, SlateClient.get().getModules().size() - 1) * 14.0F;
        }
        h += 17.0F;
        return h;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (listeningMacroIndex >= 0) {
            List<MacroManager.MacroEntry> mList = MacroManager.get().getMacros();
            if (listeningMacroIndex < mList.size()) {
                mList.get(listeningMacroIndex).keyCode = SlateInput.encodeMouseButton(mouseButton);
                MacroManager.get().save();
            }
            listeningMacroIndex = -1;
            return;
        }
        if (listeningModuleBind != null) {
// ... existing code ...
        searchFocused = false;
        focusedTextSetting = null;
        creatingProfileFocused = false;
        macroInputField = 0;
        itemListInputFocused = false;

        // 1. Bottom-Middle Search Bar
// ... existing code ...
            float curY = 25.0F - w.scrollOffset;
            if (w.kind == SlateWindow.Kind.MASTER_HUB) handleMasterHubClick(w, curY, lmx, lmy);
            else if (w.kind == SlateWindow.Kind.CATEGORY) handleCategoryClick(w, curY, lmx, lmy, mouseX, mouseButton);
            else if (w.kind == SlateWindow.Kind.PROFILES) handleProfilesClick(w, curY, lmx, lmy, mouseButton);
            else if (w.kind == SlateWindow.Kind.MACROS) handleMacrosClick(w, curY, lmx, lmy, mouseButton);
            else if (w.kind == SlateWindow.Kind.UI_THEME) handleUiThemeClick(w, curY, lmx, lmy);
            return;
        }
    }

// ... existing code ...
            } else if (s instanceof Setting.ChecklistSetting) {
                Setting.ChecklistSetting chk = (Setting.ChecklistSetting) s;
                if (SlateRender2D.isInside(lmx, lmy, x, y, width, 15)) {
                    chk.setSelected(m.id, !chk.isSelected(m.id));
                    return;
                }
                y += 16.0F;
            }
        }

        if (m instanceof LocalNickerModule) {
            LocalNickerModule ln = (LocalNickerModule) m;
            float half = (width - 4.0F) * 0.5F;
            if (SlateRender2D.isInside(lmx, lmy, x, y, half, 14)) {
                ln.randomizeNick();
                showStatus("Nick: " + ln.spoofedName.get());
                return;
            }
            if (SlateRender2D.isInside(lmx, lmy, x + half + 4.0F, y, half, 14)) {
                ln.resetAliases();
                showStatus("Cleared player aliases");
                return;
            }
            y += 16.0F;
        } else if (m instanceof PanicModule) {
            PanicModule pm = (PanicModule) m;
            float qw = (width - 12.0F) / 4.0F;
            for (int pIdx = 0; pIdx < 4; pIdx++) {
                float bx = x + pIdx * (qw + 4.0F);
                if (SlateRender2D.isInside(lmx, lmy, bx, y, qw, 13)) {
                    applyPanicPreset(pm, pIdx);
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

        if (SlateRender2D.isInside(lmx, lmy, x, y, width, 15)) {
            m.resetSettings();
            showStatus(m.name + " reset to defaults");
        }
    }

    private void applyPanicPreset(PanicModule pm, int presetIdx) {
        if (presetIdx == 3) {
            pm.targetModules.clear();
            return;
        }
        List<Module> all = SlateClient.get().getModules();
        for (int i = 0; i < all.size(); i++) {
            Module m = all.get(i);
            if (m == pm) continue;
            if (presetIdx == 0 && m.category == Category.COMBAT) pm.targetModules.setSelected(m.id, true);
            else if (presetIdx == 1 && m.category == Category.ESP) pm.targetModules.setSelected(m.id, true);
            else if (presetIdx == 2 && m.category == Category.VISUALS) pm.targetModules.setSelected(m.id, true);
        }
    }

    private void handleMacrosClick(SlateWindow w, float startY, int lmx, int lmy, int btn) {
        float y = startY;
        float x = 6.0F;
        float bw = w.width - 12.0F;

        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 15)) { macroInputField = 1; return; }
        y += 17.0F;
        if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 15)) { macroInputField = 2; return; }
        y += 17.0F;

        float cdW = (bw - 4.0F) * 0.58F;
        float addW = bw - cdW - 4.0F;
        if (SlateRender2D.isInside(lmx, lmy, x, y, cdW, 15)) { macroInputField = 3; return; }
        if (SlateRender2D.isInside(lmx, lmy, x + cdW + 4.0F, y, addW, 15)) {
            int cd = 1000;
            try { cd = Integer.parseInt(macroCooldownInput.trim()); } catch (Throwable ignored) {}
            if (MacroManager.get().addMacro(macroLabelInput, macroMsgInput, 0, cd) != null) {
                macroLabelInput = "";
                macroMsgInput = "";
                showStatus("Macro added");
            }
            return;
        }
        y += 19.0F;

        List<MacroManager.MacroEntry> list = MacroManager.get().getMacros();
        for (int i = 0; i < list.size(); i++) {
            if (SlateRender2D.isInside(lmx, lmy, x, y, bw, 16)) {
                if (lmx >= x + bw - 16) {
                    MacroManager.get().removeMacro(i);
                    showStatus("Macro removed");
                } else if (lmx >= x + bw - 48) {
                    if (btn == 1) {
                        list.get(i).keyCode = 0;
                        MacroManager.get().save();
                    } else {
                        listeningMacroIndex = i;
                    }
                } else {
                    MacroManager.get().toggleMacro(i);
                }
                return;
            }
            y += 17.0F;
        }
    }

// ... existing code ...
    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (listeningMacroIndex >= 0) {
            List<MacroManager.MacroEntry> mList = MacroManager.get().getMacros();
            if (listeningMacroIndex < mList.size()) {
                MacroManager.MacroEntry entry = mList.get(listeningMacroIndex);
                if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_BACK) entry.keyCode = 0;
                else entry.keyCode = keyCode;
                MacroManager.get().save();
            }
            listeningMacroIndex = -1;
            return;
        }
        if (listeningMenuKey) {
// ... existing code ...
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
            if (macroInputField == 1) macroLabelInput = applyTextEdit(macroLabelInput, typedChar, keyCode, 16);
            else if (macroInputField == 2) macroMsgInput = applyTextEdit(macroMsgInput, typedChar, keyCode, 64);
            else if (macroInputField == 3) macroCooldownInput = applyTextEdit(macroCooldownInput, typedChar, keyCode, 5);
            return;
        }

        if (activeItemList != null && itemListInputFocused) {
// ... existing code ...

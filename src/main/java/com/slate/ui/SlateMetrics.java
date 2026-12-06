package com.slate.ui;

/** Layout constants in GUI units (1x). Figma 2x value / 2. */
public final class SlateMetrics {
    private SlateMetrics() {}

    // Grid
    public static final float MARGIN_X = 14.0F;      // 28 @2x
    public static final float MARGIN_Y = 18.0F;      // 36 @2x
    public static final float GAP = 8.0F;            // 16 @2x
    public static final float PANEL_W = 112.0F;      // 224 @2x
    public static final float HUB_W = 108.0F;        // 216 @2x

    // Panel
    public static final float HEADER_H = 22.0F;      // 44 @2x
    public static final float ROW_H = 18.0F;         // 36 @2x
    public static final float PAD_X = 7.0F;          // 14 @2x
    public static final float ICON = 7.0F;           // 14 @2x
    public static final float ICON_STROKE = 0.625F;  // 1.25 @2x

    // Drawer
    public static final float DRAWER_PAD_X = 7.0F;
    public static final float DRAWER_PAD_TOP = 3.0F;
    public static final float DRAWER_PAD_BOTTOM = 5.0F;
    public static final float TOOLBAR_H = 14.0F;     // 28 @2x
    public static final float TOGGLE_ROW_H = 16.0F;  // 32 @2x
    public static final float SINGLE_H = 20.0F;      // 40 @2x
    public static final float DUAL_H = 22.0F;        // 44 @2x
    public static final float COLOR_H = 28.0F;       // 56 @2x
    public static final float DROPDOWN_H = 16.0F;    // 32 @2x
    public static final float DROPDOWN_OPT_H = 13.0F;// 26 @2x
    public static final float CARD_H = 25.0F;        // 50 @2x
    public static final float CHECK_ROW_H = 12.0F;   // 24 @2x
    public static final float PRESET_BTN_H = 12.0F;  // 24 @2x
    public static final float FOOTER_H = 14.0F;

    // Controls
    public static final float TOGGLE_W = 16.0F, TOGGLE_H = 8.0F, TOGGLE_KNOB = 5.5F;
    public static final float RAIL_H = 2.0F;         // 4 @2x
    public static final float KNOB = 5.0F;           // 10 @2x
    public static final float THUMB_W = 4.0F, THUMB_H = 6.0F; // 8x12 @2x
    public static final float HUE_BAR_H = 3.0F;      // 6 @2x
    public static final int HUE_SEGMENTS = 18;
    public static final float HUE_GAP = 1.0F;        // 2 @2x
    public static final float SWATCH_W = 9.0F, SWATCH_H = 8.0F;
    public static final float CHECKBOX = 7.0F;       // 14 @2x
    public static final float COUNT_PILL = 8.0F;

    // Floating
    public static final float SEARCH_W = 228.0F, SEARCH_H = 22.0F; // 456x44 @2x
    public static final float SEARCH_BOTTOM_GAP = 18.0F;           // 36 @2x
    public static final float MODAL_W = 190.0F;                    // 380 @2x
    public static final float MODAL_ROW_H = 15.0F;                 // 30 @2x
    public static final float TOOLTIP_MAX_W = 105.0F;
}

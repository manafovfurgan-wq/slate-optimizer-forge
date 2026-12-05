package com.slate.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.awt.Color;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public abstract class Setting {
    public final String id;
    public final String name;
    public final String description;

    protected Setting(String id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    public abstract void reset();
    public abstract JsonElement toJson();
    public abstract void fromJson(JsonElement el);

    public static class BoolSetting extends Setting {
        private boolean value;
        public final boolean defaultValue;

        public BoolSetting(String id, String name, String description, boolean defaultValue) {
            super(id, name, description);
            this.value = defaultValue;
            this.defaultValue = defaultValue;
        }

        public boolean get() { return value; }
        public void set(boolean v) { this.value = v; }
        public void toggle() { this.value = !this.value; }

        @Override public void reset() { this.value = defaultValue; }
        @Override public JsonElement toJson() { return new JsonPrimitive(value); }
        @Override public void fromJson(JsonElement el) {
            if (el != null && el.isJsonPrimitive()) this.value = el.getAsBoolean();
        }
    }

    public static class NumberSetting extends Setting {
        public final double min, max, step, defaultValue;
        public final String suffix;
        private double value;

        public NumberSetting(String id, String name, String description, double min, double max, double defaultValue, double step, String suffix) {
            super(id, name, description);
            this.min = min;
            this.max = max;
            this.step = Math.max(0.001D, step);
            this.defaultValue = defaultValue;
            this.suffix = (suffix == null) ? "" : suffix;
            set(defaultValue);
        }

        public double get() { return value; }
        public float getFloat() { return (float) value; }
        public int getInt() { return (int) Math.round(value); }

        public void set(double v) {
            double clamped = Math.max(min, Math.min(max, v));
            double snapped = Math.round((clamped - min) / step) * step + min;
            this.value = Math.max(min, Math.min(max, snapped));
        }

        public String formatValue() {
            if (step >= 1.0D) return getInt() + suffix;
            if (step >= 0.1D) return String.format("%.1f%s", value, suffix);
            return String.format("%.2f%s", value, suffix);
        }

        @Override public void reset() { set(defaultValue); }
        @Override public JsonElement toJson() { return new JsonPrimitive(value); }
        @Override public void fromJson(JsonElement el) {
            if (el != null && el.isJsonPrimitive()) set(el.getAsDouble());
        }
    }

    public static class ModeSetting extends Setting {
        public final List<String> modes;
        public final int defaultIndex;
        private int index;

        public ModeSetting(String id, String name, String description, int defaultIndex, String... modes) {
            super(id, name, description);
            this.modes = Collections.unmodifiableList(Arrays.asList(modes));
            this.defaultIndex = Math.max(0, Math.min(this.modes.size() - 1, defaultIndex));
            this.index = this.defaultIndex;
        }

        public int getIndex() { return index; }
        public String getMode() { return modes.get(index); }

        public void setIndex(int idx) {
            if (modes.isEmpty()) return;
            this.index = ((idx % modes.size()) + modes.size()) % modes.size();
        }

        public void cycle() { setIndex(index + 1); }

        @Override public void reset() { this.index = defaultIndex; }
        @Override public JsonElement toJson() { return new JsonPrimitive(index); }
        @Override public void fromJson(JsonElement el) {
            if (el != null && el.isJsonPrimitive()) setIndex(el.getAsInt());
        }
    }

    public static class ColorSetting extends Setting {
        public final int defaultRgb, defaultOpacity;
        public final boolean defaultChroma;
        private int rgb;
        private int opacity; // 0-100
        private boolean chroma;

        public ColorSetting(String id, String name, String description, int defaultRgb, int defaultOpacity, boolean defaultChroma) {
            super(id, name, description);
            this.defaultRgb = defaultRgb & 0xFFFFFF;
            this.defaultOpacity = Math.max(0, Math.min(100, defaultOpacity));
            this.defaultChroma = defaultChroma;
            reset();
        }

        public int getRgb() { return rgb; }
        public void setRgb(int rgb) { this.rgb = rgb & 0xFFFFFF; }
        public int getOpacity() { return opacity; }
        public void setOpacity(int opacity) { this.opacity = Math.max(0, Math.min(100, opacity)); }
        public boolean isChroma() { return chroma; }
        public void setChroma(boolean chroma) { this.chroma = chroma; }

        public int resolveRgb(float phaseOffset) {
            if (!chroma) return rgb;
            float hue = (((System.currentTimeMillis() % 4000L) / 4000.0F) + phaseOffset) % 1.0F;
            return Color.HSBtoRGB(hue, 0.72F, 0.96F) & 0xFFFFFF;
        }

        public int resolveArgb(float phaseOffset) {
            int a = Math.round((opacity / 100.0F) * 255.0F);
            return ((a & 0xFF) << 24) | resolveRgb(phaseOffset);
        }

        @Override
        public void reset() {
            this.rgb = defaultRgb;
            this.opacity = defaultOpacity;
            this.chroma = defaultChroma;
        }

        @Override
        public JsonElement toJson() {
            JsonObject o = new JsonObject();
            o.addProperty("rgb", rgb);
            o.addProperty("opacity", opacity);
            o.addProperty("chroma", chroma);
            return o;
        }

        @Override
        public void fromJson(JsonElement el) {
            if (el == null || !el.isJsonObject()) return;
            JsonObject o = el.getAsJsonObject();
            if (o.has("rgb")) setRgb(o.get("rgb").getAsInt());
            if (o.has("opacity")) setOpacity(o.get("opacity").getAsInt());
            if (o.has("chroma")) setChroma(o.get("chroma").getAsBoolean());
        }
    }

    public static class KeybindSetting extends Setting {
        public final int defaultKeyCode;
        private int keyCode;

        public KeybindSetting(String id, String name, String description, int defaultKeyCode) {
            super(id, name, description);
            this.defaultKeyCode = defaultKeyCode;
            this.keyCode = defaultKeyCode;
        }

        public int getKeyCode() { return keyCode; }
        public void setKeyCode(int code) { this.keyCode = code; }

        @Override public void reset() { this.keyCode = defaultKeyCode; }
        @Override public JsonElement toJson() { return new JsonPrimitive(keyCode); }
        @Override public void fromJson(JsonElement el) {
            if (el != null && el.isJsonPrimitive()) this.keyCode = el.getAsInt();
        }
    }

    public static class TextSetting extends Setting {
        public final String defaultValue;
        public final int maxLength;
        private String value;

        public TextSetting(String id, String name, String description, String defaultValue, int maxLength) {
            super(id, name, description);
            this.defaultValue = (defaultValue == null) ? "" : defaultValue;
            this.maxLength = Math.max(1, maxLength);
            this.value = this.defaultValue;
        }

        public String get() { return value; }

        // Allows clearing all the way to "" cleanly (fixes v1 Local Nicker bug)
        public void set(String v) {
            if (v == null) {
                this.value = "";
            } else {
                this.value = (v.length() > maxLength) ? v.substring(0, maxLength) : v;
            }
        }

        @Override public void reset() { this.value = defaultValue; }
        @Override public JsonElement toJson() { return new JsonPrimitive(value); }
        @Override public void fromJson(JsonElement el) {
            if (el != null && el.isJsonPrimitive()) set(el.getAsString());
        }
    }

    public static class ChecklistSetting extends Setting {
        private final Set<String> selectedIds = new LinkedHashSet<String>();
        private final Set<String> defaultIds = new LinkedHashSet<String>();

        public ChecklistSetting(String id, String name, String description, String... defaults) {
            super(id, name, description);
            if (defaults != null) {
                for (String s : defaults) {
                    defaultIds.add(s);
                    selectedIds.add(s);
                }
            }
        }

        public boolean isSelected(String itemId) { return selectedIds.contains(itemId); }
        public void setSelected(String itemId, boolean state) {
            if (state) selectedIds.add(itemId);
            else selectedIds.remove(itemId);
        }
        public void toggle(String itemId) { setSelected(itemId, !isSelected(itemId)); }
        public void clear() { selectedIds.clear(); }
        public Set<String> getSelected() { return Collections.unmodifiableSet(selectedIds); }

        @Override
        public void reset() {
            selectedIds.clear();
            selectedIds.addAll(defaultIds);
        }

        @Override
        public JsonElement toJson() {
            JsonArray arr = new JsonArray();
            for (String s : selectedIds) arr.add(new JsonPrimitive(s));
            return arr;
        }

        @Override
        public void fromJson(JsonElement el) {
            if (el == null || !el.isJsonArray()) return;
            selectedIds.clear();
            for (JsonElement e : el.getAsJsonArray()) {
                if (e.isJsonPrimitive()) selectedIds.add(e.getAsString());
            }
        }
    }
}

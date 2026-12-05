package com.slate.core;

public enum Category {
    COMBAT("Combat"),
    MOVEMENT("Movement"),
    ESP("ESP"),
    VISUALS("Visuals"),
    ANIMATIONS("Animations"),
    UTILITY("Utility"),
    HUD("HUD");

    public final String displayName;

    Category(String displayName) {
        this.displayName = displayName;
    }
}

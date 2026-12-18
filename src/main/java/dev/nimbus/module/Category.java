package dev.nimbus.module;

public enum Category {
    BASE("Base Finder","Base"),
    RENDER("Render","Render"),
    PLAYER("Player","Player"),
    CAMERA("Camera & Utilities","Camera"),
    SETTINGS("Settings","Settings");

    public final String label, shortLabel;
    Category(String label,String shortLabel) {
        this.label=label; this.shortLabel=shortLabel;
    }
}

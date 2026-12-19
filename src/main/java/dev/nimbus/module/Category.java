package dev.nimbus.module;

public enum Category {
    BASE("Base Finder","Base"),
    RENDER("Render","Render"),
    PLAYER("Player","Player"),
    COMBAT("Combat","Combat"),
    CAMERA("Exploits","Exploits"),
    SETTINGS("Settings","Settings");

    public final String label, shortLabel;
    Category(String label,String shortLabel) {
        this.label=label; this.shortLabel=shortLabel;
    }
}

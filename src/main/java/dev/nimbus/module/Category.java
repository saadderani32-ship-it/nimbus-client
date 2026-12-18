package dev.nimbus.module;

public enum Category {
    RENDER("Finders"),
    CLIENT("Client"),
    SETTINGS("Settings");

    public final String label;

    Category(String label) {
        this.label = label;
    }
}


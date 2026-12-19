package dev.nimbus.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Small 2D drawing helpers: rounded rectangles, horizontal gradients and faded text. */
public final class Draw {
    public static final int BG = 0x1C1C1E;
    public static final int SIDEBAR = 0x171718;
    public static final int ROW = 0x2C2C2E;
    public static final int ROW_HOVER = 0x3A3A3C;
    public static final int TEXT = 0xF5F5F7;
    public static final int SUB = 0xAEAEB2;
    public static final int OFF = 0x48484A;
    public static final int PANEL = 0x242426;
    public static final int OUTLINE = 0x3A3A3C;
    public static final int SURFACE = 0x2C2C2E;

    /** Global alpha multiplier used for the open animation. */
    public static float fade = 1f;

    private Draw() {
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    public static int col(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * fade * 255f)));
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    public static int lerp(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    public static void rect(GuiGraphics g, int x, int y, int w, int h, int rgb, float alpha) {
        g.fill(x, y, x + w, y + h, col(rgb, alpha));
    }

    public static void round(GuiGraphics g, int x, int y, int w, int h, int r, int rgb, float alpha) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        int c = col(rgb, alpha);
        if (r <= 0) {
            g.fill(x, y, x + w, y + h, c);
            return;
        }
        g.fill(x, y + r, x + w, y + h - r, c);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, c);
            g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, c);
        }
    }

    public static void gradH(GuiGraphics g, int x, int y, int w, int h, int rgbA, int rgbB, float alpha) {
        int step = 2;
        for (int i = 0; i < w; i += step) {
            int c = col(lerp(rgbA, rgbB, i / (float) Math.max(1, w - 1)), alpha);
            g.fill(x + i, y, x + Math.min(w, i + step), y + h, c);
        }
    }

    public static void text(GuiGraphics g, String s, int x, int y, int rgb, float alpha) {
        int c = col(rgb, alpha);
        if ((c >>> 24) < 8) {
            return;
        }
        g.drawString(font(), s, x, y, c, false);
    }

    public static void bold(GuiGraphics g, String s, int x, int y, int rgb, float alpha) {
        int c = col(rgb, alpha);
        if ((c >>> 24) < 8) {
            return;
        }
        g.drawString(font(), Component.literal(s).withStyle(ChatFormatting.BOLD), x, y, c, false);
    }

    public static int width(String s) {
        return font().width(s);
    }

    public static String clip(String s, int maxWidth) {
        if (maxWidth < width("..")) return "";
        return width(s) <= maxWidth ? s : font().plainSubstrByWidth(s, maxWidth - width("..")) + "..";
    }
}


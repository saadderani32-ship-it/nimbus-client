package dev.nimbus.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Nimbus loading screen.
 * Draws over the loading overlay. Uses tolerant handler signatures so it still applies
 * across minor 1.21.x mapping/signature differences.
 */
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {
    private static final int BG = 0xFF2B1245;        // purple background
    private static final int TEXT = 0xFFEEDDFF;      // light lavender
    private static final int MUTED = 0xFFC9A6FF;     // accent

    @Unique
    private GuiGraphics nimbus$graphics;

    // Capture the GuiGraphics argument (trailing args intentionally omitted for compatibility).
    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void nimbus$capture(GuiGraphics g, CallbackInfo ci) {
        this.nimbus$graphics = g;
    }

    @Inject(method = "render", at = @At("RETURN"), require = 0)
    private void nimbus$render(CallbackInfo ci) {
        GuiGraphics g = this.nimbus$graphics;
        this.nimbus$graphics = null;
        if (g == null) return;
        try {
            nimbus$draw(g);
        } catch (Throwable t) {
            // Never break vanilla loading.
            System.out.println("[Nimbus] Loading screen draw failed: " + t);
        }
    }

    @Unique
    private void nimbus$draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth();
        int h = g.guiHeight();

        // Full purple background.
        g.fill(0, 0, w, h, BG);

        // "NIMBUS" at top.
        String title = "NIMBUS";
        float titleScale = 2.8F;
        int titleW = mc.font.width(title);
        int titleX = Math.round((w - titleW * titleScale) / 2.0F);
        int titleY = Math.max(20, h / 7);
        g.pose().pushMatrix();
        g.pose().translate(titleX, titleY);
        g.pose().scale(titleScale, titleScale);
        g.drawString(mc.font, title, 0, 0, TEXT, false);
        g.pose().popMatrix();

        // Spinning wheel in center.
        int cx = w / 2;
        int cy = h / 2 + 10;
        drawSpinner(g, cx, cy, 22, 12);

        // Status text.
        String status = "Loading into Minecraft...";
        int statusW = mc.font.width(status);
        int statusY = cy + 42;
        g.drawString(mc.font, status, (w - statusW) / 2, statusY, MUTED, false);

        // Small hint at bottom.
        String sub = "Nimbus Client";
        int subW = mc.font.width(sub);
        g.drawString(mc.font, sub, (w - subW) / 2, h - 24, 0x99D7C2EA, false);
    }

    @Unique
    private static void drawSpinner(GuiGraphics g, int cx, int cy, int radius, int segments) {
        long now = System.currentTimeMillis();
        double baseAngle = (now % 900L) / 900.0 * Math.PI * 2.0;
        int dotSize = 3;
        for (int i = 0; i < segments; i++) {
            double a = baseAngle - (i * (Math.PI * 2.0 / segments));
            int x = cx + (int) Math.round(Math.cos(a) * radius) - dotSize / 2;
            int y = cy + (int) Math.round(Math.sin(a) * radius) - dotSize / 2;

            float t = 1.0F - (i / (float) segments);
            int alpha = (int) Mth.clamp(45 + 210 * t, 45, 255);
            int rgb = (i < 3) ? 0xEEDDFF : 0xFFFFFF;
            int color = (alpha << 24) | rgb;

            g.fill(x, y, x + dotSize, y + dotSize, color);
            if (i < 4) {
                g.fill(x - 1, y, x + dotSize + 1, y + dotSize, color);
                g.fill(x, y - 1, x + dotSize, y + dotSize + 1, color);
            }
        }
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xAAEEDDFF);
    }
}

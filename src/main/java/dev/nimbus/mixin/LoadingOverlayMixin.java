package dev.nimbus.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Nimbus loading screen: purple background and "NIMBUS" branding.
 * Drawn at RETURN of render() so it always shows.
 */
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {
    private static final int BG = 0x2B1245;      // purple
    private static final int ACCENT = 0xEEDDFF;  // light lavender
    private static final int GLYPH = 0xC9A6FF;
    private static final String[] GLYPHS = {
        "nimbus client", "loading", "enchanting", "magic", "nimbus"
    };

    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "render", at = @At("RETURN"), require = 0)
    private void nimbus$render(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        int w = this.minecraft.getWindow().getGuiScaledWidth();
        int h = this.minecraft.getWindow().getGuiScaledHeight();
        long now = System.currentTimeMillis();
        int alpha = 255;

        // Full purple background (covers vanilla white/logo completely).
        g.fill(0, 0, w, h, (alpha << 24) | BG);

        int logoY = (h - 60) / 2;

        // Rotating/cycling enchantment-glyph line.
        String phrase = GLYPHS[(int) ((now / 700L) % GLYPHS.length)];
        Component glyph = Component.literal(phrase).withStyle(Style.EMPTY.withFont(Identifier.fromNamespaceAndPath("minecraft", "alt")));
        int glyphW = this.minecraft.font.width(glyph);
        int glyphColor = (0xC0 << 24) | GLYPH;
        int glyphY = logoY - 8;
        g.pose().pushPose();
        boolean rotated = ((now / 1400L) % 2L) == 1L;
        if (rotated) {
            float cx = w / 2.0F;
            float cy = glyphY + 4.0F;
            g.pose().translate(cx, cy, 0.0F);
            g.pose().mulPose(new org.joml.Quaternionf().rotationZ((float) Math.toRadians(90.0F)));
            g.pose().translate(-cx, -cy, 0.0F);
        }
        g.drawString(this.minecraft.font, glyph, (w - glyphW) / 2, glyphY, glyphColor, false);
        g.pose().popPose();

        // NIMBUS title
        String text = "NIMBUS";
        float scale = 3.0F;
        int textW = this.minecraft.font.width(text);
        int x = Math.round((w - textW * scale) / 2.0F);
        int y = Math.round(logoY + (60 - this.minecraft.font.lineHeight * scale) / 2.0F) + 8;
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(this.minecraft.font, text, 0, 0, (alpha << 24) | ACCENT, false);
        g.pose().popPose();

        // Simple progress bar (visual).
        int barW = Math.min(w - 40, 240);
        int barX = (w - barW) / 2;
        int barY = Math.min((int) (h * 0.8325F), h - 20);
        int barH = 5;
        long cycle = 2200L;
        float p = ((now % cycle) / (float) cycle);
        int fillW = Math.max(20, Math.round(barW * (0.15f + 0.85f * p)));
        g.fill(barX - 1, barY - 1, barX + barW + 1, barY + barH + 1, (0x55 << 24) | 0x000000);
        g.fill(barX, barY, barX + barW, barY + barH, (0x40 << 24) | 0xFFFFFF);
        g.fill(barX, barY, barX + Math.min(barW, fillW), barY + barH, (alpha << 24) | ACCENT);
    }
}

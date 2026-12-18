package dev.nimbus.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Nimbus loading screen: purple background and "NIMBUS" branding.
 * Keeps vanilla progress bar / fade behavior.
 */
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {
    private static final int NIMBUS_BG_RGB = 0x2B1245; // purple
    private static final String[] GLYPHS = {
        "nimbus client", "loading world", "minecraft", "enchant", "magic", "nimbus"
    };

    @Shadow @Final private Minecraft minecraft;
    @Shadow private long fadeOutStart;
    @Shadow @Final private boolean fadeIn;

    // Make the full-screen background purple (preserves vanilla alpha/fade).
    @Redirect(
        method = "render",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"),
        require = 0
    )
    private void nimbus$purpleBackground(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        int w = this.minecraft.getWindow().getGuiScaledWidth();
        int h = this.minecraft.getWindow().getGuiScaledHeight();
        boolean fullScreen = x1 <= 0 && y1 <= 0 && x2 >= w && y2 >= h;
        if (fullScreen) {
            int a = (color >>> 24) & 0xFF;
            color = (a << 24) | NIMBUS_BG_RGB;
        }
        g.fill(x1, y1, x2, y2, color);
    }

    // Draw "NIMBUS" over the logo area after vanilla render.
    @Inject(method = "render", at = @At("RETURN"), require = 0)
    private void nimbus$drawNimbusText(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        int w = this.minecraft.getWindow().getGuiScaledWidth();
        int h = this.minecraft.getWindow().getGuiScaledHeight();
        long now = System.currentTimeMillis();

        int alpha;
        if (this.fadeOutStart > -1L) {
            float fadeOut = (float) (now - this.fadeOutStart) / 1000.0F;
            alpha = Mth.ceil((1.0F - Mth.clamp(fadeOut - 1.0F, 0.0F, 1.0F)) * 255.0F);
        } else {
            alpha = 255;
        }
        if (alpha <= 4) return;

        // Cover the Mojang logo with purple.
        int logoY = (h - 60) / 2;
        int coverColor = (alpha << 24) | NIMBUS_BG_RGB;
        g.fill(w / 2 - 140, logoY - 20, w / 2 + 140, logoY + 90, coverColor);

        // Enchanting-table-style glyph line that cycles and rotates 90 degrees.
        String phrase = GLYPHS[(int) ((now / 700L) % GLYPHS.length)];
        Component glyph = Component.literal(phrase).withStyle(Style.EMPTY.withFont(Identifier.withDefaultNamespace("alt")));
        int glyphW = this.minecraft.font.width(glyph);
        int glyphColor = (Math.min(alpha, 180) << 24) | 0xC9A6FF;
        int glyphY = logoY - 6;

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

        // Main NIMBUS title.
        String text = "NIMBUS";
        float scale = 3.0F;
        int textW = this.minecraft.font.width(text);
        int x = Math.round((w - textW * scale) / 2.0F);
        int y = Math.round(logoY + (60 - this.minecraft.font.lineHeight * scale) / 2.0F) + 8;
        int textColor = (alpha << 24) | 0xEEDDFF;

        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(this.minecraft.font, text, 0, 0, textColor, false);
        g.pose().popPose();
    }
}

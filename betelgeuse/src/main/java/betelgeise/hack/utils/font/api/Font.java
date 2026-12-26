package betelgeise.hack.utils.font.api;

import betelgeise.hack.utils.RenderUtil;
import betelgeise.hack.utils.font.api.msdf.MsdfFont;
import betelgeise.hack.utils.font.api.msdf.MsdfGlyph;
import java.awt.Color;
import net.minecraft.client.gui.GuiGraphics;

public class Font {
    public static final float DEFAULT_GLOW_STRENGTH = 2.0f;

    private MsdfFont font;
    private float size;

    public Font(MsdfFont font) {
        this.font = font;
    }

    private Font(MsdfFont font, float size) {
        this(font);
        this.size = size;
    }

    public Font withSize(float size) {
        return new Font(this.font, size / 2.f);
    }

    public void drawString(GuiGraphics guiGraphics, float spacing, String text, float x, float y, int color) {
        RenderUtil.Font.drawString(guiGraphics, font, size, spacing, text, x, y, color);
    }

    public void drawString(GuiGraphics guiGraphics, String text, float x, float y, int color) {
        RenderUtil.Font.drawString(guiGraphics, font, size, 0, text, x, y, color);
    }

    public void drawStringWithDefaultRender(GuiGraphics guiGraphics, float spacing, String text, float x, float y, int color) {
        RenderUtil.Font.drawStringWithDefaultRender(guiGraphics, font, size, spacing, text, x, y, color);
    }

    public void drawStringWithDefaultRender(GuiGraphics guiGraphics, String text, float x, float y, int color) {
        RenderUtil.Font.drawStringWithDefaultRender(guiGraphics, font, size, 0, text, x, y, color);
    }

    public void drawString(GuiGraphics guiGraphics, String text, float x, float y, int color, float size) {
        RenderUtil.Font.drawString(guiGraphics, font, size, 0, text, x, y, color);
    }

    public void drawString(GuiGraphics guiGraphics, float spacing, String text, float x, float y, int color, float size) {
        RenderUtil.Font.drawString(guiGraphics, font, size, spacing, text, x, y, color);
    }

    public void drawStringWithDefaultRender(GuiGraphics guiGraphics, String text, float x, float y, int color, float size) {
        RenderUtil.Font.drawStringWithDefaultRender(guiGraphics, font, size, 0, text, x, y, color);
    }

    public void drawStringWithDefaultRender(GuiGraphics guiGraphics, float spacing, String text, float x, float y, int color, float size) {
        RenderUtil.Font.drawStringWithDefaultRender(guiGraphics, font, size, spacing, text, x, y, color);
    }

    public void drawGlowOnly(GuiGraphics guiGraphics, float spacing, String text, float x, float y, int glowColor, int glowRadius, float glowStrength, float size) {
        font.drawGlow(guiGraphics, text, size, spacing, x, y, glowColor, glowRadius, glowStrength);
    }

    public void drawGlowOnly(GuiGraphics guiGraphics, String text, float x, float y, int glowColor, int glowRadius, float glowStrength) {
        font.drawGlow(guiGraphics, text, this.size, 0, x, y, glowColor, glowRadius, glowStrength);
    }

    public void drawGlowString(GuiGraphics guiGraphics, String text, float x, float y, int color, int glowColor, int glowRadius) {
        font.drawGlow(guiGraphics, text, this.size, 0, x, y, glowColor, glowRadius, DEFAULT_GLOW_STRENGTH);
        RenderUtil.Font.drawString(guiGraphics, font, this.size, 0, text, x, y, color);
    }

    public void drawGlowString(GuiGraphics guiGraphics, float spacing, String text, float x, float y, int color, int glowColor, int glowRadius) {
        font.drawGlow(guiGraphics, text, this.size, spacing, x, y, glowColor, glowRadius, DEFAULT_GLOW_STRENGTH);
        RenderUtil.Font.drawString(guiGraphics, font, this.size, spacing, text, x, y, color);
    }

    public void drawGlowString(GuiGraphics guiGraphics, String text, float x, float y, int color, int glowColor, int glowRadius, float size) {
        font.drawGlow(guiGraphics, text, size, 0, x, y, glowColor, glowRadius, DEFAULT_GLOW_STRENGTH);
        RenderUtil.Font.drawString(guiGraphics, font, size, 0, text, x, y, color);
    }

    public void drawGlowString(GuiGraphics guiGraphics, float spacing, String text, float x, float y, int color, int glowColor, int glowRadius, float size) {
        font.drawGlow(guiGraphics, text, size, spacing, x, y, glowColor, glowRadius, DEFAULT_GLOW_STRENGTH);
        RenderUtil.Font.drawString(guiGraphics, font, size, spacing, text, x, y, color);
    }

    public void drawGlowStringWithDefaultRender(GuiGraphics guiGraphics, String text, float x, float y, int color, int glowColor, int glowRadius) {
        font.drawGlow(guiGraphics, text, this.size, 0, x, y, glowColor, glowRadius, DEFAULT_GLOW_STRENGTH);
        RenderUtil.Font.drawStringWithDefaultRender(guiGraphics, font, this.size, 0, text, x, y, color);
    }

    public void drawGlowStringWithDefaultRender(GuiGraphics guiGraphics, float spacing, String text, float x, float y, int color, int glowColor, int glowRadius) {
        font.drawGlow(guiGraphics, text, this.size, spacing, x, y, glowColor, glowRadius, DEFAULT_GLOW_STRENGTH);
        RenderUtil.Font.drawStringWithDefaultRender(guiGraphics, font, this.size, spacing, text, x, y, color);
    }

    public void drawGlowStringWithDefaultRender(GuiGraphics guiGraphics, String text, float x, float y, int color, int glowColor, int glowRadius, float size) {
        font.drawGlow(guiGraphics, text, size, 0, x, y, glowColor, glowRadius, DEFAULT_GLOW_STRENGTH);
        RenderUtil.Font.drawStringWithDefaultRender(guiGraphics, font, size, 0, text, x, y, color);
    }

    public void drawGlowStringWithDefaultRender(GuiGraphics guiGraphics, float spacing, String text, float x, float y, int color, int glowColor, int glowRadius, float size) {
        font.drawGlow(guiGraphics, text, size, spacing, x, y, glowColor, glowRadius, DEFAULT_GLOW_STRENGTH);
        RenderUtil.Font.drawStringWithDefaultRender(guiGraphics, font, size, spacing, text, x, y, color);
    }
    
    public void drawGradientString(GuiGraphics guiGraphics, String text, float x, float y, float size, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        MsdfGlyph.gradient = new Color[]{bottomLeft, topLeft, bottomRight, topRight};
        try {
            RenderUtil.Font.drawString(guiGraphics, font, size, 0, text, x, y, -1);
        } finally {
            MsdfGlyph.gradient = null;
        }
    }

    public void draw(GuiGraphics guiGraphics, String text, float x, float y, float size, int color) {
        drawString(guiGraphics, text, x, y, color, size);
    }

    public float getStringWidth(String text) {
        return font.getWidth(text, this.size);
    }

    public float getStringWidth(String text, float size) {
        return font.getWidth(text, size);
    }

    public MsdfFont getFont() {
        return font;
    }
}
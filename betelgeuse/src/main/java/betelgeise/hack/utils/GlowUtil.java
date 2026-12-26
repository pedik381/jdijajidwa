package betelgeise.hack.utils;

import com.jhlabs.image.GaussianFilter;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.CoreShaders;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Objects;

public class GlowUtil implements IMinecraft {
    private static final HashMap<Integer, ResourceLocation> shadowCache = new HashMap<>();
    private static int textureCounter = 0;

    private static float outlineMargin(int glowRadius, float thickness) {
        return fillMargin(glowRadius) + thickness / 2f;
    }

    private static float fillMargin(int glowRadius) {
        return glowRadius * 2.5f + 1.0f;
    }

    private static ResourceLocation getOrCreateTexture(int identifier, int glowRadius, float width, float height) {
        if (shadowCache.containsKey(identifier)) return shadowCache.get(identifier);
        if (width <= 0.0F) width = 1.0F;
        if (height <= 0.0F) height = 1.0F;
        int w = (int) width;
        int h = (int) height;
        BufferedImage original = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics g = original.getGraphics();
        g.setColor(Color.white);
        g.fillRect(glowRadius, glowRadius, w - glowRadius * 2, h - glowRadius * 2);
        g.dispose();
        GaussianFilter op = new GaussianFilter(glowRadius);
        BufferedImage blurred = op.filter(original, null);
        NativeImage ni = new NativeImage(NativeImage.Format.RGBA, w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = blurred.getRGB(x, y);
                int a = (argb >> 24) & 0xFF;
                int r = (argb >> 16) & 0xFF;
                int g2 = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                ni.setPixel(x, y, (a << 24) | (b << 16) | (g2 << 8) | r);
            }
        }
        DynamicTexture dynTex = new DynamicTexture(ni);
        ResourceLocation loc = ResourceLocation.fromNamespaceAndPath("hack", "glow/shadow_" + textureCounter++);
        mc.getTextureManager().register(loc, dynTex);
        shadowCache.put(identifier, loc);
        return loc;
    }

    private static ResourceLocation getOrCreateRoundedTexture(int identifier, int glowRadius, float cornerRadius, float margin, int texW, int texH, float rectW, float rectH) {
        if (shadowCache.containsKey(identifier)) return shadowCache.get(identifier);
        if (texW <= 0) texW = 1;
        if (texH <= 0) texH = 1;
        float cr = Math.max(0f, Math.min(cornerRadius, Math.min(rectW / 2f, rectH / 2f)));
        BufferedImage original = new BufferedImage(texW, texH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = original.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Color.white);
        g.fill(new RoundRectangle2D.Float(margin, margin, rectW, rectH, cr * 2f, cr * 2f));
        g.dispose();
        GaussianFilter op = new GaussianFilter(glowRadius);
        BufferedImage blurred = op.filter(original, null);
        NativeImage ni = new NativeImage(NativeImage.Format.RGBA, texW, texH, false);
        for (int y = 0; y < texH; y++) {
            for (int x = 0; x < texW; x++) {
                int argb = blurred.getRGB(x, y);
                int a = (argb >> 24) & 0xFF;
                int r = (argb >> 16) & 0xFF;
                int g2 = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                ni.setPixel(x, y, (a << 24) | (b << 16) | (g2 << 8) | r);
            }
        }
        DynamicTexture dynTex = new DynamicTexture(ni);
        ResourceLocation loc = ResourceLocation.fromNamespaceAndPath("hack", "glow/round_" + textureCounter++);
        mc.getTextureManager().register(loc, dynTex);
        shadowCache.put(identifier, loc);
        return loc;
    }

    private static ResourceLocation getOrCreateOutlineGlowTexture(int identifier, int texW, int texH, float rectX, float rectY, float rectW, float rectH, int glowRadius, float thickness, float cornerRadius) {
        if (shadowCache.containsKey(identifier)) return shadowCache.get(identifier);
        if (texW <= 0) texW = 1;
        if (texH <= 0) texH = 1;
        float cr = Math.max(0f, Math.min(cornerRadius, Math.min(rectW / 2f, rectH / 2f)));

        BufferedImage original = new BufferedImage(texW, texH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = original.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Color.white);
        g.setStroke(new BasicStroke(thickness, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new RoundRectangle2D.Float(rectX, rectY, rectW, rectH, cr * 2f, cr * 2f));
        g.dispose();

        GaussianFilter op = new GaussianFilter(glowRadius);
        BufferedImage blurred = op.filter(original, null);

        NativeImage ni = new NativeImage(NativeImage.Format.RGBA, texW, texH, false);
        for (int y = 0; y < texH; y++) {
            for (int x = 0; x < texW; x++) {
                int argb = blurred.getRGB(x, y);
                int a = (argb >> 24) & 0xFF;
                ni.setPixel(x, y, (a << 24) | 0x00FFFFFF);
            }
        }
        DynamicTexture dynTex = new DynamicTexture(ni);
        ResourceLocation loc = ResourceLocation.fromNamespaceAndPath("hack", "glow/outline_" + textureCounter++);
        mc.getTextureManager().register(loc, dynTex);
        shadowCache.put(identifier, loc);
        return loc;
    }

    private static void setupRender(GuiGraphics gg, ResourceLocation loc) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShaderTexture(0, mc.getTextureManager().getTexture(loc).getId());
        RenderSystem.setShader(CoreShaders.POSITION_TEX_COLOR);
    }

    private static void teardownRender() {
        RenderSystem.setShaderTexture(0, 0);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void drawQuad(GuiGraphics gg, float fx, float fy, float fw, float fh, int c1, int c2, int c3, int c4) {
        gg.pose().pushPose();
        Matrix4f m = gg.pose().last().pose();
        BufferBuilder b = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        b.addVertex(m, fx, fy, 0).setUv(0, 0).setColor(c1);
        b.addVertex(m, fx, fy + fh, 0).setUv(0, 1).setColor(c2);
        b.addVertex(m, fx + fw, fy + fh, 0).setUv(1, 1).setColor(c4);
        b.addVertex(m, fx + fw, fy, 0).setUv(1, 0).setColor(c3);
        BufferUploader.drawWithShader(b.buildOrThrow());
        gg.pose().popPose();
    }

    private static void drawHorizontalQuad(GuiGraphics gg, float fx, float fy, float fw, float fh, int cl, int cr) {
        gg.pose().pushPose();
        Matrix4f m = gg.pose().last().pose();
        BufferBuilder b = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        b.addVertex(m, fx, fy, 0).setUv(0, 0).setColor(cl);
        b.addVertex(m, fx, fy + fh, 0).setUv(0, 1).setColor(cl);
        b.addVertex(m, fx + fw, fy + fh, 0).setUv(1, 1).setColor(cr);
        b.addVertex(m, fx + fw, fy, 0).setUv(1, 0).setColor(cr);
        BufferUploader.drawWithShader(b.buildOrThrow());
        gg.pose().popPose();
    }

    public static void drawGlow(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, int color) {
        width += (glowRadius * 2);
        height += (glowRadius * 2);
        x -= glowRadius;
        y -= glowRadius;
        int id = String.valueOf((int) width * (int) height + (int) width + (1000000 * glowRadius)).hashCode();
        ResourceLocation loc = getOrCreateTexture(id, glowRadius, width, height);
        setupRender(gg, loc);
        drawQuad(gg, Math.round(x), Math.round(y), width, height, color, color, color, color);
        teardownRender();
    }

    public static void drawGlowHorizontal(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, Color color1, Color color2) {
        width += (glowRadius * 2);
        height += (glowRadius * 2);
        x -= glowRadius;
        y -= glowRadius;
        int id = Objects.hash((int) width, (int) height, glowRadius);
        ResourceLocation loc = getOrCreateTexture(id, glowRadius, width, height);
        setupRender(gg, loc);
        drawHorizontalQuad(gg, Math.round(x), Math.round(y), width, height, color1.getRGB(), color2.getRGB());
        teardownRender();
    }

    public static void drawGlowNew(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        width += (glowRadius * 2);
        height += (glowRadius * 2);
        x -= glowRadius;
        y -= glowRadius;
        int id = Objects.hash((int) width, (int) height, glowRadius);
        ResourceLocation loc = getOrCreateTexture(id, glowRadius, width, height);
        setupRender(gg, loc);
        drawQuad(gg, Math.round(x), Math.round(y), width, height, topLeft.getRGB(), bottomLeft.getRGB(), topRight.getRGB(), bottomRight.getRGB());
        teardownRender();
    }

    public static void drawGlowGradient(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, int color1, int color2, int color3, int color4) {
        width += (glowRadius * 2);
        height += (glowRadius * 2);
        x -= glowRadius;
        y -= glowRadius;
        int id = String.valueOf((int) width * (int) height + (int) width + glowRadius).hashCode();
        ResourceLocation loc = getOrCreateTexture(id, glowRadius, width, height);
        setupRender(gg, loc);
        drawQuad(gg, Math.round(x), Math.round(y), width, height, color1, color2, color3, color4);
        teardownRender();
    }

    public static void drawGlowGradient2(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        drawGlowGradient(gg, x, y, width, height, glowRadius, topLeft.getRGB(), bottomLeft.getRGB(), topRight.getRGB(), bottomRight.getRGB());
    }

    public static void drawGlowAnimated8Color(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float speed, Color c1, Color c2, Color c3, Color c4, Color c5, Color c6, Color c7, Color c8) {
        Color[] colors = new Color[]{c1, c2, c3, c4, c5, c6, c7, c8};
        float angleOffset = (System.currentTimeMillis() % (long) (360000 / speed)) * 0.001f * speed;
        drawGlowGradient(gg, x, y, width, height, glowRadius,
                getInterpolated8Color(colors, -0.785398f + angleOffset),
                getInterpolated8Color(colors, -2.356194f + angleOffset),
                getInterpolated8Color(colors, 0.785398f + angleOffset),
                getInterpolated8Color(colors, 2.356194f + angleOffset));
    }

    private static int waveMix(int c1, int c2, float f) {
        int a = (int) (((c1 >> 24) & 0xFF) + (((c2 >> 24) & 0xFF) - ((c1 >> 24) & 0xFF)) * f);
        int r = (int) (((c1 >> 16) & 0xFF) + (((c2 >> 16) & 0xFF) - ((c1 >> 16) & 0xFF)) * f);
        int g = (int) (((c1 >> 8) & 0xFF) + (((c2 >> 8) & 0xFF) - ((c1 >> 8) & 0xFF)) * f);
        int b = (int) ((c1 & 0xFF) + ((c2 & 0xFF) - (c1 & 0xFF)) * f);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static float wavePerimeter(float px, float py, float x, float y, float w, float h) {
        float cx = Math.max(x, Math.min(x + w, px));
        float cy = Math.max(y, Math.min(y + h, py));
        if (px > x && px < x + w && py > y && py < y + h) {
            float dl = px - x;
            float dr = x + w - px;
            float dt = py - y;
            float db = y + h - py;
            float mn = Math.min(Math.min(dl, dr), Math.min(dt, db));
            if (mn == dt) cy = y;
            else if (mn == db) cy = y + h;
            else if (mn == dl) cx = x;
            else cx = x + w;
        }
        float d;
        if (cy <= y) d = cx - x;
        else if (cx >= x + w) d = w + (cy - y);
        else if (cy >= y + h) d = w + h + (x + w - cx);
        else d = 2f * w + h + (y + h - cy);
        return d / (2f * (w + h));
    }

    public static void drawWaveGlow(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float speed, float waveHeight, float waveStrength, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        if (glowRadius <= 0 || width <= 0 || height <= 0) return;
        float bx = x;
        float by = y;
        float bw = width;
        float bh = height;
        width += (glowRadius * 2);
        height += (glowRadius * 2);
        x -= glowRadius;
        y -= glowRadius;
        int id = String.valueOf((int) width * (int) height + (int) width + glowRadius).hashCode();
        ResourceLocation loc = getOrCreateTexture(id, glowRadius, width, height);

        float st = Math.max(0f, Math.min(1f, waveStrength));
        float amp = waveHeight * st;
        float sigma = 0.04f + 0.16f * st;
        double t = (System.currentTimeMillis() % 100000000L) * 0.001 * Math.max(0.05f, speed);
        float p1 = (float) ((t * 0.1) % 1.0);
        float p2 = (p1 + 0.5f) % 1f;

        float fx = Math.round(x);
        float fy = Math.round(y);
        int cols = Math.max(16, Math.min(96, Math.round(width / 4f)));
        int rows = Math.max(16, Math.min(96, Math.round(height / 4f)));
        int tl = topLeft.getRGB();
        int tr = topRight.getRGB();
        int bl = bottomLeft.getRGB();
        int br = bottomRight.getRGB();
        float hw = bw * 0.5f;
        float hh = bh * 0.5f;
        float mx = bx + hw;
        float my = by + hh;
        float reach = Math.max(1f, glowRadius);

        int count = (cols + 1) * (rows + 1);
        float[] vx = new float[count];
        float[] vy = new float[count];
        int[] vc = new int[count];

        for (int j = 0; j <= rows; j++) {
            float v = (float) j / rows;
            for (int i = 0; i <= cols; i++) {
                float u = (float) i / cols;
                float gx = fx + u * width;
                float gy = fy + v * height;
                float dx = gx - mx;
                float dy = gy - my;
                float qx = Math.abs(dx) - hw;
                float qy = Math.abs(dy) - hh;
                float ax = Math.max(qx, 0f);
                float ay = Math.max(qy, 0f);
                float outer = (float) Math.sqrt(ax * ax + ay * ay);
                float sdf = outer + Math.min(Math.max(qx, qy), 0f);
                float nx;
                float ny;
                if (outer > 0f) {
                    nx = Math.signum(dx) * ax / outer;
                    ny = Math.signum(dy) * ay / outer;
                } else if (qx > qy) {
                    nx = Math.signum(dx);
                    ny = 0f;
                } else {
                    nx = 0f;
                    ny = Math.signum(dy);
                }
                float k = 1f - Math.min(1f, Math.abs(sdf) / reach);
                float weight = k * k * (3f - 2f * k);

                float pu = wavePerimeter(gx, gy, bx, by, bw, bh);
                float d1 = Math.abs(pu - p1);
                d1 = Math.min(d1, 1f - d1);
                float d2 = Math.abs(pu - p2);
                d2 = Math.min(d2, 1f - d2);
                float g1 = (float) Math.exp(-(d1 / sigma) * (d1 / sigma));
                float g2 = (float) Math.exp(-(d2 / sigma) * (d2 / sigma));
                float wv = g1 - g2;

                float disp = wv * amp * weight;
                int idx = j * (cols + 1) + i;
                vx[idx] = gx + nx * disp;
                vy[idx] = gy + ny * disp;

                int col = waveMix(waveMix(tl, tr, u), waveMix(bl, br, u), v);
                float bright = Math.max(0f, 1f + 0.3f * st * wv * weight);
                int a = Math.max(0, Math.min(255, Math.round(((col >> 24) & 0xFF) * bright)));
                vc[idx] = (a << 24) | (col & 0x00FFFFFF);
            }
        }

        setupRender(gg, loc);
        gg.pose().pushPose();
        Matrix4f mat = gg.pose().last().pose();
        BufferBuilder b = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        for (int j = 0; j < rows; j++) {
            float v0 = (float) j / rows;
            float v1 = (float) (j + 1) / rows;
            for (int i = 0; i < cols; i++) {
                float u0 = (float) i / cols;
                float u1 = (float) (i + 1) / cols;
                int i00 = j * (cols + 1) + i;
                int i10 = i00 + 1;
                int i01 = i00 + (cols + 1);
                int i11 = i01 + 1;
                b.addVertex(mat, vx[i00], vy[i00], 0).setUv(u0, v0).setColor(vc[i00]);
                b.addVertex(mat, vx[i01], vy[i01], 0).setUv(u0, v1).setColor(vc[i01]);
                b.addVertex(mat, vx[i11], vy[i11], 0).setUv(u1, v1).setColor(vc[i11]);
                b.addVertex(mat, vx[i10], vy[i10], 0).setUv(u1, v0).setColor(vc[i10]);
            }
        }

        BufferUploader.drawWithShader(b.buildOrThrow());
        gg.pose().popPose();
        teardownRender();
    }

    public static void drawWaveGlow(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float speed, float waveHeight, float waveStrength, Color c1, Color c2, Color c3) {
        drawWaveGlow(gg, x, y, width, height, glowRadius, speed, waveHeight, waveStrength, c3, c1, c2, c1);
    }

    public static void drawRoundedGlow(GuiGraphics gg, float x, float y, float width, float height, float cornerRadius, int glowRadius, int color) {
        float m = fillMargin(glowRadius);
        int tw = (int) Math.ceil(width + m * 2);
        int th = (int) Math.ceil(height + m * 2);
        int id = Objects.hash(tw, th, glowRadius, (int) (cornerRadius * 100), 4000000);
        ResourceLocation loc = getOrCreateRoundedTexture(id, glowRadius, cornerRadius, m, tw, th, width, height);
        setupRender(gg, loc);
        drawQuad(gg, Math.round(x - m), Math.round(y - m), tw, th, color, color, color, color);
        teardownRender();
    }

    public static void drawRoundedGlowHorizontal(GuiGraphics gg, float x, float y, float width, float height, float cornerRadius, int glowRadius, Color color1, Color color2) {
        float m = fillMargin(glowRadius);
        int tw = (int) Math.ceil(width + m * 2);
        int th = (int) Math.ceil(height + m * 2);
        int id = Objects.hash(tw, th, glowRadius, (int) (cornerRadius * 100), 4000000);
        ResourceLocation loc = getOrCreateRoundedTexture(id, glowRadius, cornerRadius, m, tw, th, width, height);
        setupRender(gg, loc);
        drawHorizontalQuad(gg, Math.round(x - m), Math.round(y - m), tw, th, color1.getRGB(), color2.getRGB());
        teardownRender();
    }

    public static void drawRoundedGlowGradient(GuiGraphics gg, float x, float y, float width, float height, float cornerRadius, int glowRadius, int c1, int c2, int c3, int c4) {
        float m = fillMargin(glowRadius);
        int tw = (int) Math.ceil(width + m * 2);
        int th = (int) Math.ceil(height + m * 2);
        int id = Objects.hash(tw, th, glowRadius, (int) (cornerRadius * 100), 4000000);
        ResourceLocation loc = getOrCreateRoundedTexture(id, glowRadius, cornerRadius, m, tw, th, width, height);
        setupRender(gg, loc);
        drawQuad(gg, Math.round(x - m), Math.round(y - m), tw, th, c1, c2, c3, c4);
        teardownRender();
    }

    public static void drawRoundedGlowGradient2(GuiGraphics gg, float x, float y, float width, float height, float cornerRadius, int glowRadius, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        drawRoundedGlowGradient(gg, x, y, width, height, cornerRadius, glowRadius, topLeft.getRGB(), bottomLeft.getRGB(), topRight.getRGB(), bottomRight.getRGB());
    }

    public static void drawRoundedGlowNew(GuiGraphics gg, float x, float y, float width, float height, float cornerRadius, int glowRadius, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        drawRoundedGlowGradient(gg, x, y, width, height, cornerRadius, glowRadius, topLeft.getRGB(), bottomLeft.getRGB(), topRight.getRGB(), bottomRight.getRGB());
    }

    public static void drawRoundedGlowAnimated8Color(GuiGraphics gg, float x, float y, float width, float height, float cornerRadius, int glowRadius, float speed, Color c1, Color c2, Color c3, Color c4, Color c5, Color c6, Color c7, Color c8) {
        Color[] colors = new Color[]{c1, c2, c3, c4, c5, c6, c7, c8};
        float angleOffset = (System.currentTimeMillis() % (long) (360000 / speed)) * 0.001f * speed;
        drawRoundedGlowGradient(gg, x, y, width, height, cornerRadius, glowRadius,
                getInterpolated8Color(colors, -0.785398f + angleOffset),
                getInterpolated8Color(colors, -2.356194f + angleOffset),
                getInterpolated8Color(colors, 0.785398f + angleOffset),
                getInterpolated8Color(colors, 2.356194f + angleOffset));
    }

    private static void drawOutlineGlowImpl(GuiGraphics gg, float x, float y, float width, float height, float cornerRadius, int glowRadius, float thickness, int c1, int c2, int c3, int c4) {
        if (glowRadius <= 0 || width <= 0 || height <= 0 || thickness <= 0) return;
        float m = outlineMargin(glowRadius, thickness);
        int tw = (int) Math.ceil(width + m * 2);
        int th = (int) Math.ceil(height + m * 2);
        int id = Objects.hash(tw, th, (int) (m * 10), glowRadius, (int) (thickness * 100), (int) (cornerRadius * 100));
        ResourceLocation loc = getOrCreateOutlineGlowTexture(id, tw, th, m, m, width, height, glowRadius, thickness, cornerRadius);
        setupRender(gg, loc);
        drawQuad(gg, Math.round(x - m), Math.round(y - m), tw, th, c1, c2, c3, c4);
        teardownRender();
    }

    public static void drawOutlineGlow(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float thickness, int color) {
        drawOutlineGlowImpl(gg, x, y, width, height, 0f, glowRadius, thickness, color, color, color, color);
    }

    public static void drawOutlineGlowHorizontal(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float thickness, Color color1, Color color2) {
        drawOutlineGlowImpl(gg, x, y, width, height, 0f, glowRadius, thickness, color1.getRGB(), color1.getRGB(), color2.getRGB(), color2.getRGB());
    }

    public static void drawOutlineGlowGradient(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float thickness, int c1, int c2, int c3, int c4) {
        drawOutlineGlowImpl(gg, x, y, width, height, 0f, glowRadius, thickness, c1, c2, c3, c4);
    }

    public static void drawOutlineGlowGradient2(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float thickness, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        drawOutlineGlowImpl(gg, x, y, width, height, 0f, glowRadius, thickness, topLeft.getRGB(), bottomLeft.getRGB(), topRight.getRGB(), bottomRight.getRGB());
    }

    public static void drawOutlineGlowNew(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float thickness, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        drawOutlineGlowGradient2(gg, x, y, width, height, glowRadius, thickness, bottomLeft, topLeft, bottomRight, topRight);
    }

    public static void drawOutlineGlowAnimated8Color(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float thickness, float speed, Color c1, Color c2, Color c3, Color c4, Color c5, Color c6, Color c7, Color c8) {
        Color[] colors = new Color[]{c1, c2, c3, c4, c5, c6, c7, c8};
        float a = (System.currentTimeMillis() % (long) (360000 / speed)) * 0.001f * speed;
        drawOutlineGlowGradient(gg, x, y, width, height, glowRadius, thickness,
                getInterpolated8Color(colors, -0.785398f + a),
                getInterpolated8Color(colors, -2.356194f + a),
                getInterpolated8Color(colors, 0.785398f + a),
                getInterpolated8Color(colors, 2.356194f + a));
    }

    public static void drawRoundedOutlineGlow(GuiGraphics gg, float x, float y, float width, float height, float cornerRadius, int glowRadius, float thickness, int color) {
        drawOutlineGlowImpl(gg, x, y, width, height, cornerRadius, glowRadius, thickness, color, color, color, color);
    }

    public static void drawRoundedOutlineGlowHorizontal(GuiGraphics gg, float x, float y, float width, float height, float cornerRadius, int glowRadius, float thickness, Color color1, Color color2) {
        drawOutlineGlowImpl(gg, x, y, width, height, cornerRadius, glowRadius, thickness, color1.getRGB(), color1.getRGB(), color2.getRGB(), color2.getRGB());
    }

    public static void drawRoundedOutlineGlowGradient(GuiGraphics gg, float x, float y, float width, float height, float cornerRadius, int glowRadius, float thickness, int c1, int c2, int c3, int c4) {
        drawOutlineGlowImpl(gg, x, y, width, height, cornerRadius, glowRadius, thickness, c1, c2, c3, c4);
    }

    public static void drawRoundedOutlineGlowGradient2(GuiGraphics gg, float x, float y, float width, float height, float cornerRadius, int glowRadius, float thickness, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        drawOutlineGlowImpl(gg, x, y, width, height, cornerRadius, glowRadius, thickness, topLeft.getRGB(), bottomLeft.getRGB(), topRight.getRGB(), bottomRight.getRGB());
    }

    public static void drawRoundedOutlineGlowNew(GuiGraphics gg, float x, float y, float width, float height, float cornerRadius, int glowRadius, float thickness, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        drawOutlineGlowImpl(gg, x, y, width, height, cornerRadius, glowRadius, thickness, topLeft.getRGB(), bottomLeft.getRGB(), topRight.getRGB(), bottomRight.getRGB());
    }

    public static void drawRoundedOutlineGlowAnimated8Color(GuiGraphics gg, float x, float y, float width, float height, float cornerRadius, int glowRadius, float thickness, float speed, Color c1, Color c2, Color c3, Color c4, Color c5, Color c6, Color c7, Color c8) {
        Color[] colors = new Color[]{c1, c2, c3, c4, c5, c6, c7, c8};
        float a = (System.currentTimeMillis() % (long) (360000 / speed)) * 0.001f * speed;
        drawOutlineGlowImpl(gg, x, y, width, height, cornerRadius, glowRadius, thickness,
                getInterpolated8Color(colors, -0.785398f + a),
                getInterpolated8Color(colors, -2.356194f + a),
                getInterpolated8Color(colors, 0.785398f + a),
                getInterpolated8Color(colors, 2.356194f + a));
    }

    private static ResourceLocation getRoundGlowTexture(int tw, int th, int glowRadius, float cornerRadius, float width, float height) {
        int id = Objects.hash(tw, th, glowRadius, (int) (cornerRadius * 100), 7000000);
        return getOrCreateRoundedTexture(id, glowRadius, cornerRadius, glowRadius, tw, th, width, height);
    }

    private static void drawGlowRoundImpl(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, int c1, int c2, int c3, int c4, boolean horizontal) {
        if (glowRadius <= 0 || width <= 0 || height <= 0) return;
        int tw = (int) Math.ceil(width + glowRadius * 2f);
        int th = (int) Math.ceil(height + glowRadius * 2f);
        ResourceLocation loc = getRoundGlowTexture(tw, th, glowRadius, cornerRadius, width, height);
        setupRender(gg, loc);
        if (horizontal) {
            drawHorizontalQuad(gg, Math.round(x - glowRadius), Math.round(y - glowRadius), tw, th, c1, c4);
        } else {
            drawQuad(gg, Math.round(x - glowRadius), Math.round(y - glowRadius), tw, th, c1, c2, c3, c4);
        }
        teardownRender();
    }

    public static void drawGlowRound(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, int color) {
        drawGlowRoundImpl(gg, x, y, width, height, glowRadius, cornerRadius, color, color, color, color, false);
    }

    public static void drawGlowHorizontalRound(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, Color color1, Color color2) {
        drawGlowRoundImpl(gg, x, y, width, height, glowRadius, cornerRadius, color1.getRGB(), color1.getRGB(), color2.getRGB(), color2.getRGB(), true);
    }

    public static void drawGlowNewRound(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        drawGlowRoundImpl(gg, x, y, width, height, glowRadius, cornerRadius, topLeft.getRGB(), bottomLeft.getRGB(), topRight.getRGB(), bottomRight.getRGB(), false);
    }

    public static void drawGlowGradientRound(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, int color1, int color2, int color3, int color4) {
        drawGlowRoundImpl(gg, x, y, width, height, glowRadius, cornerRadius, color1, color2, color3, color4, false);
    }

    public static void drawGlowGradient2Round(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        drawGlowGradientRound(gg, x, y, width, height, glowRadius, cornerRadius, topLeft.getRGB(), bottomLeft.getRGB(), topRight.getRGB(), bottomRight.getRGB());
    }

    public static void drawGlowAnimated8ColorRound(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, float speed, Color c1, Color c2, Color c3, Color c4, Color c5, Color c6, Color c7, Color c8) {
        Color[] colors = new Color[]{c1, c2, c3, c4, c5, c6, c7, c8};
        float angleOffset = (System.currentTimeMillis() % (long) (360000 / speed)) * 0.001f * speed;
        drawGlowGradientRound(gg, x, y, width, height, glowRadius, cornerRadius,
                getInterpolated8Color(colors, -0.785398f + angleOffset),
                getInterpolated8Color(colors, -2.356194f + angleOffset),
                getInterpolated8Color(colors, 0.785398f + angleOffset),
                getInterpolated8Color(colors, 2.356194f + angleOffset));
    }

    public static void drawWaveGlowRound(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, float speed, float waveHeight, float waveStrength, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        if (glowRadius <= 0 || width <= 0 || height <= 0) return;
        float bx = x;
        float by = y;
        float bw = width;
        float bh = height;
        int tw = (int) Math.ceil(bw + glowRadius * 2f);
        int th = (int) Math.ceil(bh + glowRadius * 2f);
        ResourceLocation loc = getRoundGlowTexture(tw, th, glowRadius, cornerRadius, bw, bh);

        float width2 = tw;
        float height2 = th;
        float fx = Math.round(bx - glowRadius);
        float fy = Math.round(by - glowRadius);

        float st = Math.max(0f, Math.min(1f, waveStrength));
        float amp = waveHeight * st;
        float sigma = 0.04f + 0.16f * st;
        double t = (System.currentTimeMillis() % 100000000L) * 0.001 * Math.max(0.05f, speed);
        float p1 = (float) ((t * 0.1) % 1.0);
        float p2 = (p1 + 0.5f) % 1f;

        int cols = Math.max(16, Math.min(96, Math.round(width2 / 4f)));
        int rows = Math.max(16, Math.min(96, Math.round(height2 / 4f)));
        int tl = topLeft.getRGB();
        int tr = topRight.getRGB();
        int bl = bottomLeft.getRGB();
        int br = bottomRight.getRGB();
        float hw = bw * 0.5f;
        float hh = bh * 0.5f;
        float cr = Math.max(0f, Math.min(cornerRadius, Math.min(hw, hh)));
        float ihw = hw - cr;
        float ihh = hh - cr;
        float mx = bx + hw;
        float my = by + hh;
        float reach = Math.max(1f, glowRadius);

        int count = (cols + 1) * (rows + 1);
        float[] vx = new float[count];
        float[] vy = new float[count];
        int[] vc = new int[count];

        for (int j = 0; j <= rows; j++) {
            float v = (float) j / rows;
            for (int i = 0; i <= cols; i++) {
                float u = (float) i / cols;
                float gx = fx + u * width2;
                float gy = fy + v * height2;
                float dx = gx - mx;
                float dy = gy - my;
                float qx = Math.abs(dx) - ihw;
                float qy = Math.abs(dy) - ihh;
                float ax = Math.max(qx, 0f);
                float ay = Math.max(qy, 0f);
                float outer = (float) Math.sqrt(ax * ax + ay * ay);
                float sdf = outer + Math.min(Math.max(qx, qy), 0f) - cr;
                float nx;
                float ny;
                if (outer > 0f) {
                    nx = Math.signum(dx) * ax / outer;
                    ny = Math.signum(dy) * ay / outer;
                } else if (qx > qy) {
                    nx = Math.signum(dx);
                    ny = 0f;
                } else {
                    nx = 0f;
                    ny = Math.signum(dy);
                }
                float k = 1f - Math.min(1f, Math.abs(sdf) / reach);
                float weight = k * k * (3f - 2f * k);

                float pu = wavePerimeter(gx, gy, bx, by, bw, bh);
                float d1 = Math.abs(pu - p1);
                d1 = Math.min(d1, 1f - d1);
                float d2 = Math.abs(pu - p2);
                d2 = Math.min(d2, 1f - d2);
                float g1 = (float) Math.exp(-(d1 / sigma) * (d1 / sigma));
                float g2 = (float) Math.exp(-(d2 / sigma) * (d2 / sigma));
                float wv = g1 - g2;

                float disp = wv * amp * weight;
                int idx = j * (cols + 1) + i;
                vx[idx] = gx + nx * disp;
                vy[idx] = gy + ny * disp;

                int col = waveMix(waveMix(tl, tr, u), waveMix(bl, br, u), v);
                float bright = Math.max(0f, 1f + 0.3f * st * wv * weight);
                int a = Math.max(0, Math.min(255, Math.round(((col >> 24) & 0xFF) * bright)));
                vc[idx] = (a << 24) | (col & 0x00FFFFFF);
            }
        }

        setupRender(gg, loc);
        gg.pose().pushPose();
        Matrix4f mat = gg.pose().last().pose();
        BufferBuilder b = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        for (int j = 0; j < rows; j++) {
            float v0 = (float) j / rows;
            float v1 = (float) (j + 1) / rows;
            for (int i = 0; i < cols; i++) {
                float u0 = (float) i / cols;
                float u1 = (float) (i + 1) / cols;
                int i00 = j * (cols + 1) + i;
                int i10 = i00 + 1;
                int i01 = i00 + (cols + 1);
                int i11 = i01 + 1;
                b.addVertex(mat, vx[i00], vy[i00], 0).setUv(u0, v0).setColor(vc[i00]);
                b.addVertex(mat, vx[i01], vy[i01], 0).setUv(u0, v1).setColor(vc[i01]);
                b.addVertex(mat, vx[i11], vy[i11], 0).setUv(u1, v1).setColor(vc[i11]);
                b.addVertex(mat, vx[i10], vy[i10], 0).setUv(u1, v0).setColor(vc[i10]);
            }
        }

        BufferUploader.drawWithShader(b.buildOrThrow());
        gg.pose().popPose();
        teardownRender();
    }

    public static void drawWaveGlowRound(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, float speed, float waveHeight, float waveStrength, Color c1, Color c2, Color c3) {
        drawWaveGlowRound(gg, x, y, width, height, glowRadius, cornerRadius, speed, waveHeight, waveStrength, c3, c1, c2, c1);
    }

    public static void drawOutlineGlowRound(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, float thickness, int color) {
        drawOutlineGlowImpl(gg, x, y, width, height, cornerRadius, glowRadius, thickness, color, color, color, color);
    }

    public static void drawOutlineGlowHorizontalRound(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, float thickness, Color color1, Color color2) {
        drawOutlineGlowImpl(gg, x, y, width, height, cornerRadius, glowRadius, thickness, color1.getRGB(), color1.getRGB(), color2.getRGB(), color2.getRGB());
    }

    public static void drawOutlineGlowGradientRound(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, float thickness, int c1, int c2, int c3, int c4) {
        drawOutlineGlowImpl(gg, x, y, width, height, cornerRadius, glowRadius, thickness, c1, c2, c3, c4);
    }

    public static void drawOutlineGlowGradient2Round(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, float thickness, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        drawOutlineGlowImpl(gg, x, y, width, height, cornerRadius, glowRadius, thickness, topLeft.getRGB(), bottomLeft.getRGB(), topRight.getRGB(), bottomRight.getRGB());
    }

    public static void drawOutlineGlowNewRound(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, float thickness, Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        drawOutlineGlowGradient2Round(gg, x, y, width, height, glowRadius, cornerRadius, thickness, bottomLeft, topLeft, bottomRight, topRight);
    }

    public static void drawOutlineGlowAnimated8ColorRound(GuiGraphics gg, float x, float y, float width, float height, int glowRadius, float cornerRadius, float thickness, float speed, Color c1, Color c2, Color c3, Color c4, Color c5, Color c6, Color c7, Color c8) {
        Color[] colors = new Color[]{c1, c2, c3, c4, c5, c6, c7, c8};
        float a = (System.currentTimeMillis() % (long) (360000 / speed)) * 0.001f * speed;
        drawOutlineGlowGradientRound(gg, x, y, width, height, glowRadius, cornerRadius, thickness,
                getInterpolated8Color(colors, -0.785398f + a),
                getInterpolated8Color(colors, -2.356194f + a),
                getInterpolated8Color(colors, 0.785398f + a),
                getInterpolated8Color(colors, 2.356194f + a));
    }

    private static int getInterpolated8Color(Color[] colors, float angle) {
        double twoPi = Math.PI * 2;
        double na = (angle % twoPi + twoPi) % twoPi;
        double pos = (na / twoPi) * 8.0;
        int i1 = (int) Math.floor(pos) % 8;
        int i2 = (i1 + 1) % 8;
        float f = (float) (pos - Math.floor(pos));
        return interpolateColor(colors[i1], colors[i2], f);
    }

    private static int interpolateColor(Color c1, Color c2, float f) {
        int a = (int) (c1.getAlpha() + (c2.getAlpha() - c1.getAlpha()) * f);
        int r = (int) (c1.getRed() + (c2.getRed() - c1.getRed()) * f);
        int g = (int) (c1.getGreen() + (c2.getGreen() - c1.getGreen()) * f);
        int b = (int) (c1.getBlue() + (c2.getBlue() - c1.getBlue()) * f);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static void resetColor() {}
}
package betelgeise.hack.utils;

import com.google.common.base.Suppliers;
import com.mojang.blaze3d.pipeline.MainTarget;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.CompiledShaderProgram;
import net.minecraft.client.renderer.CoreShaders;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.EXTTextureFilterAnisotropic;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import betelgeise.hack.utils.font.api.msdf.MsdfFont;

import java.awt.Color;
import java.nio.IntBuffer;
import java.util.function.Supplier;

import org.lwjgl.BufferUtils;

public class RenderUtil implements IMinecraft {

    public static void drawRect(GuiGraphics guiGraphics, float x, float y, float width, float height, Color color) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();

        Matrix4f matrix4f = guiGraphics.pose.last().pose();
        CompiledShaderProgram shader = RenderSystem.setShader(CoreShaders.RENDERTYPE_RECTANGLE);

        shader.getUniform("Size").set(width, height);
        shader.getUniform("Radius").set(0.f, 0.f, 0.f, 0.f);
        shader.getUniform("Smoothness").set(0.f);

        BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        builder.addVertex(matrix4f, x, y, 0).setColor(color.getRGB());
        builder.addVertex(matrix4f, x, y + height, 0).setColor(color.getRGB());
        builder.addVertex(matrix4f, x + width, y + height, 0).setColor(color.getRGB());
        builder.addVertex(matrix4f, x + width, y, 0).setColor(color.getRGB());

        BufferUploader.drawWithShader(builder.buildOrThrow());

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void drawRoundedRect(GuiGraphics guiGraphics, float x, float y, float width, float height, float radius, Color color) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();

        Matrix4f matrix4f = guiGraphics.pose.last().pose();
        CompiledShaderProgram shader = RenderSystem.setShader(CoreShaders.RENDERTYPE_RECTANGLE);

        shader.getUniform("Size").set(width, height);
        shader.getUniform("Radius").set(radius, radius, radius, radius);
        shader.getUniform("Smoothness").set(1.f);

        BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        builder.addVertex(matrix4f, x, y, 0).setColor(color.getRGB());
        builder.addVertex(matrix4f, x, y + height, 0).setColor(color.getRGB());
        builder.addVertex(matrix4f, x + width, y + height, 0).setColor(color.getRGB());
        builder.addVertex(matrix4f, x + width, y, 0).setColor(color.getRGB());

        BufferUploader.drawWithShader(builder.buildOrThrow());

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void drawBlurredShadow(GuiGraphics guiGraphics, float x, float y, float width, float height, float radius, float blurRadius, Color color) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();

        float expandedX = x - blurRadius;
        float expandedY = y - blurRadius;
        float expandedWidth = width + blurRadius * 2;
        float expandedHeight = height + blurRadius * 2;

        Matrix4f matrix4f = guiGraphics.pose.last().pose();
        CompiledShaderProgram shader = RenderSystem.setShader(CoreShaders.RENDERTYPE_RECTANGLE);

        if (shader.getUniform("Size") != null) shader.getUniform("Size").set(expandedWidth, expandedHeight);
        if (shader.getUniform("Radius") != null) shader.getUniform("Radius").set(radius + blurRadius, radius + blurRadius, radius + blurRadius, radius + blurRadius);
        if (shader.getUniform("Smoothness") != null) shader.getUniform("Smoothness").set(blurRadius);

        BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        int r = color.getRed();
        int g = color.getGreen();
        int b = color.getBlue();
        int a = color.getAlpha();

        builder.addVertex(matrix4f, expandedX, expandedY, 0).setColor(r, g, b, a);
        builder.addVertex(matrix4f, expandedX, expandedY + expandedHeight, 0).setColor(r, g, b, a);
        builder.addVertex(matrix4f, expandedX + expandedWidth, expandedY + expandedHeight, 0).setColor(r, g, b, a);
        builder.addVertex(matrix4f, expandedX + expandedWidth, expandedY, 0).setColor(r, g, b, a);

        BufferUploader.drawWithShader(builder.buildOrThrow());

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void drawBlurredShadowGradient(GuiGraphics guiGraphics, float x, float y, float width, float height, float radius, float blurRadius, Color topLeft, Color bottomLeft, Color bottomRight, Color topRight) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();

        float expandedX = x - blurRadius;
        float expandedY = y - blurRadius;
        float expandedWidth = width + blurRadius * 2;
        float expandedHeight = height + blurRadius * 2;

        Matrix4f matrix4f = guiGraphics.pose.last().pose();
        CompiledShaderProgram shader = RenderSystem.setShader(CoreShaders.RENDERTYPE_RECTANGLE);

        if (shader.getUniform("Size") != null) shader.getUniform("Size").set(expandedWidth, expandedHeight);
        if (shader.getUniform("Radius") != null) shader.getUniform("Radius").set(radius + blurRadius, radius + blurRadius, radius + blurRadius, radius + blurRadius);
        if (shader.getUniform("Smoothness") != null) shader.getUniform("Smoothness").set(blurRadius);

        BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        builder.addVertex(matrix4f, expandedX,                 expandedY,                  0).setColor(topLeft.getRed(),     topLeft.getGreen(),     topLeft.getBlue(),     topLeft.getAlpha());
        builder.addVertex(matrix4f, expandedX,                 expandedY + expandedHeight, 0).setColor(bottomLeft.getRed(),  bottomLeft.getGreen(),  bottomLeft.getBlue(),  bottomLeft.getAlpha());
        builder.addVertex(matrix4f, expandedX + expandedWidth, expandedY + expandedHeight, 0).setColor(bottomRight.getRed(), bottomRight.getGreen(), bottomRight.getBlue(), bottomRight.getAlpha());
        builder.addVertex(matrix4f, expandedX + expandedWidth, expandedY,                  0).setColor(topRight.getRed(),    topRight.getGreen(),    topRight.getBlue(),    topRight.getAlpha());

        BufferUploader.drawWithShader(builder.buildOrThrow());

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void drawRoundedGradientRect(GuiGraphics guiGraphics, float x, float y, float width, float height, float radius, Color c1, Color c2, Color c3, Color c4) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();

        Matrix4f matrix4f = guiGraphics.pose.last().pose();
        CompiledShaderProgram shader = RenderSystem.setShader(CoreShaders.RENDERTYPE_RECTANGLE);

        if (shader.getUniform("Size") != null) shader.getUniform("Size").set(width, height);
        if (shader.getUniform("Radius") != null) shader.getUniform("Radius").set(radius, radius, radius, radius);
        if (shader.getUniform("Smoothness") != null) shader.getUniform("Smoothness").set(1.0f);

        BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        builder.addVertex(matrix4f, x, y, 0).setColor(c1.getRGB());
        builder.addVertex(matrix4f, x, y + height, 0).setColor(c2.getRGB());
        builder.addVertex(matrix4f, x + width, y + height, 0).setColor(c3.getRGB());
        builder.addVertex(matrix4f, x + width, y, 0).setColor(c4.getRGB());

        BufferUploader.drawWithShader(builder.buildOrThrow());

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void drawRoundedRect(GuiGraphics guiGraphics, float x, float y, float width, float height, Vector4f radius, Color color, float smoothness) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();

        Matrix4f matrix4f = guiGraphics.pose.last().pose();
        CompiledShaderProgram shader = RenderSystem.setShader(CoreShaders.RENDERTYPE_RECTANGLE);

        shader.getUniform("Size").set(width, height);
        shader.getUniform("Radius").set(radius.x(), radius.y(), radius.z(), radius.w());
        shader.getUniform("Smoothness").set(smoothness);

        BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        builder.addVertex(matrix4f, x, y, 0).setColor(color.getRGB());
        builder.addVertex(matrix4f, x, y + height, 0).setColor(color.getRGB());
        builder.addVertex(matrix4f, x + width, y + height, 0).setColor(color.getRGB());
        builder.addVertex(matrix4f, x + width, y, 0).setColor(color.getRGB());

        BufferUploader.drawWithShader(builder.buildOrThrow());

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void drawRoundedOutline(GuiGraphics guiGraphics, float x, float y, float width, float height, float radius, float thickness, Color color) {
        if (thickness <= 0f || width <= 0f || height <= 0f) return;

        boolean stencilWasEnabled = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);

        IntBuffer colorMaskBuf = BufferUtils.createIntBuffer(4);
        GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, colorMaskBuf);
        boolean[] prevColorMask = new boolean[]{
                colorMaskBuf.get(0) != 0,
                colorMaskBuf.get(1) != 0,
                colorMaskBuf.get(2) != 0,
                colorMaskBuf.get(3) != 0
        };

        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
        GL11.glColorMask(false, false, false, false);

        GL11.glStencilFunc(GL11.GL_ALWAYS, 1, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
        drawRoundedRect(guiGraphics, x, y, width, height, radius, Color.WHITE);

        float innerRadius = Math.max(0f, radius - thickness);
        float innerWidth = Math.max(0f, width - thickness * 2f);
        float innerHeight = Math.max(0f, height - thickness * 2f);

        if (innerWidth > 0f && innerHeight > 0f) {
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_ZERO);
            drawRoundedRect(guiGraphics, x + thickness, y + thickness, innerWidth, innerHeight, innerRadius, Color.WHITE);
        }

        GL11.glColorMask(prevColorMask[0], prevColorMask[1], prevColorMask[2], prevColorMask[3]);
        GL11.glStencilFunc(GL11.GL_EQUAL, 1, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        drawRoundedRect(guiGraphics, x, y, width, height, radius, color);

        GL11.glStencilFunc(GL11.GL_ALWAYS, 0, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        if (!stencilWasEnabled) GL11.glDisable(GL11.GL_STENCIL_TEST);
    }

    public static void drawRoundedGradientOutline(GuiGraphics guiGraphics, float x, float y, float width, float height, float radius, float thickness, Color c1, Color c2, Color c3, Color c4) {
        if (thickness <= 0f || width <= 0f || height <= 0f) return;

        boolean stencilWasEnabled = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);

        IntBuffer colorMaskBuf = BufferUtils.createIntBuffer(4);
        GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, colorMaskBuf);
        boolean[] prevColorMask = new boolean[]{
                colorMaskBuf.get(0) != 0,
                colorMaskBuf.get(1) != 0,
                colorMaskBuf.get(2) != 0,
                colorMaskBuf.get(3) != 0
        };

        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
        GL11.glColorMask(false, false, false, false);

        GL11.glStencilFunc(GL11.GL_ALWAYS, 1, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
        drawRoundedRect(guiGraphics, x, y, width, height, radius, Color.WHITE);

        float innerRadius = Math.max(0f, radius - thickness);
        float innerWidth = Math.max(0f, width - thickness * 2f);
        float innerHeight = Math.max(0f, height - thickness * 2f);

        if (innerWidth > 0f && innerHeight > 0f) {
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_ZERO);
            drawRoundedRect(guiGraphics, x + thickness, y + thickness, innerWidth, innerHeight, innerRadius, Color.WHITE);
        }

        GL11.glColorMask(prevColorMask[0], prevColorMask[1], prevColorMask[2], prevColorMask[3]);
        GL11.glStencilFunc(GL11.GL_EQUAL, 1, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        drawRoundedGradientRect(guiGraphics, x, y, width, height, radius, c1, c2, c3, c4);

        GL11.glStencilFunc(GL11.GL_ALWAYS, 0, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        if (!stencilWasEnabled) GL11.glDisable(GL11.GL_STENCIL_TEST);
    }


    public static void drawRoundedRectStretch(GuiGraphics guiGraphics, float x, float y, float width, float height, float radius, Color color, float strength, float distance) {
        drawRoundedRectStretchInternal(guiGraphics, x, y, width, height, new Vector4f(radius, radius, radius, radius), 1.0f, new Color[]{color, color, color, color}, strength, distance);
        drawRoundedRect(guiGraphics, x, y, width, height, radius, color);
    }

    public static void drawRoundedRectStretch(GuiGraphics guiGraphics, float x, float y, float width, float height, Vector4f radius, Color color, float smoothness, float strength, float distance) {
        drawRoundedRectStretchInternal(guiGraphics, x, y, width, height, radius, smoothness, new Color[]{color, color, color, color}, strength, distance);
        drawRoundedRect(guiGraphics, x, y, width, height, radius, color, smoothness);
    }

    public static void drawRoundedGradientRectStretch(GuiGraphics guiGraphics, float x, float y, float width, float height, float radius, Color c1, Color c2, Color c3, Color c4, float strength, float distance) {
        drawRoundedRectStretchInternal(guiGraphics, x, y, width, height, new Vector4f(radius, radius, radius, radius), 1.0f, new Color[]{c1, c2, c3, c4}, strength, distance);
        drawRoundedGradientRect(guiGraphics, x, y, width, height, radius, c1, c2, c3, c4);
    }

    private static void drawRoundedRectStretchInternal(GuiGraphics guiGraphics, float x, float y, float width, float height, Vector4f radius, float smoothness, Color[] colors, float strength, float distance) {
        if (width <= 0.0f || height <= 0.0f || strength <= 0.0f || distance <= 0.0f) return;

        float clampedStrength = Math.min(1.0f, strength);
        int layers = Math.max(1, (int) Math.ceil(distance * 2.0f));

        boolean stencilWasEnabled = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);

        IntBuffer colorMaskBuf = BufferUtils.createIntBuffer(4);
        GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, colorMaskBuf);
        boolean[] prevColorMask = new boolean[]{
                colorMaskBuf.get(0) != 0,
                colorMaskBuf.get(1) != 0,
                colorMaskBuf.get(2) != 0,
                colorMaskBuf.get(3) != 0
        };

        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glStencilMask(0xFF);
        GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
        GL11.glColorMask(false, false, false, false);
        GL11.glStencilFunc(GL11.GL_ALWAYS, 1, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
        drawRoundedRect(guiGraphics, x, y, width, height, radius, Color.WHITE, smoothness);

        GL11.glColorMask(prevColorMask[0], prevColorMask[1], prevColorMask[2], prevColorMask[3]);
        GL11.glStencilFunc(GL11.GL_NOTEQUAL, 1, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);

        for (int i = layers; i >= 1; i--) {
            float offset = distance * i / layers;
            float fade = 1.0f - (float) i / (layers + 1.0f);
            int alphaMultiplier = Math.max(0, Math.min(255, Math.round(clampedStrength * fade * 2.0f * 255.0f / layers)));

            Color c1 = withAlphaMultiplier(colors[0], alphaMultiplier);
            Color c2 = withAlphaMultiplier(colors[1], alphaMultiplier);
            Color c3 = withAlphaMultiplier(colors[2], alphaMultiplier);
            Color c4 = withAlphaMultiplier(colors[3], alphaMultiplier);

            float expandedX = x - offset;
            float expandedY = y - offset;
            float expandedWidth = width + offset * 2.0f;
            float expandedHeight = height + offset * 2.0f;

            if (colors[0].equals(colors[1]) && colors[0].equals(colors[2]) && colors[0].equals(colors[3])) {
                Vector4f expandedRadius = new Vector4f(
                        radius.x() + offset,
                        radius.y() + offset,
                        radius.z() + offset,
                        radius.w() + offset
                );
                drawRoundedRect(guiGraphics, expandedX, expandedY, expandedWidth, expandedHeight, expandedRadius, c1, smoothness);
            } else {
                drawRoundedGradientRect(guiGraphics, expandedX, expandedY, expandedWidth, expandedHeight, radius.x() + offset, c1, c2, c3, c4);
            }
        }

        GL11.glStencilFunc(GL11.GL_ALWAYS, 0, 0xFF);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        if (!stencilWasEnabled) GL11.glDisable(GL11.GL_STENCIL_TEST);
    }

    private static Color withAlphaMultiplier(Color color, int alphaMultiplier) {
        int alpha = Math.max(0, Math.min(255, Math.round(color.getAlpha() * alphaMultiplier / 255.0f)));
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }

    public static class Blur implements IMinecraft {
        private static final Supplier<RenderTarget> TEMP_FBO_SUPPLIER = Suppliers
                .memoize(() -> new MainTarget(1920, 1024, false));

        public static void drawBlur(GuiGraphics guiGraphics, float x, float y, float width, float height, float radius, float blurRadius, Color color) {
            RenderTarget MAIN_FBO = mc.getMainRenderTarget();
            RenderTarget fbo = TEMP_FBO_SUPPLIER.get();

            if (fbo.width != MAIN_FBO.width || fbo.height != MAIN_FBO.height) {
                fbo.resize(MAIN_FBO.width, MAIN_FBO.height);
            }

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();

            fbo.bindWrite(false);
            MAIN_FBO.blitToScreen(fbo.width, fbo.height);
            MAIN_FBO.bindWrite(false);

            RenderSystem.setShaderTexture(0, fbo.getColorTextureId());

            Matrix4f matrix4f = guiGraphics.pose.last().pose();
            CompiledShaderProgram shader = RenderSystem.setShader(CoreShaders.RENDERTYPE_BLUR);

            shader.getUniform("Size").set(width, height);
            shader.getUniform("Radius").set(radius, radius, radius, radius);
            shader.getUniform("Smoothness").set(1.f);
            shader.getUniform("BlurRadius").set(blurRadius);

            BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            builder.addVertex(matrix4f, x, y, 0).setColor(color.getRGB());
            builder.addVertex(matrix4f, x, y + height, 0).setColor(color.getRGB());
            builder.addVertex(matrix4f, x + width, y + height, 0).setColor(color.getRGB());
            builder.addVertex(matrix4f, x + width, y, 0).setColor(color.getRGB());

            BufferUploader.drawWithShader(builder.buildOrThrow());
            RenderSystem.setShaderTexture(0, 0);

            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    public static class Font implements IMinecraft {
        public static void drawString(GuiGraphics guiGraphics, MsdfFont font, float size, float spacing, String text, float x, float y, int color) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();

            RenderSystem.setShaderTexture(0, font.getTextureId());
            CompiledShaderProgram shader = RenderSystem.setShader(CoreShaders.RENDERTYPE_MSDF);

            shader.getUniform("Range").set(font.getAtlas().range());
            shader.getUniform("Thickness").set(0.05f);
            shader.getUniform("Smoothness").set(0.5f);
            shader.getUniform("Outline").set(0);

            BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            Matrix4f matrix4f = guiGraphics.pose.last().pose();

            font.applyGlyphs(matrix4f, builder, text, size, 0.05f * 0.5f * size, spacing, x, y + font.getMetrics().baselineHeight() * size, 0, color);

            BufferUploader.drawWithShader(builder.buildOrThrow());
            RenderSystem.setShaderTexture(0, 0);

            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }

        public static void drawStringWithDefaultRender(GuiGraphics guiGraphics, MsdfFont font, float size, float spacing, String text, float x, float y, int color) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();

            RenderSystem.setShaderTexture(0, font.getTextureId());
            CompiledShaderProgram shader = RenderSystem.setShader(CoreShaders.RENDERTYPE_MSDF);

            shader.getUniform("Range").set(font.getAtlas().range());
            shader.getUniform("Thickness").set(0.05f);
            shader.getUniform("Smoothness").set(0.5f);
            shader.getUniform("Outline").set(0);

            VertexConsumer builder = guiGraphics.getBufferSource().getBuffer(RenderType.msdf());
            Matrix4f matrix4f = guiGraphics.pose.last().pose();

            font.applyGlyphs(matrix4f, builder, text, size, 0.05f * 0.5f * size, spacing, x, y + font.getMetrics().baselineHeight() * size, 0, color);
            RenderSystem.setShaderTexture(0, 0);

            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    public static void drawImage(GuiGraphics guiGraphics, ResourceLocation texture, float x, float y, float width, float height) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();

        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(CoreShaders.POSITION_TEX_COLOR);
        Matrix4f matrix4f = guiGraphics.pose.last().pose();

        BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        builder.addVertex(matrix4f, x,         y,          0).setUv(0f, 0f).setColor(0xFFFFFFFF);
        builder.addVertex(matrix4f, x,         y + height, 0).setUv(0f, 1f).setColor(0xFFFFFFFF);
        builder.addVertex(matrix4f, x + width, y + height, 0).setUv(1f, 1f).setColor(0xFFFFFFFF);
        builder.addVertex(matrix4f, x + width, y,          0).setUv(1f, 0f).setColor(0xFFFFFFFF);

        BufferUploader.drawWithShader(builder.buildOrThrow());
        RenderSystem.setShaderTexture(0, 0);

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void drawImage(GuiGraphics guiGraphics, ResourceLocation texture, float x, float y, float width, float height, Color color) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();

        RenderSystem.setShader(CoreShaders.POSITION_TEX_COLOR);
        RenderSystem.setShaderTexture(0, texture);

        GL11.glBindTexture(GL11.GL_TEXTURE_2D, RenderSystem.getShaderTexture(0));
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);

        if (GL.getCapabilities().GL_EXT_texture_filter_anisotropic) {
            float max = GL11.glGetFloat(EXTTextureFilterAnisotropic.GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT);
            GL11.glTexParameterf(
                    GL11.GL_TEXTURE_2D,
                    EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT,
                    max
            );
        }

        Matrix4f matrix = guiGraphics.pose.last().pose();
        BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        builder.addVertex(matrix, x, y, 0).setUv(0F, 0F).setColor(color.getRGB());
        builder.addVertex(matrix, x, y + height, 0).setUv(0F, 1F).setColor(color.getRGB());
        builder.addVertex(matrix, x + width, y + height, 0).setUv(1F, 1F).setColor(color.getRGB());
        builder.addVertex(matrix, x + width, y, 0).setUv(1F, 0F).setColor(color.getRGB());

        BufferUploader.drawWithShader(builder.buildOrThrow());

        RenderSystem.setShaderTexture(0, 0);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void drawImage(GuiGraphics guiGraphics, ResourceLocation texture,
                                  float x, float y, float width, float height,
                                  float u0, float v0, float u1, float v1, Color color) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();

        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(CoreShaders.POSITION_TEX_COLOR);
        Matrix4f matrix4f = guiGraphics.pose.last().pose();

        BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        builder.addVertex(matrix4f, x,         y,          0).setUv(u0, v0).setColor(color.getRGB());
        builder.addVertex(matrix4f, x,         y + height, 0).setUv(u0, v1).setColor(color.getRGB());
        builder.addVertex(matrix4f, x + width, y + height, 0).setUv(u1, v1).setColor(color.getRGB());
        builder.addVertex(matrix4f, x + width, y,          0).setUv(u1, v0).setColor(color.getRGB());

        BufferUploader.drawWithShader(builder.buildOrThrow());
        RenderSystem.setShaderTexture(0, 0);

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void dh(GuiGraphics guiGraphics, AbstractClientPlayer playerTarget, float x, float y, float width, float height, float radius, Color color) {
        StencilUtil.initStencilToWrite();

        drawRoundedRect(guiGraphics, x, y, width, height, radius, Color.WHITE);

        StencilUtil.readStencilBuffer(1);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderTexture(0, playerTarget.getSkin().texture());
        RenderSystem.setShader(CoreShaders.POSITION_TEX_COLOR);

        Matrix4f matrix4f = guiGraphics.pose.last().pose();
        BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        float u1 = 8.0F / 64.0F;
        float v1 = 8.0F / 64.0F;
        float u2 = 16.0F / 64.0F;
        float v2 = 16.0F / 64.0F;

        int r = color.getRed();
        int g = color.getGreen();
        int b = color.getBlue();
        int a = color.getAlpha();

        builder.addVertex(matrix4f, x, y + height, 0).setUv(u1, v2).setColor(r, g, b, a);
        builder.addVertex(matrix4f, x + width, y + height, 0).setUv(u2, v2).setColor(r, g, b, a);
        builder.addVertex(matrix4f, x + width, y, 0).setUv(u2, v1).setColor(r, g, b, a);
        builder.addVertex(matrix4f, x, y, 0).setUv(u1, v1).setColor(r, g, b, a);

        BufferUploader.drawWithShader(builder.buildOrThrow());

        RenderSystem.disableBlend();
        StencilUtil.uninitStencilBuffer();
    }
}
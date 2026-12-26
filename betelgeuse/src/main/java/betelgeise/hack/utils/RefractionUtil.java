package betelgeise.hack.utils;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;

public class RefractionUtil implements IMinecraft {

    private static final ResourceLocation VERTEX = ResourceLocation.fromNamespaceAndPath("minecraft", "betelgeise/shaders/refraction.vsh");
    private static final ResourceLocation FRAGMENT = ResourceLocation.fromNamespaceAndPath("minecraft", "betelgeise/shaders/refraction.fsh");
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final Settings DEFAULT = new Settings();

    private static boolean ready;
    private static int program;
    private static int vao;
    private static int vbo;
    private static int sceneTexture;
    private static int sceneW;
    private static int sceneH;
    private static long sceneToken = Long.MIN_VALUE;

    private static int uMvp;
    private static int uRect;
    private static int uSize;
    private static int uRadius;
    private static int uScreen;
    private static int uPx;
    private static int uRegion;
    private static int uRefraction;
    private static int uEdge;
    private static int uDispersion;
    private static int uBlur;
    private static int uTint;
    private static int uHighlight;
    private static int uAlpha;
    private static int uEdgeOnly;
    private static int uScene;

    public static class Settings {
        public float refraction = 16f;
        public float edgeWidth = 12f;
        public float dispersion = 0.05f;
        public float blur = 1.2f;
        public float highlight = 0.3f;
        public float alpha = 1f;
        public boolean edgeOnly = false;
        public Color tint = new Color(16, 14, 26, 110);

        public Settings refraction(float value) {
            this.refraction = value;
            return this;
        }

        public Settings edgeWidth(float value) {
            this.edgeWidth = value;
            return this;
        }

        public Settings dispersion(float value) {
            this.dispersion = value;
            return this;
        }

        public Settings blur(float value) {
            this.blur = value;
            return this;
        }

        public Settings highlight(float value) {
            this.highlight = value;
            return this;
        }

        public Settings alpha(float value) {
            this.alpha = value;
            return this;
        }

        public Settings edgeOnly(boolean value) {
            this.edgeOnly = value;
            return this;
        }

        public Settings tint(Color value) {
            this.tint = value;
            return this;
        }
    }

    public static void captureSceneOncePerFrame() {
        int fbW = mc.getMainRenderTarget().width;
        int fbH = mc.getMainRenderTarget().height;
        if (fbW <= 0 || fbH <= 0) return;
        if (!ready) {
            init();
            ready = true;
        }

        long token = frameToken();
        if (token == sceneToken && sceneW == fbW && sceneH == fbH) return;

        int prevRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int prevActive = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, mc.getMainRenderTarget().frameBufferId);
        GlStateManager._bindTexture(sceneTexture);
        if (sceneW != fbW || sceneH != fbH) {
            GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, fbW, fbH, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, null);
            sceneW = fbW;
            sceneH = fbH;
        }
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, fbW, fbH);

        GlStateManager._bindTexture(prevTex);
        GlStateManager._activeTexture(prevActive);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevRead);
        sceneToken = token;
    }

    private static long frameToken() {
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        long ticks = mc.gui != null ? mc.gui.getGuiTicks() : 0;
        return ((long) Float.floatToIntBits(partial) << 32) | (ticks & 0xFFFFFFFFL);
    }

    public static void drawRect(GuiGraphics guiGraphics, float x, float y, float width, float height) {
        draw(guiGraphics, x, y, width, height, new Vector4f(0f, 0f, 0f, 0f), DEFAULT);
    }

    public static void drawRect(GuiGraphics guiGraphics, float x, float y, float width, float height, Settings settings) {
        draw(guiGraphics, x, y, width, height, new Vector4f(0f, 0f, 0f, 0f), settings);
    }

    public static void drawRounded(GuiGraphics guiGraphics, float x, float y, float width, float height, float radius) {
        draw(guiGraphics, x, y, width, height, new Vector4f(radius, radius, radius, radius), DEFAULT);
    }

    public static void drawRounded(GuiGraphics guiGraphics, float x, float y, float width, float height, float radius, Settings settings) {
        draw(guiGraphics, x, y, width, height, new Vector4f(radius, radius, radius, radius), settings);
    }

    public static void drawRounded(GuiGraphics guiGraphics, float x, float y, float width, float height, Vector4f radius, Settings settings) {
        draw(guiGraphics, x, y, width, height, radius, settings);
    }

    public static void draw(GuiGraphics guiGraphics, float x, float y, float width, float height, Vector4f radius, Settings s) {
        if (width <= 0f || height <= 0f) return;

        guiGraphics.flush();
        sceneToken = Long.MIN_VALUE;
        captureSceneOncePerFrame();

        int fbW = mc.getMainRenderTarget().width;
        int fbH = mc.getMainRenderTarget().height;
        if (fbW <= 0 || fbH <= 0 || sceneW != fbW || sceneH != fbH) return;

        Matrix4f pose = guiGraphics.pose.last().pose();
        int scW = mc.getWindow().getGuiScaledWidth();
        int scH = mc.getWindow().getGuiScaledHeight();
        float poseScale = new Vector3f(pose.m00(), pose.m01(), pose.m02()).length();
        float pxScale = (fbW / (float) scW) * poseScale;

        int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int prevVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int prevArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int prevActive = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        boolean prevDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);

        GlStateManager._bindTexture(sceneTexture);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();

        float maxR = Math.min(width, height) * 0.5f;
        float edge = Math.max(0.001f, Math.min(s.edgeWidth, maxR));
        float minSide = Math.min(width, height);
        float refractionValue = Math.signum(s.refraction) * Math.min(Math.abs(s.refraction), minSide);

        new Matrix4f().setOrtho(0f, scW, scH, 0f, -1f, 1f).mul(pose).get(MATRIX);

        GL20.glUseProgram(program);
        GL20.glUniformMatrix4fv(uMvp, false, MATRIX);
        GL20.glUniform4f(uRect, x, y, width, height);
        GL20.glUniform2f(uSize, width, height);
        GL20.glUniform4f(uRadius, clamp(radius.x(), 0f, maxR), clamp(radius.y(), 0f, maxR), clamp(radius.z(), 0f, maxR), clamp(radius.w(), 0f, maxR));
        GL20.glUniform2f(uScreen, fbW, fbH);
        GL20.glUniform1f(uPx, pxScale);
        GL20.glUniform4f(uRegion, 0.5f / fbW, 0.5f / fbH, 1f - 0.5f / fbW, 1f - 0.5f / fbH);
        GL20.glUniform1f(uRefraction, refractionValue);
        GL20.glUniform1f(uEdge, edge);
        GL20.glUniform1f(uDispersion, s.dispersion);
        GL20.glUniform1f(uBlur, s.blur);
        GL20.glUniform4f(uTint, s.tint.getRed() / 255f, s.tint.getGreen() / 255f, s.tint.getBlue() / 255f, s.tint.getAlpha() / 255f);
        GL20.glUniform1f(uHighlight, s.highlight);
        GL20.glUniform1f(uAlpha, s.alpha);
        GL20.glUniform1f(uEdgeOnly, s.edgeOnly ? 1f : 0f);
        GL20.glUniform1i(uScene, 0);

        GL30.glBindVertexArray(vao);
        GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);

        GL30.glBindVertexArray(prevVao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, prevArrayBuffer);
        GL20.glUseProgram(prevProgram);
        GlStateManager._bindTexture(prevTex);
        GlStateManager._activeTexture(prevActive);

        if (prevDepth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
        if (prevCull) RenderSystem.enableCull(); else RenderSystem.disableCull();
        if (prevBlend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
    }

    private static void init() {
        int prevVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int prevArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int prevActive = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

        int vs = compile(GL20.GL_VERTEX_SHADER, read(VERTEX));
        int fs = compile(GL20.GL_FRAGMENT_SHADER, read(FRAGMENT));

        program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vs);
        GL20.glAttachShader(program, fs);
        GL20.glBindAttribLocation(program, 0, "Position");
        GL20.glLinkProgram(program);
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
            throw new RuntimeException("Refraction link error: " + GL20.glGetProgramInfoLog(program, 4096));
        }
        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);

        uMvp = GL20.glGetUniformLocation(program, "Mvp");
        uRect = GL20.glGetUniformLocation(program, "Rect");
        uSize = GL20.glGetUniformLocation(program, "Size");
        uRadius = GL20.glGetUniformLocation(program, "Radius");
        uScreen = GL20.glGetUniformLocation(program, "ScreenSize");
        uPx = GL20.glGetUniformLocation(program, "PxScale");
        uRegion = GL20.glGetUniformLocation(program, "Region");
        uRefraction = GL20.glGetUniformLocation(program, "Refraction");
        uEdge = GL20.glGetUniformLocation(program, "EdgeWidth");
        uDispersion = GL20.glGetUniformLocation(program, "Dispersion");
        uBlur = GL20.glGetUniformLocation(program, "Blur");
        uTint = GL20.glGetUniformLocation(program, "Tint");
        uHighlight = GL20.glGetUniformLocation(program, "Highlight");
        uAlpha = GL20.glGetUniformLocation(program, "Alpha");
        uEdgeOnly = GL20.glGetUniformLocation(program, "EdgeOnly");
        uScene = GL20.glGetUniformLocation(program, "Scene");

        FloatBuffer quad = BufferUtils.createFloatBuffer(8);
        quad.put(new float[]{0f, 0f, 0f, 1f, 1f, 0f, 1f, 1f}).flip();

        vao = GL30.glGenVertexArrays();
        vbo = GL15.glGenBuffers();
        GL30.glBindVertexArray(vao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, quad, GL15.GL_STATIC_DRAW);
        GL20.glEnableVertexAttribArray(0);
        GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 0, 0L);

        sceneTexture = GlStateManager._genTexture();
        GlStateManager._bindTexture(sceneTexture);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL13.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL13.GL_CLAMP_TO_EDGE);

        GL30.glBindVertexArray(prevVao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, prevArrayBuffer);
        GlStateManager._bindTexture(prevTex);
        GlStateManager._activeTexture(prevActive);
    }

    private static int compile(int type, String source) {
        int id = GL20.glCreateShader(type);
        GL20.glShaderSource(id, source);
        GL20.glCompileShader(id);
        if (GL20.glGetShaderi(id, GL20.GL_COMPILE_STATUS) == 0) {
            throw new RuntimeException("Refraction shader error: " + GL20.glGetShaderInfoLog(id, 4096));
        }
        return id;
    }

    private static String read(ResourceLocation location) {
        try (InputStream in = mc.getResourceManager().getResourceOrThrow(location).open()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
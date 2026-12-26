package betelgeise.hack.utils;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;

public class BlurUtil implements IMinecraft {

    private static final int MAX_LEVELS = 6;

    private static final String PASS_VERT = """
            #version 150
            out vec2 uv;
            void main() {
                vec2 p = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
                uv = p;
                gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
            }
            """;

    private static final String DOWN_FRAG = """
            #version 150
            in vec2 uv;
            uniform sampler2D uTex;
            uniform vec2 uHalfPixel;
            uniform float uOffset;
            out vec4 outColor;
            void main() {
                vec2 o = uHalfPixel * uOffset;
                vec3 sum = texture(uTex, uv).rgb * 4.0;
                sum += texture(uTex, uv - o).rgb;
                sum += texture(uTex, uv + o).rgb;
                sum += texture(uTex, uv + vec2(o.x, -o.y)).rgb;
                sum += texture(uTex, uv - vec2(o.x, -o.y)).rgb;
                outColor = vec4(sum / 8.0, 1.0);
            }
            """;

    private static final String UP_FRAG = """
            #version 150
            in vec2 uv;
            uniform sampler2D uTex;
            uniform vec2 uHalfPixel;
            uniform float uOffset;
            out vec4 outColor;
            void main() {
                vec2 o = uHalfPixel * uOffset;
                vec3 sum = texture(uTex, uv + vec2(-o.x * 2.0, 0.0)).rgb;
                sum += texture(uTex, uv + vec2(-o.x, o.y)).rgb * 2.0;
                sum += texture(uTex, uv + vec2(0.0, o.y * 2.0)).rgb;
                sum += texture(uTex, uv + vec2(o.x, o.y)).rgb * 2.0;
                sum += texture(uTex, uv + vec2(o.x * 2.0, 0.0)).rgb;
                sum += texture(uTex, uv + vec2(o.x, -o.y)).rgb * 2.0;
                sum += texture(uTex, uv + vec2(0.0, -o.y * 2.0)).rgb;
                sum += texture(uTex, uv + vec2(-o.x, -o.y)).rgb * 2.0;
                outColor = vec4(sum / 12.0, 1.0);
            }
            """;

    private static final String COMP_VERT = """
            #version 150
            uniform vec4 uRect;
            uniform vec2 uScreen;
            void main() {
                vec2 c = vec2(gl_VertexID & 1, (gl_VertexID >> 1) & 1);
                vec2 px = uRect.xy - 1.0 + c * (uRect.zw + 2.0);
                gl_Position = vec4(px / uScreen * 2.0 - 1.0, 0.0, 1.0);
            }
            """;

    private static final String COMP_FRAG = """
            #version 150
            uniform sampler2D uTex;
            uniform vec4 uRect;
            uniform vec2 uScreen;
            uniform float uRadius;
            uniform vec4 uColor;
            uniform float uDistort;
            uniform float uEdgeWidth;
            out vec4 outColor;
            void main() {
                vec2 hs = uRect.zw * 0.5;
                vec2 p = gl_FragCoord.xy - (uRect.xy + hs);
                float r = min(uRadius, min(hs.x, hs.y));
                vec2 q = abs(p) - hs + r;
                float d = min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
                float alpha = clamp(0.5 - d, 0.0, 1.0);
                if (alpha <= 0.0) discard;
                vec2 sp = gl_FragCoord.xy;
                if (uDistort > 0.0) {
                    float e = 1.0 - clamp(-d / max(uEdgeWidth, 1.0), 0.0, 1.0);
                    vec2 g;
                    if (q.x > 0.0 || q.y > 0.0) {
                        g = normalize(max(q, 0.0)) * sign(p);
                    } else {
                        g = q.x > q.y ? vec2(sign(p.x), 0.0) : vec2(0.0, sign(p.y));
                    }
                    sp -= g * e * e * uDistort;
                }
                vec3 rgb = texture(uTex, sp / uScreen).rgb;
                outColor = vec4(rgb * uColor.rgb, uColor.a * alpha);
            }
            """;

    private static final class Program {
        final int id;
        private final Map<String, Integer> locations = new HashMap<>();

        Program(String vert, String frag) {
            int v = compile(GL20.GL_VERTEX_SHADER, vert);
            int f = compile(GL20.GL_FRAGMENT_SHADER, frag);
            id = GL20.glCreateProgram();
            GL20.glAttachShader(id, v);
            GL20.glAttachShader(id, f);
            GL20.glLinkProgram(id);
            GL20.glDeleteShader(v);
            GL20.glDeleteShader(f);
            if (GL20.glGetProgrami(id, GL20.GL_LINK_STATUS) == 0) {
                throw new IllegalStateException(GL20.glGetProgramInfoLog(id));
            }
        }

        int loc(String name) {
            return locations.computeIfAbsent(name, k -> GL20.glGetUniformLocation(id, k));
        }
    }

    private static final class GlState {
        final int[] viewport = new int[4];
        final int[] colorMask = new int[4];
        boolean scissor, blend, depth, cull, stencil;
        int program, vao, texture, activeTexture, readFbo, drawFbo;
        int blendSrcRgb, blendDstRgb, blendSrcA, blendDstA;

        void save() {
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
            GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, colorMask);
            scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
            blend = GL11.glIsEnabled(GL11.GL_BLEND);
            depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
            cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
            stencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
            program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
            vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
            activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
            readFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            drawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            blendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
            blendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
            blendSrcA = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
            blendDstA = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            GL13.glActiveTexture(activeTexture);
        }

        void restore() {
            GL20.glUseProgram(program);
            GL30.glBindVertexArray(vao);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            GL13.glActiveTexture(activeTexture);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFbo);
            GL11.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            GL11.glColorMask(colorMask[0] != 0, colorMask[1] != 0, colorMask[2] != 0, colorMask[3] != 0);
            GL14.glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcA, blendDstA);
            setEnabled(GL11.GL_SCISSOR_TEST, scissor);
            setEnabled(GL11.GL_BLEND, blend);
            setEnabled(GL11.GL_DEPTH_TEST, depth);
            setEnabled(GL11.GL_CULL_FACE, cull);
            setEnabled(GL11.GL_STENCIL_TEST, stencil);
        }
    }

    private static final GlState STATE = new GlState();
    private static final float[] RECT = new float[5];
    private static final Vector3f TMP_A = new Vector3f();
    private static final Vector3f TMP_B = new Vector3f();

    private static Program downProgram, upProgram, compProgram;
    private static int emptyVao = 0;
    private static boolean failed = false;

    private static final RenderTarget[] levels = new RenderTarget[MAX_LEVELS];
    private static RenderTarget originalBuffer = null;
    private static int cachedW = -1, cachedH = -1;

    private static void setEnabled(int cap, boolean value) {
        if (value) GL11.glEnable(cap); else GL11.glDisable(cap);
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
            throw new IllegalStateException(GL20.glGetShaderInfoLog(shader));
        }
        return shader;
    }

    private static boolean init() {
        if (failed) return false;
        if (compProgram != null) return true;
        try {
            downProgram = new Program(PASS_VERT, DOWN_FRAG);
            upProgram = new Program(PASS_VERT, UP_FRAG);
            compProgram = new Program(COMP_VERT, COMP_FRAG);
            emptyVao = GL30.glGenVertexArrays();
            return true;
        } catch (RuntimeException e) {
            failed = true;
            e.printStackTrace();
            return false;
        }
    }

    private static void ensureBuffers() {
        RenderTarget main = mc.getMainRenderTarget();
        int w = main.width;
        int h = main.height;
        if (originalBuffer != null && cachedW == w && cachedH == h) return;

        for (int i = 0; i < MAX_LEVELS; i++) {
            if (levels[i] != null) levels[i].destroyBuffers();
        }
        if (originalBuffer != null) originalBuffer.destroyBuffers();

        for (int i = 0; i < MAX_LEVELS; i++) {
            int div = 1 << (i + 1);
            int lw = Math.max(1, (int) Math.ceil(w / (double) div));
            int lh = Math.max(1, (int) Math.ceil(h / (double) div));
            levels[i] = new TextureTarget(lw, lh, false);
            levels[i].setFilterMode(GL11.GL_LINEAR);
        }
        originalBuffer = new TextureTarget(w, h, false);
        originalBuffer.setFilterMode(GL11.GL_LINEAR);
        cachedW = w;
        cachedH = h;
    }

    private static void pass(Program program, int srcTex, int srcW, int srcH, RenderTarget dst, float offset) {
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, dst.frameBufferId);
        GL11.glViewport(0, 0, dst.width, dst.height);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, srcTex);
        GL20.glUniform1i(program.loc("uTex"), 0);
        GL20.glUniform2f(program.loc("uHalfPixel"), 0.5f / srcW, 0.5f / srcH);
        GL20.glUniform1f(program.loc("uOffset"), offset);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
    }

    private static boolean blurScreen(float radius, boolean captureOriginal) {
        if (!init()) return false;
        ensureBuffers();

        RenderTarget main = mc.getMainRenderTarget();
        int screenW = main.width;
        int screenH = main.height;

        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        GL11.glColorMask(true, true, true, true);

        if (captureOriginal) {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, originalBuffer.frameBufferId);
            GL30.glBlitFramebuffer(0, 0, screenW, screenH, 0, 0, screenW, screenH,
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        }

        int iter = (int) Math.ceil(Math.log(Math.max(radius, 1f)) / Math.log(2.0)) - 1;
        iter = Math.max(2, Math.min(MAX_LEVELS, iter));
        float offset = Math.max(0.5f, Math.min(radius / (1 << iter), 4f));

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, levels[0].frameBufferId);
        GL30.glBlitFramebuffer(0, 0, screenW, screenH, 0, 0, levels[0].width, levels[0].height,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);

        GL30.glBindVertexArray(emptyVao);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);

        GL20.glUseProgram(downProgram.id);
        for (int i = 1; i < iter; i++) {
            RenderTarget src = levels[i - 1];
            pass(downProgram, src.getColorTextureId(), src.width, src.height, levels[i], offset);
        }

        GL20.glUseProgram(upProgram.id);
        for (int i = iter - 1; i >= 1; i--) {
            RenderTarget src = levels[i];
            pass(upProgram, src.getColorTextureId(), src.width, src.height, levels[i - 1], offset);
        }

        return true;
    }

    private static void drawComposite(int tex, float px, float py, float pw, float ph,
                                      float radius, Color color, float distort, float edgeWidth) {
        RenderTarget main = mc.getMainRenderTarget();

        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, main.frameBufferId);
        GL11.glViewport(0, 0, main.width, main.height);
        setEnabled(GL11.GL_SCISSOR_TEST, STATE.scissor);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glColorMask(true, true, true, true);
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

        GL20.glUseProgram(compProgram.id);
        GL30.glBindVertexArray(emptyVao);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);

        GL20.glUniform1i(compProgram.loc("uTex"), 0);
        GL20.glUniform4f(compProgram.loc("uRect"), px, py, pw, ph);
        GL20.glUniform2f(compProgram.loc("uScreen"), main.width, main.height);
        GL20.glUniform1f(compProgram.loc("uRadius"), radius);
        GL20.glUniform4f(compProgram.loc("uColor"),
                color.getRed() / 255f, color.getGreen() / 255f,
                color.getBlue() / 255f, color.getAlpha() / 255f);
        GL20.glUniform1f(compProgram.loc("uDistort"), distort);
        GL20.glUniform1f(compProgram.loc("uEdgeWidth"), edgeWidth);

        GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);
    }

    private static void toPixels(GuiGraphics gg, float x, float y, float w, float h) {
        Matrix4f m = gg.pose.last().pose();
        m.transformPosition(x, y, 0f, TMP_A);
        m.transformPosition(x + w, y + h, 0f, TMP_B);
        double scale = mc.getWindow().getGuiScale();
        float screenH = mc.getMainRenderTarget().height;
        float minX = Math.min(TMP_A.x, TMP_B.x);
        float maxX = Math.max(TMP_A.x, TMP_B.x);
        float minY = Math.min(TMP_A.y, TMP_B.y);
        float maxY = Math.max(TMP_A.y, TMP_B.y);
        RECT[0] = (float) (minX * scale);
        RECT[1] = (float) (screenH - maxY * scale);
        RECT[2] = (float) ((maxX - minX) * scale);
        RECT[3] = (float) ((maxY - minY) * scale);
        RECT[4] = w > 0f ? (float) ((maxX - minX) / w * scale) : (float) scale;
    }

    public static void drawBlur(float x, float y, float width, float height, float radius) {
        STATE.save();
        try {
            if (!blurScreen(radius, false)) return;
            double scale = mc.getWindow().getGuiScale();
            float screenH = mc.getMainRenderTarget().height;
            float px = (float) (x * scale);
            float py = (float) (screenH - (y + height) * scale);
            float pw = (float) (width * scale);
            float ph = (float) (height * scale);
            drawComposite(levels[0].getColorTextureId(), px, py, pw, ph, 0f, Color.WHITE, 0f, 0f);
        } finally {
            STATE.restore();
        }
    }

    public static void drawRoundedBlur(GuiGraphics gg,
                                       float x, float y, float w, float h,
                                       float cornerRadius, float blurRadius,
                                       Color color) {
        gg.flush();
        STATE.save();
        try {
            if (!blurScreen(blurRadius, false)) return;
            toPixels(gg, x, y, w, h);
            drawComposite(levels[0].getColorTextureId(),
                    RECT[0], RECT[1], RECT[2], RECT[3],
                    cornerRadius * RECT[4], color, 0f, 0f);
        } finally {
            STATE.restore();
        }
    }

    public static void drawRoundedBlurOutline(GuiGraphics gg,
                                              float x, float y, float w, float h,
                                              float cornerRadius, float thickness,
                                              float blurRadius, Color color,
                                              boolean distortReflection) {
        if (thickness <= 0f) return;
        gg.flush();
        STATE.save();
        try {
            if (!blurScreen(blurRadius, true)) return;
            int blurTex = levels[0].getColorTextureId();

            toPixels(gg, x, y, w, h);
            drawComposite(blurTex, RECT[0], RECT[1], RECT[2], RECT[3],
                    cornerRadius * RECT[4], color, 0f, 0f);

            toPixels(gg, x - thickness, y - thickness, w + thickness * 2f, h + thickness * 2f);
            float thicknessPx = thickness * RECT[4];
            float distort = distortReflection ? thicknessPx * 2.2f : 0f;
            drawComposite(blurTex, RECT[0], RECT[1], RECT[2], RECT[3],
                    (cornerRadius + thickness) * RECT[4], color, distort, thicknessPx);

            float ir = Math.max(cornerRadius * 0.5f, cornerRadius - thickness);
            toPixels(gg, x + thickness, y + thickness, w - thickness * 2f, h - thickness * 2f);
            drawComposite(originalBuffer.getColorTextureId(), RECT[0], RECT[1], RECT[2], RECT[3],
                    ir * RECT[4], color, 0f, 0f);
        } finally {
            STATE.restore();
        }
    }
}
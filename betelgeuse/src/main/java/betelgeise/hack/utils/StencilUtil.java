package betelgeise.hack.utils;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.List;

import static org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT;
import static org.lwjgl.opengl.GL11.GL_NEAREST;
import static org.lwjgl.opengl.GL11.GL_SCISSOR_BOX;
import static org.lwjgl.opengl.GL11.GL_SCISSOR_TEST;
import static org.lwjgl.opengl.GL11.glDisable;
import static org.lwjgl.opengl.GL11.glEnable;
import static org.lwjgl.opengl.GL11.glGetInteger;
import static org.lwjgl.opengl.GL11.glGetIntegerv;
import static org.lwjgl.opengl.GL11.glIsEnabled;
import static org.lwjgl.opengl.GL11.glScissor;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL13.GL_TEXTURE1;
import static org.lwjgl.opengl.GL14.GL_FUNC_ADD;
import static org.lwjgl.opengl.GL14.GL_MAX;
import static org.lwjgl.opengl.GL20.glBlendEquationSeparate;
import static org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER;
import static org.lwjgl.opengl.GL30.GL_FRAMEBUFFER;
import static org.lwjgl.opengl.GL30.GL_FRAMEBUFFER_BINDING;
import static org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER;
import static org.lwjgl.opengl.GL30.glBindFramebuffer;
import static org.lwjgl.opengl.GL30.glBlitFramebuffer;

public class StencilUtil {

    static Minecraft mc = Minecraft.getInstance();

    private static final List<Layer> layers = new ArrayList<>();
    private static int depth = 0;
    private static ShaderUtil shader;

    private static int stencilBufferOld = 0;
    private static int stencilWidthOld, stencilHeightOld;

    private static final class Layer {
        private TextureTarget mask;
        private TextureTarget background;
        private boolean reading;
        private int ref;
        private int x0, y0, x1, y1;
        private boolean hadScissor;
        private final int[] box = new int[4];
    }

    public static void initStencilToWrite() {
        flush();
        if (depth == layers.size()) {
            layers.add(new Layer());
        }
        Layer layer = layers.get(depth++);
        layer.reading = false;
        layer.x0 = layer.y0 = Integer.MAX_VALUE;
        layer.x1 = layer.y1 = Integer.MIN_VALUE;
        layer.hadScissor = glIsEnabled(GL_SCISSOR_TEST);
        glGetIntegerv(GL_SCISSOR_BOX, layer.box);
        glDisable(GL_SCISSOR_TEST);
        layer.mask = prepare(layer.mask);
        layer.background = prepare(layer.background);
        layer.mask.setClearColor(0, 0, 0, 0);
        layer.mask.clear();
        layer.mask.bindWrite(false);
        glBlendEquationSeparate(GL_FUNC_ADD, GL_MAX);
    }

    public static void readStencilBuffer(int ref) {
        if (depth == 0) {
            return;
        }
        flush();
        glBlendEquationSeparate(GL_FUNC_ADD, GL_FUNC_ADD);
        Layer layer = layers.get(depth - 1);
        layer.ref = ref;
        layer.reading = true;
        RenderTarget main = mc.getMainRenderTarget();
        if (layer.x0 > layer.x1) {
            layer.x0 = 0;
            layer.y0 = 0;
            layer.x1 = main.width;
            layer.y1 = main.height;
        }
        intersect(layer, 0, 0, main.width, main.height);
        Layer outer = clipLayer(depth - 1);
        if (outer != null) {
            intersect(layer, outer.x0, outer.y0, outer.x1, outer.y1);
        }
        if (layer.hadScissor) {
            intersect(layer, layer.box[0], layer.box[1], layer.box[0] + layer.box[2], layer.box[1] + layer.box[3]);
        }
        glBindFramebuffer(GL_READ_FRAMEBUFFER, main.frameBufferId);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, layer.background.frameBufferId);
        glBlitFramebuffer(layer.x0, layer.y0, layer.x1, layer.y1, layer.x0, layer.y0, layer.x1, layer.y1, GL_COLOR_BUFFER_BIT, GL_NEAREST);
        glBindFramebuffer(GL_FRAMEBUFFER, main.frameBufferId);
        applyScissor(layer);
    }

    public static void uninitStencilBuffer() {
        if (depth == 0) {
            return;
        }
        flush();
        glBlendEquationSeparate(GL_FUNC_ADD, GL_FUNC_ADD);
        Layer layer = layers.get(--depth);
        mc.getMainRenderTarget().bindWrite(false);
        if (layer.reading) {
            composite(layer);
        }
        applyScissor(layer);
        if (depth > 0 && !layers.get(depth - 1).reading) {
            layers.get(depth - 1).mask.bindWrite(false);
            glBlendEquationSeparate(GL_FUNC_ADD, GL_MAX);
        }
    }

    public static void checkSetupFBOOld(RenderTarget target) {
        if (target != null) {
            setupFBOOld(target);
        }
    }

    public static void setupFBOOld(RenderTarget target) {
        if (stencilBufferOld == 0 || stencilWidthOld != target.width || stencilHeightOld != target.height) {
            if (stencilBufferOld != 0) {
                GL30.glDeleteRenderbuffers(stencilBufferOld);
            }
            stencilBufferOld = GL30.glGenRenderbuffers();
            stencilWidthOld = target.width;
            stencilHeightOld = target.height;
            GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, stencilBufferOld);
            GL30.glRenderbufferStorage(GL30.GL_RENDERBUFFER, GL30.GL_DEPTH24_STENCIL8, stencilWidthOld, stencilHeightOld);
            GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, 0);
        }
        GL30.glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL30.GL_DEPTH_STENCIL_ATTACHMENT, GL30.GL_RENDERBUFFER, stencilBufferOld);
    }

    public static void initStencilToWriteOld() {
        flush();
        RenderTarget main = mc.getMainRenderTarget();
        main.bindWrite(false);
        checkSetupFBOOld(main);
        RenderSystem.depthMask(true);
        GL11.glStencilMask(0xFF);
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_STENCIL_BUFFER_BIT);
        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glStencilFunc(GL11.GL_ALWAYS, 1, 1);
        GL11.glStencilOp(GL11.GL_REPLACE, GL11.GL_REPLACE, GL11.GL_REPLACE);
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.depthMask(false);
    }

    public static void readStencilBufferOld(int ref) {
        flush();
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.depthMask(true);
        GL11.glStencilFunc(GL11.GL_EQUAL, ref, 1);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
    }

    public static void uninitStencilBufferOld() {
        flush();
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        RenderTarget main = mc.getMainRenderTarget();
        main.bindWrite(false);
        GL30.glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL30.GL_DEPTH_STENCIL_ATTACHMENT, GL30.GL_RENDERBUFFER, 0);
        GL30.glFramebufferTexture2D(GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, main.getDepthTextureId(), 0);
    }

    private static void composite(Layer layer) {
        if (shader == null) {
            shader = new ShaderUtil("""
                    uniform sampler2D textureIn, maskIn;
                    uniform vec2 screenSize;
                    uniform int outside;

                    void main() {
                        vec2 uv = gl_FragCoord.xy / screenSize;
                        float coverage = texture(maskIn, uv).a;
                        float restore = outside == 1 ? coverage : 1.0 - coverage;
                        if (restore <= 0.0) discard;
                        fragColor = vec4(texture(textureIn, uv).rgb, restore);
                    }
                    """, true);
        }
        Window window = mc.getWindow();

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.colorMask(true, true, true, false);
        RenderSystem.activeTexture(GL_TEXTURE1);
        RenderSystem.bindTexture(layer.mask.getColorTextureId());
        RenderSystem.activeTexture(GL_TEXTURE0);
        RenderSystem.bindTexture(layer.background.getColorTextureId());

        shader.init();
        shader.setUniformi("textureIn", 0);
        shader.setUniformi("maskIn", 1);
        shader.setUniformi("outside", layer.ref == 0 ? 1 : 0);
        shader.setUniformf("screenSize", window.getWidth(), window.getHeight());
        scissor(layer);
        ShaderUtil.drawQuads(0, 0, window.getGuiScaledWidth(), window.getGuiScaledHeight());
        shader.unload();

        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
    }

    private static void applyScissor(Layer layer) {
        if (clipLayer(depth) != null) {
            restoreState();
        } else if (layer.hadScissor) {
            glEnable(GL_SCISSOR_TEST);
            glScissor(layer.box[0], layer.box[1], layer.box[2], layer.box[3]);
        } else {
            glDisable(GL_SCISSOR_TEST);
        }
    }

    private static Layer clipLayer(int count) {
        for (int i = count - 1; i >= 0; i--) {
            Layer layer = layers.get(i);
            if (layer.reading && layer.ref != 0) {
                return layer;
            }
        }
        return null;
    }

    private static void intersect(Layer layer, int x0, int y0, int x1, int y1) {
        layer.x0 = Math.max(layer.x0, x0);
        layer.y0 = Math.max(layer.y0, y0);
        layer.x1 = Math.max(layer.x0, Math.min(layer.x1, x1));
        layer.y1 = Math.max(layer.y0, Math.min(layer.y1, y1));
    }

    private static void scissor(Layer layer) {
        glEnable(GL_SCISSOR_TEST);
        glScissor(layer.x0, layer.y0, layer.x1 - layer.x0, layer.y1 - layer.y0);
    }

    private static TextureTarget prepare(TextureTarget target) {
        RenderTarget main = mc.getMainRenderTarget();
        if (target == null) {
            return new TextureTarget(main.width, main.height, false);
        }
        if (target.width != main.width || target.height != main.height) {
            target.resize(main.width, main.height);
        }
        return target;
    }

    private static void flush() {
        mc.renderBuffers().bufferSource().endBatch();
    }

    public static void checkSetupFBO(RenderTarget renderTarget) {
    }

    public static boolean isWriting() {
        return depth > 0 && !layers.get(depth - 1).reading;
    }

    public static boolean isReading() {
        return false;
    }

    public static void captureMaskRect(float x, float y, float w, float h) {
        if (!isWriting()) {
            return;
        }
        Layer layer = layers.get(depth - 1);
        layer.x0 = Math.min(layer.x0, (int) Math.floor(x) - 8);
        layer.y0 = Math.min(layer.y0, (int) Math.floor(y) - 8);
        layer.x1 = Math.max(layer.x1, (int) Math.ceil(x + w) + 8);
        layer.y1 = Math.max(layer.y1, (int) Math.ceil(y + h) + 8);
    }

    public static void captureMaskRadius(float r) {
    }

    public static void applyClipUniforms(ShaderUtil shader) {
    }

    public static void suspend() {
        if (clipLayer(depth) != null) {
            glDisable(GL_SCISSOR_TEST);
        }
    }

    public static void restoreState() {
        Layer layer = clipLayer(depth);
        if (layer == null) {
            return;
        }
        if (glGetInteger(GL_FRAMEBUFFER_BINDING) == mc.getMainRenderTarget().frameBufferId) {
            scissor(layer);
        } else {
            glDisable(GL_SCISSOR_TEST);
        }
    }
}
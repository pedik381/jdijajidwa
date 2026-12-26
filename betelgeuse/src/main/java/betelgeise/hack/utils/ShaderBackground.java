package betelgeise.hack.utils;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.awt.Color;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class ShaderBackground {
    private int programId = -1;
    private int vaoId = -1;
    private int vboId = -1;

    private int timeUniform = -1;
    private int resolutionUniform = -1;
    private int mouseUniform = -1;
    private int color1Uniform = -1;
    private int color2Uniform = -1;

    public ShaderBackground(ResourceLocation vertPath, ResourceLocation fragPath) {
        String vertSrc = readResource(vertPath);
        String fragSrc = readResource(fragPath);

        if (vertSrc.isEmpty() || fragSrc.isEmpty()) {
            System.err.println("[Betelgeise] Ошибка: шейдеры не найдены в assets!");
            return;
        }

        int vertShader = compileShader(GL20.GL_VERTEX_SHADER, vertSrc);
        int fragShader = compileShader(GL20.GL_FRAGMENT_SHADER, fragSrc);

        if (vertShader == 0 || fragShader == 0) return;

        programId = GL20.glCreateProgram();
        GL20.glAttachShader(programId, vertShader);
        GL20.glAttachShader(programId, fragShader);
        GL20.glLinkProgram(programId);

        if (GL20.glGetProgrami(programId, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            System.err.println("[Betelgeise Link Error]: " + GL20.glGetProgramInfoLog(programId, 1024));
            programId = -1;
            return;
        }

        timeUniform = GL20.glGetUniformLocation(programId, "time");
        resolutionUniform = GL20.glGetUniformLocation(programId, "resolution");
        mouseUniform = GL20.glGetUniformLocation(programId, "mouse");
        color1Uniform = GL20.glGetUniformLocation(programId, "color1");
        color2Uniform = GL20.glGetUniformLocation(programId, "color2");

        setupQuad();
    }

    private void setupQuad() {
        float[] vertices = {
            -1.0f, -1.0f,
             1.0f, -1.0f,
            -1.0f,  1.0f,
             1.0f,  1.0f
        };

        vaoId = GL30.glGenVertexArrays();
        vboId = GL15.glGenBuffers();

        GL30.glBindVertexArray(vaoId);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vboId);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vertices, GL15.GL_STATIC_DRAW);

        GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 0, 0);
        GL20.glEnableVertexAttribArray(0);

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL30.glBindVertexArray(0);
    }

    public void render(float time, float mouseX, float mouseY, Color c1, Color c2) {
        if (programId == -1 || vaoId == -1) return;
        Minecraft mc = Minecraft.getInstance();
        float width = (float) mc.getWindow().getWidth();
        float height = (float) mc.getWindow().getHeight();
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        GL20.glUseProgram(programId);
        if (timeUniform != -1) GL20.glUniform1f(timeUniform, time);
        if (resolutionUniform != -1) GL20.glUniform2f(resolutionUniform, width, height);
        if (mouseUniform != -1) GL20.glUniform2f(mouseUniform, mouseX, mouseY);
        if (color1Uniform != -1) GL20.glUniform3f(color1Uniform, c1.getRed() / 255f, c1.getGreen() / 255f, c1.getBlue() / 255f);
        if (color2Uniform != -1) GL20.glUniform3f(color2Uniform, c2.getRed() / 255f, c2.getGreen() / 255f, c2.getBlue() / 255f);
        GL30.glBindVertexArray(vaoId);
        GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);
        GL30.glBindVertexArray(0);
        GL20.glUseProgram(0);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    private String readResource(ResourceLocation location) {
        try (InputStream stream = Minecraft.getInstance().getResourceManager().open(location)) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    private int compileShader(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            System.err.println("[Shader Compile Error]: " + GL20.glGetShaderInfoLog(shader, 1024));
            return 0;
        }
        return shader;
    }
}
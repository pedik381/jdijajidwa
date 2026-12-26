package betelgeise.hack.utils;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

public class SUtil {
    private final int programId;
    private final int timeUniform;
    private final int resolutionUniform;

    public SUtil(String vertCode, String fragCode) {
        int vert = compileShader(GL20.GL_VERTEX_SHADER, vertCode);
        int frag = compileShader(GL20.GL_FRAGMENT_SHADER, fragCode);

        programId = GL20.glCreateProgram();
        GL20.glAttachShader(programId, vert);
        GL20.glAttachShader(programId, frag);
        GL20.glLinkProgram(programId);

        timeUniform = GL20.glGetUniformLocation(programId, "u_time");
        resolutionUniform = GL20.glGetUniformLocation(programId, "u_resolution");
    }

    private int compileShader(int type, String code) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, code);
        GL20.glCompileShader(shader);
        return shader;
    }

    public void use(float width, float height, float time) {
        GL20.glUseProgram(programId);
        GL20.glUniform2f(resolutionUniform, width, height);
        GL20.glUniform1f(timeUniform, time);
    }

    public void detach() {
        GL20.glUseProgram(0);
    }
}
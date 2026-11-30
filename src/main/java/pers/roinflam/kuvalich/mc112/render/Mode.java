package pers.roinflam.kuvalich.mc112.render;

import org.lwjgl.opengl.GL11;

/** 1.20.1 {@code VertexFormat.Mode} 的同名替身，值是 1.12.2 {@code BufferBuilder.begin} 要的 GL 图元。 */
public enum Mode {
    LINES(GL11.GL_LINES),
    LINE_STRIP(GL11.GL_LINE_STRIP),
    DEBUG_LINES(GL11.GL_LINES),
    DEBUG_LINE_STRIP(GL11.GL_LINE_STRIP),
    TRIANGLES(GL11.GL_TRIANGLES),
    TRIANGLE_STRIP(GL11.GL_TRIANGLE_STRIP),
    TRIANGLE_FAN(GL11.GL_TRIANGLE_FAN),
    QUADS(GL11.GL_QUADS);

    public final int glMode;

    Mode(int glMode) {
        this.glMode = glMode;
    }
}

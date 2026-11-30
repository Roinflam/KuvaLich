package pers.roinflam.kuvalich.mc112.render;

/**
 * 1.20.1 {@code VertexSorting} 的同名占位：{@code RenderSystem.setProjectionMatrix} 的第二个参数。
 * 1.12.2 不在上传时排序半透明顶点，这个值不起作用，要排序的调用点照 1.20.1 自己排。
 */
public enum VertexSorting {
    ORTHOGRAPHIC_Z,
    DISTANCE_TO_ORIGIN
}

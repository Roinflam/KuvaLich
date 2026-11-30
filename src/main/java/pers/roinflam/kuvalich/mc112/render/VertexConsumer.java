package pers.roinflam.kuvalich.mc112.render;

import pers.roinflam.kuvalich.mc112.math.Matrix3f;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;

/**
 * 1.20.1 {@code VertexConsumer} 的同名替身。各元素可以按任意先后调，{@link #endVertex()} 时按格式里元素的先后写出；
 * 格式里没有的元素（比如往 POSITION_COLOR 里写 {@code uv2}）直接丢掉，和 1.20.1 一样不报错。
 * 带矩阵的两个重载在 CPU 上先乘好再存。
 */
public interface VertexConsumer {

    VertexConsumer vertex(double x, double y, double z);

    VertexConsumer color(int r, int g, int b, int a);

    VertexConsumer uv(float u, float v);

    VertexConsumer overlayCoords(int u, int v);

    VertexConsumer uv2(int u, int v);

    VertexConsumer normal(float x, float y, float z);

    void endVertex();

    default VertexConsumer color(float r, float g, float b, float a) {
        return color((int) (r * 255.0F), (int) (g * 255.0F), (int) (b * 255.0F), (int) (a * 255.0F));
    }

    default VertexConsumer color(int argb) {
        return color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24);
    }

    default VertexConsumer overlayCoords(int packed) {
        return overlayCoords(packed & 0xFFFF, packed >> 16 & 0xFFFF);
    }

    /** 1.20.1 的打包光照：低 16 位方块光、高 16 位天空光。 */
    default VertexConsumer uv2(int packed) {
        return uv2(packed & 0xFFFF, packed >> 16 & 0xFFFF);
    }

    default VertexConsumer vertex(Matrix4f m, float x, float y, float z) {
        float tx = m.m00() * x + m.m10() * y + m.m20() * z + m.m30();
        float ty = m.m01() * x + m.m11() * y + m.m21() * z + m.m31();
        float tz = m.m02() * x + m.m12() * y + m.m22() * z + m.m32();
        return vertex(tx, ty, tz);
    }

    default VertexConsumer normal(Matrix3f m, float x, float y, float z) {
        float tx = m.m00() * x + m.m10() * y + m.m20() * z;
        float ty = m.m01() * x + m.m11() * y + m.m21() * z;
        float tz = m.m02() * x + m.m12() * y + m.m22() * z;
        return normal(tx, ty, tz);
    }

    /** 1.20.1 的一次写完整个顶点（实体格式那一套）。 */
    default void vertex(float x, float y, float z, float r, float g, float b, float a, float u, float v,
                        int overlay, int light, float nx, float ny, float nz) {
        vertex(x, y, z);
        color(r, g, b, a);
        uv(u, v);
        overlayCoords(overlay);
        uv2(light);
        normal(nx, ny, nz);
        endVertex();
    }
}

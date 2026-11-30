/*
 * The MIT License
 *
 * Copyright (c) 2015-2022 Richard Greenlees
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package pers.roinflam.kuvalich.mc112.math;

import java.nio.FloatBuffer;

// JOML 1.10.5 org.joml.Matrix4f 里本模组用到的部分；列主序，字段名 mCR（列、行）。
// 原版按矩阵性质（单位、仿射、纯平移）走的快速分支没带，一律走通用算法，结果相同。
public class Matrix4f {

    private float m00, m01, m02, m03;
    private float m10, m11, m12, m13;
    private float m20, m21, m22, m23;
    private float m30, m31, m32, m33;

    public Matrix4f() {
        m00 = 1.0f;
        m11 = 1.0f;
        m22 = 1.0f;
        m33 = 1.0f;
    }

    public Matrix4f(Matrix4f mat) {
        set(mat);
    }

    public Matrix4f(Matrix3f mat) {
        set(mat);
    }

    public Matrix4f(float m00, float m01, float m02, float m03,
                    float m10, float m11, float m12, float m13,
                    float m20, float m21, float m22, float m23,
                    float m30, float m31, float m32, float m33) {
        set(m00, m01, m02, m03, m10, m11, m12, m13, m20, m21, m22, m23, m30, m31, m32, m33);
    }

    public float m00() {
        return m00;
    }

    public float m01() {
        return m01;
    }

    public float m02() {
        return m02;
    }

    public float m03() {
        return m03;
    }

    public float m10() {
        return m10;
    }

    public float m11() {
        return m11;
    }

    public float m12() {
        return m12;
    }

    public float m13() {
        return m13;
    }

    public float m20() {
        return m20;
    }

    public float m21() {
        return m21;
    }

    public float m22() {
        return m22;
    }

    public float m23() {
        return m23;
    }

    public float m30() {
        return m30;
    }

    public float m31() {
        return m31;
    }

    public float m32() {
        return m32;
    }

    public float m33() {
        return m33;
    }

    public Matrix4f m00(float v) {
        m00 = v;
        return this;
    }

    public Matrix4f m01(float v) {
        m01 = v;
        return this;
    }

    public Matrix4f m02(float v) {
        m02 = v;
        return this;
    }

    public Matrix4f m03(float v) {
        m03 = v;
        return this;
    }

    public Matrix4f m10(float v) {
        m10 = v;
        return this;
    }

    public Matrix4f m11(float v) {
        m11 = v;
        return this;
    }

    public Matrix4f m12(float v) {
        m12 = v;
        return this;
    }

    public Matrix4f m13(float v) {
        m13 = v;
        return this;
    }

    public Matrix4f m20(float v) {
        m20 = v;
        return this;
    }

    public Matrix4f m21(float v) {
        m21 = v;
        return this;
    }

    public Matrix4f m22(float v) {
        m22 = v;
        return this;
    }

    public Matrix4f m23(float v) {
        m23 = v;
        return this;
    }

    public Matrix4f m30(float v) {
        m30 = v;
        return this;
    }

    public Matrix4f m31(float v) {
        m31 = v;
        return this;
    }

    public Matrix4f m32(float v) {
        m32 = v;
        return this;
    }

    public Matrix4f m33(float v) {
        m33 = v;
        return this;
    }

    public Matrix4f set(float m00, float m01, float m02, float m03,
                        float m10, float m11, float m12, float m13,
                        float m20, float m21, float m22, float m23,
                        float m30, float m31, float m32, float m33) {
        this.m00 = m00;
        this.m01 = m01;
        this.m02 = m02;
        this.m03 = m03;
        this.m10 = m10;
        this.m11 = m11;
        this.m12 = m12;
        this.m13 = m13;
        this.m20 = m20;
        this.m21 = m21;
        this.m22 = m22;
        this.m23 = m23;
        this.m30 = m30;
        this.m31 = m31;
        this.m32 = m32;
        this.m33 = m33;
        return this;
    }

    public Matrix4f set(Matrix4f m) {
        return set(m.m00, m.m01, m.m02, m.m03, m.m10, m.m11, m.m12, m.m13,
                m.m20, m.m21, m.m22, m.m23, m.m30, m.m31, m.m32, m.m33);
    }

    public Matrix4f set(Matrix3f m) {
        return set(m.m00, m.m01, m.m02, 0, m.m10, m.m11, m.m12, 0, m.m20, m.m21, m.m22, 0, 0, 0, 0, 1);
    }

    public Matrix4f set(Quaternionf q) {
        return rotation(q);
    }

    public Matrix4f set(float[] m) {
        return set(m, 0);
    }

    public Matrix4f set(float[] m, int off) {
        return set(m[off], m[off + 1], m[off + 2], m[off + 3], m[off + 4], m[off + 5], m[off + 6], m[off + 7],
                m[off + 8], m[off + 9], m[off + 10], m[off + 11], m[off + 12], m[off + 13], m[off + 14], m[off + 15]);
    }

    public Matrix4f set(FloatBuffer buffer) {
        int p = buffer.position();
        return set(buffer.get(p), buffer.get(p + 1), buffer.get(p + 2), buffer.get(p + 3),
                buffer.get(p + 4), buffer.get(p + 5), buffer.get(p + 6), buffer.get(p + 7),
                buffer.get(p + 8), buffer.get(p + 9), buffer.get(p + 10), buffer.get(p + 11),
                buffer.get(p + 12), buffer.get(p + 13), buffer.get(p + 14), buffer.get(p + 15));
    }

    // 和 JOML 一样按列主序写，不动缓冲的 position，正好给 glMultMatrix / glLoadMatrix
    public FloatBuffer get(FloatBuffer buffer) {
        int p = buffer.position();
        buffer.put(p, m00).put(p + 1, m01).put(p + 2, m02).put(p + 3, m03)
                .put(p + 4, m10).put(p + 5, m11).put(p + 6, m12).put(p + 7, m13)
                .put(p + 8, m20).put(p + 9, m21).put(p + 10, m22).put(p + 11, m23)
                .put(p + 12, m30).put(p + 13, m31).put(p + 14, m32).put(p + 15, m33);
        return buffer;
    }

    public float[] get(float[] arr) {
        return get(arr, 0);
    }

    public float[] get(float[] arr, int offset) {
        arr[offset] = m00;
        arr[offset + 1] = m01;
        arr[offset + 2] = m02;
        arr[offset + 3] = m03;
        arr[offset + 4] = m10;
        arr[offset + 5] = m11;
        arr[offset + 6] = m12;
        arr[offset + 7] = m13;
        arr[offset + 8] = m20;
        arr[offset + 9] = m21;
        arr[offset + 10] = m22;
        arr[offset + 11] = m23;
        arr[offset + 12] = m30;
        arr[offset + 13] = m31;
        arr[offset + 14] = m32;
        arr[offset + 15] = m33;
        return arr;
    }

    public Matrix4f identity() {
        return set(1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1);
    }

    public Matrix4f zero() {
        return set(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    public Matrix4f mul(Matrix4f right) {
        return mul(right, this);
    }

    public Matrix4f mul(Matrix4f right, Matrix4f dest) {
        float r00 = right.m00, r01 = right.m01, r02 = right.m02, r03 = right.m03;
        float r10 = right.m10, r11 = right.m11, r12 = right.m12, r13 = right.m13;
        float r20 = right.m20, r21 = right.m21, r22 = right.m22, r23 = right.m23;
        float r30 = right.m30, r31 = right.m31, r32 = right.m32, r33 = right.m33;
        float nm00 = JomlMath.fma(m00, r00, JomlMath.fma(m10, r01, JomlMath.fma(m20, r02, m30 * r03)));
        float nm01 = JomlMath.fma(m01, r00, JomlMath.fma(m11, r01, JomlMath.fma(m21, r02, m31 * r03)));
        float nm02 = JomlMath.fma(m02, r00, JomlMath.fma(m12, r01, JomlMath.fma(m22, r02, m32 * r03)));
        float nm03 = JomlMath.fma(m03, r00, JomlMath.fma(m13, r01, JomlMath.fma(m23, r02, m33 * r03)));
        float nm10 = JomlMath.fma(m00, r10, JomlMath.fma(m10, r11, JomlMath.fma(m20, r12, m30 * r13)));
        float nm11 = JomlMath.fma(m01, r10, JomlMath.fma(m11, r11, JomlMath.fma(m21, r12, m31 * r13)));
        float nm12 = JomlMath.fma(m02, r10, JomlMath.fma(m12, r11, JomlMath.fma(m22, r12, m32 * r13)));
        float nm13 = JomlMath.fma(m03, r10, JomlMath.fma(m13, r11, JomlMath.fma(m23, r12, m33 * r13)));
        float nm20 = JomlMath.fma(m00, r20, JomlMath.fma(m10, r21, JomlMath.fma(m20, r22, m30 * r23)));
        float nm21 = JomlMath.fma(m01, r20, JomlMath.fma(m11, r21, JomlMath.fma(m21, r22, m31 * r23)));
        float nm22 = JomlMath.fma(m02, r20, JomlMath.fma(m12, r21, JomlMath.fma(m22, r22, m32 * r23)));
        float nm23 = JomlMath.fma(m03, r20, JomlMath.fma(m13, r21, JomlMath.fma(m23, r22, m33 * r23)));
        float nm30 = JomlMath.fma(m00, r30, JomlMath.fma(m10, r31, JomlMath.fma(m20, r32, m30 * r33)));
        float nm31 = JomlMath.fma(m01, r30, JomlMath.fma(m11, r31, JomlMath.fma(m21, r32, m31 * r33)));
        float nm32 = JomlMath.fma(m02, r30, JomlMath.fma(m12, r31, JomlMath.fma(m22, r32, m32 * r33)));
        float nm33 = JomlMath.fma(m03, r30, JomlMath.fma(m13, r31, JomlMath.fma(m23, r32, m33 * r33)));
        return dest.set(nm00, nm01, nm02, nm03, nm10, nm11, nm12, nm13,
                nm20, nm21, nm22, nm23, nm30, nm31, nm32, nm33);
    }

    public Matrix4f translation(float x, float y, float z) {
        identity();
        m30 = x;
        m31 = y;
        m32 = z;
        return this;
    }

    public Matrix4f translation(Vector3f offset) {
        return translation(offset.x, offset.y, offset.z);
    }

    public Matrix4f translate(Vector3f offset) {
        return translate(offset.x, offset.y, offset.z, this);
    }

    public Matrix4f translate(float x, float y, float z) {
        return translate(x, y, z, this);
    }

    public Matrix4f translate(float x, float y, float z, Matrix4f dest) {
        if (dest != this) {
            dest.set(this);
        }
        float n30 = JomlMath.fma(m00, x, JomlMath.fma(m10, y, JomlMath.fma(m20, z, m30)));
        float n31 = JomlMath.fma(m01, x, JomlMath.fma(m11, y, JomlMath.fma(m21, z, m31)));
        float n32 = JomlMath.fma(m02, x, JomlMath.fma(m12, y, JomlMath.fma(m22, z, m32)));
        float n33 = JomlMath.fma(m03, x, JomlMath.fma(m13, y, JomlMath.fma(m23, z, m33)));
        dest.m30 = n30;
        dest.m31 = n31;
        dest.m32 = n32;
        dest.m33 = n33;
        return dest;
    }

    public Matrix4f scaling(float factor) {
        return scaling(factor, factor, factor);
    }

    public Matrix4f scaling(float x, float y, float z) {
        identity();
        m00 = x;
        m11 = y;
        m22 = z;
        return this;
    }

    public Matrix4f scale(float xyz) {
        return scale(xyz, xyz, xyz, this);
    }

    public Matrix4f scale(Vector3f xyz) {
        return scale(xyz.x, xyz.y, xyz.z, this);
    }

    public Matrix4f scale(float x, float y, float z) {
        return scale(x, y, z, this);
    }

    public Matrix4f scale(float x, float y, float z, Matrix4f dest) {
        return dest.set(m00 * x, m01 * x, m02 * x, m03 * x, m10 * y, m11 * y, m12 * y, m13 * y,
                m20 * z, m21 * z, m22 * z, m23 * z, m30, m31, m32, m33);
    }

    public Vector3f getScale(Vector3f dest) {
        dest.x = JomlMath.sqrt(m00 * m00 + m01 * m01 + m02 * m02);
        dest.y = JomlMath.sqrt(m10 * m10 + m11 * m11 + m12 * m12);
        dest.z = JomlMath.sqrt(m20 * m20 + m21 * m21 + m22 * m22);
        return dest;
    }

    public Vector3f getTranslation(Vector3f dest) {
        return dest.set(m30, m31, m32);
    }

    public Matrix4f rotation(Quaternionf quat) {
        float w2 = quat.w * quat.w, x2 = quat.x * quat.x;
        float y2 = quat.y * quat.y, z2 = quat.z * quat.z;
        float zw = quat.z * quat.w, dzw = zw + zw, xy = quat.x * quat.y, dxy = xy + xy;
        float xz = quat.x * quat.z, dxz = xz + xz, yw = quat.y * quat.w, dyw = yw + yw;
        float yz = quat.y * quat.z, dyz = yz + yz, xw = quat.x * quat.w, dxw = xw + xw;
        return set(w2 + x2 - z2 - y2, dxy + dzw, dxz - dyw, 0,
                -dzw + dxy, y2 - z2 + w2 - x2, dyz + dxw, 0,
                dyw + dxz, dyz - dxw, z2 - y2 - x2 + w2, 0,
                0, 0, 0, 1);
    }

    public Matrix4f rotationX(float ang) {
        float sin = JomlMath.sin(ang), cos = JomlMath.cosFromSin(sin, ang);
        identity();
        m11 = cos;
        m12 = sin;
        m21 = -sin;
        m22 = cos;
        return this;
    }

    public Matrix4f rotationY(float ang) {
        float sin = JomlMath.sin(ang), cos = JomlMath.cosFromSin(sin, ang);
        identity();
        m00 = cos;
        m02 = -sin;
        m20 = sin;
        m22 = cos;
        return this;
    }

    public Matrix4f rotationZ(float ang) {
        float sin = JomlMath.sin(ang), cos = JomlMath.cosFromSin(sin, ang);
        identity();
        m00 = cos;
        m01 = sin;
        m10 = -sin;
        m11 = cos;
        return this;
    }

    public Matrix4f rotate(Quaternionf quat) {
        return rotate(quat, this);
    }

    public Matrix4f rotate(Quaternionf quat, Matrix4f dest) {
        float w2 = quat.w * quat.w, x2 = quat.x * quat.x;
        float y2 = quat.y * quat.y, z2 = quat.z * quat.z;
        float zw = quat.z * quat.w, dzw = zw + zw, xy = quat.x * quat.y, dxy = xy + xy;
        float xz = quat.x * quat.z, dxz = xz + xz, yw = quat.y * quat.w, dyw = yw + yw;
        float yz = quat.y * quat.z, dyz = yz + yz, xw = quat.x * quat.w, dxw = xw + xw;
        return mulRotation(w2 + x2 - z2 - y2, dxy + dzw, dxz - dyw,
                -dzw + dxy, y2 - z2 + w2 - x2, dyz + dxw,
                dyw + dxz, dyz - dxw, z2 - y2 - x2 + w2, dest);
    }

    public Matrix4f rotate(float ang, float x, float y, float z) {
        return rotate(ang, x, y, z, this);
    }

    public Matrix4f rotate(float ang, float x, float y, float z, Matrix4f dest) {
        if (y == 0.0f && z == 0.0f && JomlMath.absEqualsOne(x)) {
            return rotateX(x * ang, dest);
        } else if (x == 0.0f && z == 0.0f && JomlMath.absEqualsOne(y)) {
            return rotateY(y * ang, dest);
        } else if (x == 0.0f && y == 0.0f && JomlMath.absEqualsOne(z)) {
            return rotateZ(z * ang, dest);
        }
        float s = JomlMath.sin(ang), c = JomlMath.cosFromSin(s, ang), cc = 1.0f - c;
        float xx = x * x, xy = x * y, xz = x * z, yy = y * y, yz = y * z, zz = z * z;
        return mulRotation(xx * cc + c, xy * cc + z * s, xz * cc - y * s,
                xy * cc - z * s, yy * cc + c, yz * cc + x * s,
                xz * cc + y * s, yz * cc - x * s, zz * cc + c, dest);
    }

    private Matrix4f mulRotation(float rm00, float rm01, float rm02, float rm10, float rm11, float rm12,
                                 float rm20, float rm21, float rm22, Matrix4f dest) {
        float nm00 = m00 * rm00 + m10 * rm01 + m20 * rm02;
        float nm01 = m01 * rm00 + m11 * rm01 + m21 * rm02;
        float nm02 = m02 * rm00 + m12 * rm01 + m22 * rm02;
        float nm03 = m03 * rm00 + m13 * rm01 + m23 * rm02;
        float nm10 = m00 * rm10 + m10 * rm11 + m20 * rm12;
        float nm11 = m01 * rm10 + m11 * rm11 + m21 * rm12;
        float nm12 = m02 * rm10 + m12 * rm11 + m22 * rm12;
        float nm13 = m03 * rm10 + m13 * rm11 + m23 * rm12;
        float nm20 = m00 * rm20 + m10 * rm21 + m20 * rm22;
        float nm21 = m01 * rm20 + m11 * rm21 + m21 * rm22;
        float nm22 = m02 * rm20 + m12 * rm21 + m22 * rm22;
        float nm23 = m03 * rm20 + m13 * rm21 + m23 * rm22;
        return dest.set(nm00, nm01, nm02, nm03, nm10, nm11, nm12, nm13,
                nm20, nm21, nm22, nm23, m30, m31, m32, m33);
    }

    // 绕 (ox, oy, oz) 旋转：等于 translate(o) · rotate(q) · translate(-o)
    public Matrix4f rotateAround(Quaternionf quat, float ox, float oy, float oz) {
        return rotateAround(quat, ox, oy, oz, this);
    }

    public Matrix4f rotateAround(Quaternionf quat, float ox, float oy, float oz, Matrix4f dest) {
        float tm30 = m00 * ox + m10 * oy + m20 * oz + m30;
        float tm31 = m01 * ox + m11 * oy + m21 * oz + m31;
        float tm32 = m02 * ox + m12 * oy + m22 * oz + m32;
        float tm33 = m03 * ox + m13 * oy + m23 * oz + m33;
        rotate(quat, dest);
        float n30 = -dest.m00 * ox - dest.m10 * oy - dest.m20 * oz + tm30;
        float n31 = -dest.m01 * ox - dest.m11 * oy - dest.m21 * oz + tm31;
        float n32 = -dest.m02 * ox - dest.m12 * oy - dest.m22 * oz + tm32;
        float n33 = -dest.m03 * ox - dest.m13 * oy - dest.m23 * oz + tm33;
        dest.m30 = n30;
        dest.m31 = n31;
        dest.m32 = n32;
        dest.m33 = n33;
        return dest;
    }

    public Matrix4f rotateX(float ang) {
        return rotateX(ang, this);
    }

    public Matrix4f rotateX(float ang, Matrix4f dest) {
        float sin = JomlMath.sin(ang), cos = JomlMath.cosFromSin(sin, ang);
        float l10 = m10, l11 = m11, l12 = m12, l13 = m13, l20 = m20, l21 = m21, l22 = m22, l23 = m23;
        return dest.set(m00, m01, m02, m03,
                JomlMath.fma(l10, cos, l20 * sin), JomlMath.fma(l11, cos, l21 * sin),
                JomlMath.fma(l12, cos, l22 * sin), JomlMath.fma(l13, cos, l23 * sin),
                JomlMath.fma(l10, -sin, l20 * cos), JomlMath.fma(l11, -sin, l21 * cos),
                JomlMath.fma(l12, -sin, l22 * cos), JomlMath.fma(l13, -sin, l23 * cos),
                m30, m31, m32, m33);
    }

    public Matrix4f rotateY(float ang) {
        return rotateY(ang, this);
    }

    public Matrix4f rotateY(float ang, Matrix4f dest) {
        float sin = JomlMath.sin(ang), cos = JomlMath.cosFromSin(sin, ang);
        float l00 = m00, l01 = m01, l02 = m02, l03 = m03, l20 = m20, l21 = m21, l22 = m22, l23 = m23;
        return dest.set(JomlMath.fma(l00, cos, l20 * -sin), JomlMath.fma(l01, cos, l21 * -sin),
                JomlMath.fma(l02, cos, l22 * -sin), JomlMath.fma(l03, cos, l23 * -sin),
                m10, m11, m12, m13,
                JomlMath.fma(l00, sin, l20 * cos), JomlMath.fma(l01, sin, l21 * cos),
                JomlMath.fma(l02, sin, l22 * cos), JomlMath.fma(l03, sin, l23 * cos),
                m30, m31, m32, m33);
    }

    public Matrix4f rotateZ(float ang) {
        return rotateZ(ang, this);
    }

    public Matrix4f rotateZ(float ang, Matrix4f dest) {
        float sin = JomlMath.sin(ang), cos = JomlMath.cosFromSin(sin, ang);
        float l00 = m00, l01 = m01, l02 = m02, l03 = m03, l10 = m10, l11 = m11, l12 = m12, l13 = m13;
        return dest.set(JomlMath.fma(l00, cos, l10 * sin), JomlMath.fma(l01, cos, l11 * sin),
                JomlMath.fma(l02, cos, l12 * sin), JomlMath.fma(l03, cos, l13 * sin),
                JomlMath.fma(l00, -sin, l10 * cos), JomlMath.fma(l01, -sin, l11 * cos),
                JomlMath.fma(l02, -sin, l12 * cos), JomlMath.fma(l03, -sin, l13 * cos),
                m20, m21, m22, m23, m30, m31, m32, m33);
    }

    public Matrix4f setOrtho(float left, float right, float bottom, float top, float zNear, float zFar) {
        return setOrtho(left, right, bottom, top, zNear, zFar, false);
    }

    public Matrix4f setOrtho(float left, float right, float bottom, float top, float zNear, float zFar,
                             boolean zZeroToOne) {
        identity();
        m00 = 2.0f / (right - left);
        m11 = 2.0f / (top - bottom);
        m22 = (zZeroToOne ? 1.0f : 2.0f) / (zNear - zFar);
        m30 = (right + left) / (left - right);
        m31 = (top + bottom) / (bottom - top);
        m32 = (zZeroToOne ? zNear : (zFar + zNear)) / (zNear - zFar);
        return this;
    }

    public Matrix4f setOrtho2D(float left, float right, float bottom, float top) {
        return setOrtho(left, right, bottom, top, -1.0f, 1.0f, false);
    }

    public Matrix4f ortho(float left, float right, float bottom, float top, float zNear, float zFar) {
        return ortho(left, right, bottom, top, zNear, zFar, false, this);
    }

    public Matrix4f ortho(float left, float right, float bottom, float top, float zNear, float zFar,
                          boolean zZeroToOne, Matrix4f dest) {
        float rm00 = 2.0f / (right - left);
        float rm11 = 2.0f / (top - bottom);
        float rm22 = (zZeroToOne ? 1.0f : 2.0f) / (zNear - zFar);
        float rm30 = (left + right) / (left - right);
        float rm31 = (top + bottom) / (bottom - top);
        float rm32 = (zZeroToOne ? zNear : (zFar + zNear)) / (zNear - zFar);
        return dest.set(m00 * rm00, m01 * rm00, m02 * rm00, m03 * rm00,
                m10 * rm11, m11 * rm11, m12 * rm11, m13 * rm11,
                m20 * rm22, m21 * rm22, m22 * rm22, m23 * rm22,
                m00 * rm30 + m10 * rm31 + m20 * rm32 + m30,
                m01 * rm30 + m11 * rm31 + m21 * rm32 + m31,
                m02 * rm30 + m12 * rm31 + m22 * rm32 + m32,
                m03 * rm30 + m13 * rm31 + m23 * rm32 + m33);
    }

    public Vector4f transform(Vector4f v) {
        return v.mul(this);
    }

    public Vector4f transform(Vector4f v, Vector4f dest) {
        return v.mul(this, dest);
    }

    public Vector4f transform(float x, float y, float z, float w, Vector4f dest) {
        return dest.set(x, y, z, w).mul(this);
    }

    public Vector3f transformPosition(Vector3f v) {
        return v.mulPosition(this);
    }

    public Vector3f transformPosition(Vector3f v, Vector3f dest) {
        return v.mulPosition(this, dest);
    }

    public Vector3f transformPosition(float x, float y, float z, Vector3f dest) {
        return dest.set(x, y, z).mulPosition(this);
    }

    public Vector3f transformDirection(Vector3f v) {
        return v.mulDirection(this);
    }

    public Vector3f transformDirection(Vector3f v, Vector3f dest) {
        return v.mulDirection(this, dest);
    }

    public float determinant() {
        return (m00 * m11 - m01 * m10) * (m22 * m33 - m23 * m32)
                + (m02 * m10 - m00 * m12) * (m21 * m33 - m23 * m31)
                + (m00 * m13 - m03 * m10) * (m21 * m32 - m22 * m31)
                + (m01 * m12 - m02 * m11) * (m20 * m33 - m23 * m30)
                + (m03 * m11 - m01 * m13) * (m20 * m32 - m22 * m30)
                + (m02 * m13 - m03 * m12) * (m20 * m31 - m21 * m30);
    }

    public Matrix4f invert() {
        return invert(this);
    }

    public Matrix4f invert(Matrix4f dest) {
        float a = m00 * m11 - m01 * m10;
        float b = m00 * m12 - m02 * m10;
        float c = m00 * m13 - m03 * m10;
        float d = m01 * m12 - m02 * m11;
        float e = m01 * m13 - m03 * m11;
        float f = m02 * m13 - m03 * m12;
        float g = m20 * m31 - m21 * m30;
        float h = m20 * m32 - m22 * m30;
        float i = m20 * m33 - m23 * m30;
        float j = m21 * m32 - m22 * m31;
        float k = m21 * m33 - m23 * m31;
        float l = m22 * m33 - m23 * m32;
        float det = a * l - b * k + c * j + d * i - e * h + f * g;
        det = 1.0f / det;
        return dest.set(
                JomlMath.fma(m11, l, JomlMath.fma(-m12, k, m13 * j)) * det,
                JomlMath.fma(-m01, l, JomlMath.fma(m02, k, -m03 * j)) * det,
                JomlMath.fma(m31, f, JomlMath.fma(-m32, e, m33 * d)) * det,
                JomlMath.fma(-m21, f, JomlMath.fma(m22, e, -m23 * d)) * det,
                JomlMath.fma(-m10, l, JomlMath.fma(m12, i, -m13 * h)) * det,
                JomlMath.fma(m00, l, JomlMath.fma(-m02, i, m03 * h)) * det,
                JomlMath.fma(-m30, f, JomlMath.fma(m32, c, -m33 * b)) * det,
                JomlMath.fma(m20, f, JomlMath.fma(-m22, c, m23 * b)) * det,
                JomlMath.fma(m10, k, JomlMath.fma(-m11, i, m13 * g)) * det,
                JomlMath.fma(-m00, k, JomlMath.fma(m01, i, -m03 * g)) * det,
                JomlMath.fma(m30, e, JomlMath.fma(-m31, c, m33 * a)) * det,
                JomlMath.fma(-m20, e, JomlMath.fma(m21, c, -m23 * a)) * det,
                JomlMath.fma(-m10, j, JomlMath.fma(m11, h, -m12 * g)) * det,
                JomlMath.fma(m00, j, JomlMath.fma(-m01, h, m02 * g)) * det,
                JomlMath.fma(-m30, d, JomlMath.fma(m31, b, -m32 * a)) * det,
                JomlMath.fma(m20, d, JomlMath.fma(-m21, b, m22 * a)) * det);
    }

    public Matrix4f transpose() {
        return transpose(this);
    }

    public Matrix4f transpose(Matrix4f dest) {
        return dest.set(m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32, m03, m13, m23, m33);
    }

    // 左上 3×3 的逆转置，给法线用
    public Matrix3f normal(Matrix3f dest) {
        float det = (m00 * m11 - (m01 * m10)) * m22
                + (m02 * m10 - (m00 * m12)) * m21
                + (m01 * m12 - (m02 * m11)) * m20;
        float s = 1.0f / det;
        dest.m00 = (m11 * m22 - m21 * m12) * s;
        dest.m01 = (m20 * m12 - m10 * m22) * s;
        dest.m02 = (m10 * m21 - m20 * m11) * s;
        dest.m10 = (m21 * m02 - m01 * m22) * s;
        dest.m11 = (m00 * m22 - m20 * m02) * s;
        dest.m12 = (m20 * m01 - m00 * m21) * s;
        dest.m20 = (m01 * m12 - m02 * m11) * s;
        dest.m21 = (m02 * m10 - m00 * m12) * s;
        dest.m22 = (m00 * m11 - m01 * m10) * s;
        return dest;
    }

    public Matrix4f lerp(Matrix4f other, float t) {
        return lerp(other, t, this);
    }

    public Matrix4f lerp(Matrix4f other, float t, Matrix4f dest) {
        return dest.set(JomlMath.fma(other.m00 - m00, t, m00), JomlMath.fma(other.m01 - m01, t, m01),
                JomlMath.fma(other.m02 - m02, t, m02), JomlMath.fma(other.m03 - m03, t, m03),
                JomlMath.fma(other.m10 - m10, t, m10), JomlMath.fma(other.m11 - m11, t, m11),
                JomlMath.fma(other.m12 - m12, t, m12), JomlMath.fma(other.m13 - m13, t, m13),
                JomlMath.fma(other.m20 - m20, t, m20), JomlMath.fma(other.m21 - m21, t, m21),
                JomlMath.fma(other.m22 - m22, t, m22), JomlMath.fma(other.m23 - m23, t, m23),
                JomlMath.fma(other.m30 - m30, t, m30), JomlMath.fma(other.m31 - m31, t, m31),
                JomlMath.fma(other.m32 - m32, t, m32), JomlMath.fma(other.m33 - m33, t, m33));
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        float[] a = get(new float[16]);
        float[] b = ((Matrix4f) obj).get(new float[16]);
        for (int i = 0; i < 16; i++) {
            if (Float.floatToIntBits(a[i]) != Float.floatToIntBits(b[i])) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int result = 1;
        for (float f : get(new float[16])) {
            result = 31 * result + Float.floatToIntBits(f);
        }
        return result;
    }

    @Override
    public String toString() {
        float[] a = get(new float[16]);
        StringBuilder sb = new StringBuilder();
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 4; col++) {
                if (col > 0) {
                    sb.append(' ');
                }
                sb.append(JomlMath.format(a[col * 4 + row]));
            }
            sb.append(System.lineSeparator());
        }
        return sb.toString();
    }
}

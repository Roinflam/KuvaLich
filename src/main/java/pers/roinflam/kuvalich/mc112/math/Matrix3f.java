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

// JOML 1.10.5 org.joml.Matrix3f 里本模组用到的部分，算法照原样；列主序，字段名 mCR（列、行）
public class Matrix3f {

    public float m00, m01, m02;
    public float m10, m11, m12;
    public float m20, m21, m22;

    public Matrix3f() {
        m00 = 1.0f;
        m11 = 1.0f;
        m22 = 1.0f;
    }

    public Matrix3f(Matrix3f mat) {
        set(mat);
    }

    public Matrix3f(Matrix4f mat) {
        set(mat);
    }

    public Matrix3f(float m00, float m01, float m02, float m10, float m11, float m12,
                    float m20, float m21, float m22) {
        this.m00 = m00;
        this.m01 = m01;
        this.m02 = m02;
        this.m10 = m10;
        this.m11 = m11;
        this.m12 = m12;
        this.m20 = m20;
        this.m21 = m21;
        this.m22 = m22;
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

    public float m10() {
        return m10;
    }

    public float m11() {
        return m11;
    }

    public float m12() {
        return m12;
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

    public Matrix3f set(Matrix3f m) {
        m00 = m.m00;
        m01 = m.m01;
        m02 = m.m02;
        m10 = m.m10;
        m11 = m.m11;
        m12 = m.m12;
        m20 = m.m20;
        m21 = m.m21;
        m22 = m.m22;
        return this;
    }

    /** 按列设（JOML 列存） */
    public Matrix3f set(Vector3f col0, Vector3f col1, Vector3f col2) {
        m00 = col0.x;
        m01 = col0.y;
        m02 = col0.z;
        m10 = col1.x;
        m11 = col1.y;
        m12 = col1.z;
        m20 = col2.x;
        m21 = col2.y;
        m22 = col2.z;
        return this;
    }

    public Matrix3f set(Matrix4f m) {
        m00 = m.m00();
        m01 = m.m01();
        m02 = m.m02();
        m10 = m.m10();
        m11 = m.m11();
        m12 = m.m12();
        m20 = m.m20();
        m21 = m.m21();
        m22 = m.m22();
        return this;
    }

    public Matrix3f set(Quaternionf q) {
        return rotation(q);
    }

    public Matrix3f identity() {
        m00 = 1.0f;
        m01 = 0.0f;
        m02 = 0.0f;
        m10 = 0.0f;
        m11 = 1.0f;
        m12 = 0.0f;
        m20 = 0.0f;
        m21 = 0.0f;
        m22 = 1.0f;
        return this;
    }

    public Matrix3f mul(Matrix3f right) {
        return mul(right, this);
    }

    public Matrix3f mul(Matrix3f right, Matrix3f dest) {
        float nm00 = JomlMath.fma(m00, right.m00, JomlMath.fma(m10, right.m01, m20 * right.m02));
        float nm01 = JomlMath.fma(m01, right.m00, JomlMath.fma(m11, right.m01, m21 * right.m02));
        float nm02 = JomlMath.fma(m02, right.m00, JomlMath.fma(m12, right.m01, m22 * right.m02));
        float nm10 = JomlMath.fma(m00, right.m10, JomlMath.fma(m10, right.m11, m20 * right.m12));
        float nm11 = JomlMath.fma(m01, right.m10, JomlMath.fma(m11, right.m11, m21 * right.m12));
        float nm12 = JomlMath.fma(m02, right.m10, JomlMath.fma(m12, right.m11, m22 * right.m12));
        float nm20 = JomlMath.fma(m00, right.m20, JomlMath.fma(m10, right.m21, m20 * right.m22));
        float nm21 = JomlMath.fma(m01, right.m20, JomlMath.fma(m11, right.m21, m21 * right.m22));
        float nm22 = JomlMath.fma(m02, right.m20, JomlMath.fma(m12, right.m21, m22 * right.m22));
        dest.m00 = nm00;
        dest.m01 = nm01;
        dest.m02 = nm02;
        dest.m10 = nm10;
        dest.m11 = nm11;
        dest.m12 = nm12;
        dest.m20 = nm20;
        dest.m21 = nm21;
        dest.m22 = nm22;
        return dest;
    }

    public float determinant() {
        return (m00 * m11 - m01 * m10) * m22 + (m02 * m10 - m00 * m12) * m21 + (m01 * m12 - m02 * m11) * m20;
    }

    public Matrix3f invert() {
        return invert(this);
    }

    public Matrix3f invert(Matrix3f dest) {
        float a = JomlMath.fma(m00, m11, -m01 * m10);
        float b = JomlMath.fma(m02, m10, -m00 * m12);
        float c = JomlMath.fma(m01, m12, -m02 * m11);
        float d = JomlMath.fma(a, m22, JomlMath.fma(b, m21, c * m20));
        float s = 1.0f / d;
        float nm00 = JomlMath.fma(m11, m22, -m21 * m12) * s;
        float nm01 = JomlMath.fma(m21, m02, -m01 * m22) * s;
        float nm02 = c * s;
        float nm10 = JomlMath.fma(m20, m12, -m10 * m22) * s;
        float nm11 = JomlMath.fma(m00, m22, -m20 * m02) * s;
        float nm12 = b * s;
        float nm20 = JomlMath.fma(m10, m21, -m20 * m11) * s;
        float nm21 = JomlMath.fma(m20, m01, -m00 * m21) * s;
        float nm22 = a * s;
        dest.m00 = nm00;
        dest.m01 = nm01;
        dest.m02 = nm02;
        dest.m10 = nm10;
        dest.m11 = nm11;
        dest.m12 = nm12;
        dest.m20 = nm20;
        dest.m21 = nm21;
        dest.m22 = nm22;
        return dest;
    }

    public Matrix3f transpose() {
        return transpose(this);
    }

    public Matrix3f transpose(Matrix3f dest) {
        return dest.set(new Matrix3f(m00, m10, m20, m01, m11, m21, m02, m12, m22));
    }

    public Matrix3f scaling(float factor) {
        return scaling(factor, factor, factor);
    }

    public Matrix3f scaling(float x, float y, float z) {
        identity();
        m00 = x;
        m11 = y;
        m22 = z;
        return this;
    }

    public Matrix3f scale(float xyz) {
        return scale(xyz, xyz, xyz, this);
    }

    public Matrix3f scale(float x, float y, float z) {
        return scale(x, y, z, this);
    }

    public Matrix3f scale(float x, float y, float z, Matrix3f dest) {
        dest.m00 = m00 * x;
        dest.m01 = m01 * x;
        dest.m02 = m02 * x;
        dest.m10 = m10 * y;
        dest.m11 = m11 * y;
        dest.m12 = m12 * y;
        dest.m20 = m20 * z;
        dest.m21 = m21 * z;
        dest.m22 = m22 * z;
        return dest;
    }

    public Vector3f getScale(Vector3f dest) {
        dest.x = JomlMath.sqrt(m00 * m00 + m01 * m01 + m02 * m02);
        dest.y = JomlMath.sqrt(m10 * m10 + m11 * m11 + m12 * m12);
        dest.z = JomlMath.sqrt(m20 * m20 + m21 * m21 + m22 * m22);
        return dest;
    }

    public Matrix3f rotation(Quaternionf quat) {
        float w2 = quat.w * quat.w;
        float x2 = quat.x * quat.x;
        float y2 = quat.y * quat.y;
        float z2 = quat.z * quat.z;
        float zw = quat.z * quat.w, dzw = zw + zw;
        float xy = quat.x * quat.y, dxy = xy + xy;
        float xz = quat.x * quat.z, dxz = xz + xz;
        float yw = quat.y * quat.w, dyw = yw + yw;
        float yz = quat.y * quat.z, dyz = yz + yz;
        float xw = quat.x * quat.w, dxw = xw + xw;
        m00 = w2 + x2 - z2 - y2;
        m01 = dxy + dzw;
        m02 = dxz - dyw;
        m10 = -dzw + dxy;
        m11 = y2 - z2 + w2 - x2;
        m12 = dyz + dxw;
        m20 = dyw + dxz;
        m21 = dyz - dxw;
        m22 = z2 - y2 - x2 + w2;
        return this;
    }

    public Matrix3f rotationX(float ang) {
        float sin = JomlMath.sin(ang), cos = JomlMath.cosFromSin(sin, ang);
        m00 = 1.0f;
        m01 = 0.0f;
        m02 = 0.0f;
        m10 = 0.0f;
        m11 = cos;
        m12 = sin;
        m20 = 0.0f;
        m21 = -sin;
        m22 = cos;
        return this;
    }

    public Matrix3f rotationY(float ang) {
        float sin = JomlMath.sin(ang), cos = JomlMath.cosFromSin(sin, ang);
        m00 = cos;
        m01 = 0.0f;
        m02 = -sin;
        m10 = 0.0f;
        m11 = 1.0f;
        m12 = 0.0f;
        m20 = sin;
        m21 = 0.0f;
        m22 = cos;
        return this;
    }

    public Matrix3f rotationZ(float ang) {
        float sin = JomlMath.sin(ang), cos = JomlMath.cosFromSin(sin, ang);
        m00 = cos;
        m01 = sin;
        m02 = 0.0f;
        m10 = -sin;
        m11 = cos;
        m12 = 0.0f;
        m20 = 0.0f;
        m21 = 0.0f;
        m22 = 1.0f;
        return this;
    }

    public Matrix3f rotationZYX(float angleZ, float angleY, float angleX) {
        float sinX = JomlMath.sin(angleX);
        float cosX = JomlMath.cosFromSin(sinX, angleX);
        float sinY = JomlMath.sin(angleY);
        float cosY = JomlMath.cosFromSin(sinY, angleY);
        float sinZ = JomlMath.sin(angleZ);
        float cosZ = JomlMath.cosFromSin(sinZ, angleZ);
        float mSinZ = -sinZ;
        float mSinY = -sinY;
        float mSinX = -sinX;
        float nm00 = cosZ;
        float nm01 = sinZ;
        float nm10 = mSinZ;
        float nm11 = cosZ;
        float nm20 = nm00 * sinY;
        float nm21 = nm01 * sinY;
        float nm22 = cosY;
        m00 = nm00 * cosY;
        m01 = nm01 * cosY;
        m02 = mSinY;
        m10 = nm10 * cosX + nm20 * sinX;
        m11 = nm11 * cosX + nm21 * sinX;
        m12 = nm22 * sinX;
        m20 = nm10 * mSinX + nm20 * cosX;
        m21 = nm11 * mSinX + nm21 * cosX;
        m22 = nm22 * cosX;
        return this;
    }

    public Matrix3f rotate(Quaternionf quat) {
        return rotate(quat, this);
    }

    public Matrix3f rotate(Quaternionf quat, Matrix3f dest) {
        float w2 = quat.w * quat.w, x2 = quat.x * quat.x;
        float y2 = quat.y * quat.y, z2 = quat.z * quat.z;
        float zw = quat.z * quat.w, dzw = zw + zw, xy = quat.x * quat.y, dxy = xy + xy;
        float xz = quat.x * quat.z, dxz = xz + xz, yw = quat.y * quat.w, dyw = yw + yw;
        float yz = quat.y * quat.z, dyz = yz + yz, xw = quat.x * quat.w, dxw = xw + xw;
        float rm00 = w2 + x2 - z2 - y2;
        float rm01 = dxy + dzw;
        float rm02 = dxz - dyw;
        float rm10 = dxy - dzw;
        float rm11 = y2 - z2 + w2 - x2;
        float rm12 = dyz + dxw;
        float rm20 = dyw + dxz;
        float rm21 = dyz - dxw;
        float rm22 = z2 - y2 - x2 + w2;
        return mulRotation(rm00, rm01, rm02, rm10, rm11, rm12, rm20, rm21, rm22, dest);
    }

    public Matrix3f rotateX(float ang) {
        return rotateX(ang, this);
    }

    public Matrix3f rotateX(float ang, Matrix3f dest) {
        float sin = JomlMath.sin(ang), cos = JomlMath.cosFromSin(sin, ang);
        float nm10 = m10 * cos + m20 * sin;
        float nm11 = m11 * cos + m21 * sin;
        float nm12 = m12 * cos + m22 * sin;
        dest.m20 = m10 * -sin + m20 * cos;
        dest.m21 = m11 * -sin + m21 * cos;
        dest.m22 = m12 * -sin + m22 * cos;
        dest.m10 = nm10;
        dest.m11 = nm11;
        dest.m12 = nm12;
        dest.m00 = m00;
        dest.m01 = m01;
        dest.m02 = m02;
        return dest;
    }

    public Matrix3f rotateY(float ang) {
        return rotateY(ang, this);
    }

    public Matrix3f rotateY(float ang, Matrix3f dest) {
        float sin = JomlMath.sin(ang), cos = JomlMath.cosFromSin(sin, ang);
        float nm00 = m00 * cos + m20 * -sin;
        float nm01 = m01 * cos + m21 * -sin;
        float nm02 = m02 * cos + m22 * -sin;
        dest.m20 = m00 * sin + m20 * cos;
        dest.m21 = m01 * sin + m21 * cos;
        dest.m22 = m02 * sin + m22 * cos;
        dest.m00 = nm00;
        dest.m01 = nm01;
        dest.m02 = nm02;
        dest.m10 = m10;
        dest.m11 = m11;
        dest.m12 = m12;
        return dest;
    }

    public Matrix3f rotateZ(float ang) {
        return rotateZ(ang, this);
    }

    public Matrix3f rotateZ(float ang, Matrix3f dest) {
        float sin = JomlMath.sin(ang), cos = JomlMath.cosFromSin(sin, ang);
        float nm00 = m00 * cos + m10 * sin;
        float nm01 = m01 * cos + m11 * sin;
        float nm02 = m02 * cos + m12 * sin;
        dest.m10 = m00 * -sin + m10 * cos;
        dest.m11 = m01 * -sin + m11 * cos;
        dest.m12 = m02 * -sin + m12 * cos;
        dest.m00 = nm00;
        dest.m01 = nm01;
        dest.m02 = nm02;
        dest.m20 = m20;
        dest.m21 = m21;
        dest.m22 = m22;
        return dest;
    }

    private Matrix3f mulRotation(float rm00, float rm01, float rm02, float rm10, float rm11, float rm12,
                                 float rm20, float rm21, float rm22, Matrix3f dest) {
        float nm00 = m00 * rm00 + m10 * rm01 + m20 * rm02;
        float nm01 = m01 * rm00 + m11 * rm01 + m21 * rm02;
        float nm02 = m02 * rm00 + m12 * rm01 + m22 * rm02;
        float nm10 = m00 * rm10 + m10 * rm11 + m20 * rm12;
        float nm11 = m01 * rm10 + m11 * rm11 + m21 * rm12;
        float nm12 = m02 * rm10 + m12 * rm11 + m22 * rm12;
        dest.m20 = m00 * rm20 + m10 * rm21 + m20 * rm22;
        dest.m21 = m01 * rm20 + m11 * rm21 + m21 * rm22;
        dest.m22 = m02 * rm20 + m12 * rm21 + m22 * rm22;
        dest.m00 = nm00;
        dest.m01 = nm01;
        dest.m02 = nm02;
        dest.m10 = nm10;
        dest.m11 = nm11;
        dest.m12 = nm12;
        return dest;
    }

    public Vector3f transform(Vector3f v) {
        return transform(v.x, v.y, v.z, v);
    }

    public Vector3f transform(Vector3f v, Vector3f dest) {
        return transform(v.x, v.y, v.z, dest);
    }

    public Vector3f transform(float x, float y, float z, Vector3f dest) {
        return dest.set(JomlMath.fma(m00, x, JomlMath.fma(m10, y, m20 * z)),
                JomlMath.fma(m01, x, JomlMath.fma(m11, y, m21 * z)),
                JomlMath.fma(m02, x, JomlMath.fma(m12, y, m22 * z)));
    }

    public Matrix3f lerp(Matrix3f other, float t) {
        return lerp(other, t, this);
    }

    public Matrix3f lerp(Matrix3f other, float t, Matrix3f dest) {
        dest.m00 = JomlMath.fma(other.m00 - m00, t, m00);
        dest.m01 = JomlMath.fma(other.m01 - m01, t, m01);
        dest.m02 = JomlMath.fma(other.m02 - m02, t, m02);
        dest.m10 = JomlMath.fma(other.m10 - m10, t, m10);
        dest.m11 = JomlMath.fma(other.m11 - m11, t, m11);
        dest.m12 = JomlMath.fma(other.m12 - m12, t, m12);
        dest.m20 = JomlMath.fma(other.m20 - m20, t, m20);
        dest.m21 = JomlMath.fma(other.m21 - m21, t, m21);
        dest.m22 = JomlMath.fma(other.m22 - m22, t, m22);
        return dest;
    }

    public FloatBuffer get(FloatBuffer buffer) {
        int p = buffer.position();
        buffer.put(p, m00).put(p + 1, m01).put(p + 2, m02)
                .put(p + 3, m10).put(p + 4, m11).put(p + 5, m12)
                .put(p + 6, m20).put(p + 7, m21).put(p + 8, m22);
        return buffer;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        Matrix3f o = (Matrix3f) obj;
        return Float.floatToIntBits(m00) == Float.floatToIntBits(o.m00)
                && Float.floatToIntBits(m01) == Float.floatToIntBits(o.m01)
                && Float.floatToIntBits(m02) == Float.floatToIntBits(o.m02)
                && Float.floatToIntBits(m10) == Float.floatToIntBits(o.m10)
                && Float.floatToIntBits(m11) == Float.floatToIntBits(o.m11)
                && Float.floatToIntBits(m12) == Float.floatToIntBits(o.m12)
                && Float.floatToIntBits(m20) == Float.floatToIntBits(o.m20)
                && Float.floatToIntBits(m21) == Float.floatToIntBits(o.m21)
                && Float.floatToIntBits(m22) == Float.floatToIntBits(o.m22);
    }

    @Override
    public int hashCode() {
        int result = 1;
        float[] all = {m00, m01, m02, m10, m11, m12, m20, m21, m22};
        for (float f : all) {
            result = 31 * result + Float.floatToIntBits(f);
        }
        return result;
    }

    @Override
    public String toString() {
        return JomlMath.format(m00) + " " + JomlMath.format(m10) + " " + JomlMath.format(m20) + "\n"
                + JomlMath.format(m01) + " " + JomlMath.format(m11) + " " + JomlMath.format(m21) + "\n"
                + JomlMath.format(m02) + " " + JomlMath.format(m12) + " " + JomlMath.format(m22) + "\n";
    }
}

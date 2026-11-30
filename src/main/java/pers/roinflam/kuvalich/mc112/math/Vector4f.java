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

// JOML 1.10.5 org.joml.Vector4f 里本模组用到的部分，算法照原样
public class Vector4f {

    public float x;
    public float y;
    public float z;
    public float w;

    public Vector4f() {
        this.w = 1.0f;
    }

    public Vector4f(float x, float y, float z, float w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
    }

    public Vector4f(float d) {
        this(d, d, d, d);
    }

    public Vector4f(Vector3f v, float w) {
        this(v.x, v.y, v.z, w);
    }

    public Vector4f(Vector4f v) {
        this(v.x, v.y, v.z, v.w);
    }

    public float x() {
        return x;
    }

    public float y() {
        return y;
    }

    public float z() {
        return z;
    }

    public float w() {
        return w;
    }

    public Vector4f set(float x, float y, float z, float w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
        return this;
    }

    public Vector4f set(float d) {
        return set(d, d, d, d);
    }

    public Vector4f set(Vector4f v) {
        return set(v.x, v.y, v.z, v.w);
    }

    public Vector4f set(Vector3f v, float w) {
        return set(v.x, v.y, v.z, w);
    }

    public Vector3f xyz(Vector3f dest) {
        return dest.set(x, y, z);
    }

    public Vector4f add(float x, float y, float z, float w) {
        return set(this.x + x, this.y + y, this.z + z, this.w + w);
    }

    public Vector4f add(Vector4f v) {
        return add(v.x, v.y, v.z, v.w);
    }

    public Vector4f sub(float x, float y, float z, float w) {
        return set(this.x - x, this.y - y, this.z - z, this.w - w);
    }

    public Vector4f sub(Vector4f v) {
        return sub(v.x, v.y, v.z, v.w);
    }

    public Vector4f mul(float scalar) {
        return set(x * scalar, y * scalar, z * scalar, w * scalar);
    }

    public Vector4f div(float scalar) {
        float inv = 1.0f / scalar;
        return set(x * inv, y * inv, z * inv, w * inv);
    }

    public Vector4f mul(Matrix4f mat) {
        return mul(mat, this);
    }

    public Vector4f mul(Matrix4f mat, Vector4f dest) {
        float lx = x, ly = y, lz = z, lw = w;
        return dest.set(
                JomlMath.fma(mat.m00(), lx, JomlMath.fma(mat.m10(), ly, JomlMath.fma(mat.m20(), lz, mat.m30() * lw))),
                JomlMath.fma(mat.m01(), lx, JomlMath.fma(mat.m11(), ly, JomlMath.fma(mat.m21(), lz, mat.m31() * lw))),
                JomlMath.fma(mat.m02(), lx, JomlMath.fma(mat.m12(), ly, JomlMath.fma(mat.m22(), lz, mat.m32() * lw))),
                JomlMath.fma(mat.m03(), lx, JomlMath.fma(mat.m13(), ly, JomlMath.fma(mat.m23(), lz, mat.m33() * lw))));
    }

    public Vector4f rotate(Quaternionf quat) {
        Vector3f v = quat.transform(new Vector3f(x, y, z));
        return set(v.x, v.y, v.z, w);
    }

    public float lengthSquared() {
        return JomlMath.fma(x, x, JomlMath.fma(y, y, JomlMath.fma(z, z, w * w)));
    }

    public float length() {
        return JomlMath.sqrt(lengthSquared());
    }

    public Vector4f normalize() {
        float invLength = 1.0f / length();
        return set(x * invLength, y * invLength, z * invLength, w * invLength);
    }

    public Vector4f normalize3() {
        float invLength = JomlMath.invsqrt(JomlMath.fma(x, x, JomlMath.fma(y, y, z * z)));
        return set(x * invLength, y * invLength, z * invLength, w * invLength);
    }

    public float dot(Vector4f v) {
        return JomlMath.fma(x, v.x, JomlMath.fma(y, v.y, JomlMath.fma(z, v.z, w * v.w)));
    }

    public Vector4f negate() {
        return set(-x, -y, -z, -w);
    }

    public Vector4f lerp(Vector4f other, float t) {
        return set(JomlMath.fma(other.x - x, t, x), JomlMath.fma(other.y - y, t, y),
                JomlMath.fma(other.z - z, t, z), JomlMath.fma(other.w - w, t, w));
    }

    public Vector4f min(Vector4f v) {
        return set(java.lang.Math.min(x, v.x), java.lang.Math.min(y, v.y), java.lang.Math.min(z, v.z),
                java.lang.Math.min(w, v.w));
    }

    public Vector4f max(Vector4f v) {
        return set(java.lang.Math.max(x, v.x), java.lang.Math.max(y, v.y), java.lang.Math.max(z, v.z),
                java.lang.Math.max(w, v.w));
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        Vector4f o = (Vector4f) obj;
        return Float.floatToIntBits(x) == Float.floatToIntBits(o.x)
                && Float.floatToIntBits(y) == Float.floatToIntBits(o.y)
                && Float.floatToIntBits(z) == Float.floatToIntBits(o.z)
                && Float.floatToIntBits(w) == Float.floatToIntBits(o.w);
    }

    @Override
    public int hashCode() {
        int result = 1;
        result = 31 * result + Float.floatToIntBits(w);
        result = 31 * result + Float.floatToIntBits(x);
        result = 31 * result + Float.floatToIntBits(y);
        result = 31 * result + Float.floatToIntBits(z);
        return result;
    }

    @Override
    public String toString() {
        return "(" + JomlMath.format(x) + " " + JomlMath.format(y) + " " + JomlMath.format(z) + " "
                + JomlMath.format(w) + ")";
    }
}

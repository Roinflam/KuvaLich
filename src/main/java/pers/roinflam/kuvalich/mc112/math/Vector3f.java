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

// JOML 1.10.5 org.joml.Vector3f 里本模组用到的部分，算法照原样
public class Vector3f {

    public float x;
    public float y;
    public float z;

    public Vector3f() {
    }

    public Vector3f(float d) {
        this(d, d, d);
    }

    public Vector3f(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public Vector3f(Vector3f v) {
        this(v.x, v.y, v.z);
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

    public float get(int component) {
        switch (component) {
            case 0:
                return x;
            case 1:
                return y;
            case 2:
                return z;
            default:
                throw new IllegalArgumentException();
        }
    }

    public Vector3f set(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    public Vector3f set(float d) {
        return set(d, d, d);
    }

    public Vector3f set(Vector3f v) {
        return set(v.x, v.y, v.z);
    }

    public Vector3f set(double x, double y, double z) {
        return set((float) x, (float) y, (float) z);
    }

    public Vector3f zero() {
        return set(0, 0, 0);
    }

    public Vector3f add(float x, float y, float z) {
        return add(x, y, z, this);
    }

    public Vector3f add(float x, float y, float z, Vector3f dest) {
        return dest.set(this.x + x, this.y + y, this.z + z);
    }

    public Vector3f add(Vector3f v) {
        return add(v.x, v.y, v.z, this);
    }

    public Vector3f add(Vector3f v, Vector3f dest) {
        return add(v.x, v.y, v.z, dest);
    }

    public Vector3f sub(float x, float y, float z) {
        return sub(x, y, z, this);
    }

    public Vector3f sub(float x, float y, float z, Vector3f dest) {
        return dest.set(this.x - x, this.y - y, this.z - z);
    }

    public Vector3f sub(Vector3f v) {
        return sub(v.x, v.y, v.z, this);
    }

    public Vector3f sub(Vector3f v, Vector3f dest) {
        return sub(v.x, v.y, v.z, dest);
    }

    public Vector3f fma(Vector3f a, Vector3f b) {
        return fma(a, b, this);
    }

    public Vector3f fma(Vector3f a, Vector3f b, Vector3f dest) {
        return dest.set(JomlMath.fma(a.x, b.x, x), JomlMath.fma(a.y, b.y, y), JomlMath.fma(a.z, b.z, z));
    }

    public Vector3f fma(float a, Vector3f b) {
        return fma(a, b, this);
    }

    public Vector3f fma(float a, Vector3f b, Vector3f dest) {
        return dest.set(JomlMath.fma(a, b.x, x), JomlMath.fma(a, b.y, y), JomlMath.fma(a, b.z, z));
    }

    public Vector3f mul(float scalar) {
        return mul(scalar, this);
    }

    public Vector3f mul(float scalar, Vector3f dest) {
        return dest.set(x * scalar, y * scalar, z * scalar);
    }

    public Vector3f mul(float x, float y, float z) {
        return mul(x, y, z, this);
    }

    public Vector3f mul(float x, float y, float z, Vector3f dest) {
        return dest.set(this.x * x, this.y * y, this.z * z);
    }

    public Vector3f mul(Vector3f v) {
        return mul(v.x, v.y, v.z, this);
    }

    public Vector3f mul(Vector3f v, Vector3f dest) {
        return mul(v.x, v.y, v.z, dest);
    }

    public Vector3f div(float scalar) {
        float inv = 1.0f / scalar;
        return set(x * inv, y * inv, z * inv);
    }

    public Vector3f mul(Matrix3f mat) {
        return mul(mat, this);
    }

    public Vector3f mul(Matrix3f mat, Vector3f dest) {
        float lx = x, ly = y, lz = z;
        return dest.set(JomlMath.fma(mat.m00, lx, JomlMath.fma(mat.m10, ly, mat.m20 * lz)),
                JomlMath.fma(mat.m01, lx, JomlMath.fma(mat.m11, ly, mat.m21 * lz)),
                JomlMath.fma(mat.m02, lx, JomlMath.fma(mat.m12, ly, mat.m22 * lz)));
    }

    public Vector3f mulPosition(Matrix4f mat) {
        return mulPosition(mat, this);
    }

    public Vector3f mulPosition(Matrix4f mat, Vector3f dest) {
        float lx = x, ly = y, lz = z;
        return dest.set(
                JomlMath.fma(mat.m00(), lx, JomlMath.fma(mat.m10(), ly, JomlMath.fma(mat.m20(), lz, mat.m30()))),
                JomlMath.fma(mat.m01(), lx, JomlMath.fma(mat.m11(), ly, JomlMath.fma(mat.m21(), lz, mat.m31()))),
                JomlMath.fma(mat.m02(), lx, JomlMath.fma(mat.m12(), ly, JomlMath.fma(mat.m22(), lz, mat.m32()))));
    }

    public Vector3f mulDirection(Matrix4f mat) {
        return mulDirection(mat, this);
    }

    public Vector3f mulDirection(Matrix4f mat, Vector3f dest) {
        float lx = x, ly = y, lz = z;
        return dest.set(JomlMath.fma(mat.m00(), lx, JomlMath.fma(mat.m10(), ly, mat.m20() * lz)),
                JomlMath.fma(mat.m01(), lx, JomlMath.fma(mat.m11(), ly, mat.m21() * lz)),
                JomlMath.fma(mat.m02(), lx, JomlMath.fma(mat.m12(), ly, mat.m22() * lz)));
    }

    public Vector3f rotate(Quaternionf quat) {
        return quat.transform(this, this);
    }

    public Vector3f rotate(Quaternionf quat, Vector3f dest) {
        return quat.transform(this, dest);
    }

    public Vector3f rotateAxis(float angle, float x, float y, float z) {
        return rotateAxis(angle, x, y, z, this);
    }

    public Vector3f rotateAxis(float angle, float aX, float aY, float aZ, Vector3f dest) {
        if (aY == 0.0f && aZ == 0.0f && JomlMath.absEqualsOne(aX)) {
            return rotateX(aX * angle, dest);
        } else if (aX == 0.0f && aZ == 0.0f && JomlMath.absEqualsOne(aY)) {
            return rotateY(aY * angle, dest);
        } else if (aX == 0.0f && aY == 0.0f && JomlMath.absEqualsOne(aZ)) {
            return rotateZ(aZ * angle, dest);
        }
        float hangle = angle * 0.5f;
        float sinAngle = JomlMath.sin(hangle);
        float qx = aX * sinAngle, qy = aY * sinAngle, qz = aZ * sinAngle;
        float qw = JomlMath.cosFromSin(sinAngle, hangle);
        float w2 = qw * qw, x2 = qx * qx, y2 = qy * qy, z2 = qz * qz, zw = qz * qw;
        float xy = qx * qy, xz = qx * qz, yw = qy * qw, yz = qy * qz, xw = qx * qw;
        float lx = this.x, ly = this.y, lz = this.z;
        return dest.set((w2 + x2 - z2 - y2) * lx + (-zw + xy - zw + xy) * ly + (yw + xz + xz + yw) * lz,
                (xy + zw + zw + xy) * lx + (y2 - z2 + w2 - x2) * ly + (yz + yz - xw - xw) * lz,
                (xz - yw + xz - yw) * lx + (yz + yz + xw + xw) * ly + (z2 - y2 - x2 + w2) * lz);
    }

    public Vector3f rotateX(float angle) {
        return rotateX(angle, this);
    }

    public Vector3f rotateX(float angle, Vector3f dest) {
        float sin = JomlMath.sin(angle), cos = JomlMath.cosFromSin(sin, angle);
        float ny = y * cos - z * sin;
        float nz = y * sin + z * cos;
        return dest.set(x, ny, nz);
    }

    public Vector3f rotateY(float angle) {
        return rotateY(angle, this);
    }

    public Vector3f rotateY(float angle, Vector3f dest) {
        float sin = JomlMath.sin(angle), cos = JomlMath.cosFromSin(sin, angle);
        float nx = x * cos + z * sin;
        float nz = -x * sin + z * cos;
        return dest.set(nx, y, nz);
    }

    public Vector3f rotateZ(float angle) {
        return rotateZ(angle, this);
    }

    public Vector3f rotateZ(float angle, Vector3f dest) {
        float sin = JomlMath.sin(angle), cos = JomlMath.cosFromSin(sin, angle);
        float nx = x * cos - y * sin;
        float ny = x * sin + y * cos;
        return dest.set(nx, ny, z);
    }

    public float lengthSquared() {
        return JomlMath.fma(x, x, JomlMath.fma(y, y, z * z));
    }

    public float length() {
        return JomlMath.sqrt(lengthSquared());
    }

    public Vector3f normalize() {
        return normalize(this);
    }

    public Vector3f normalize(Vector3f dest) {
        float scalar = JomlMath.invsqrt(lengthSquared());
        return dest.set(x * scalar, y * scalar, z * scalar);
    }

    public Vector3f normalize(float length) {
        float scalar = JomlMath.invsqrt(lengthSquared()) * length;
        return set(x * scalar, y * scalar, z * scalar);
    }

    public Vector3f cross(Vector3f v) {
        return cross(v.x, v.y, v.z, this);
    }

    public Vector3f cross(Vector3f v, Vector3f dest) {
        return cross(v.x, v.y, v.z, dest);
    }

    public Vector3f cross(float x, float y, float z) {
        return cross(x, y, z, this);
    }

    public Vector3f cross(float x, float y, float z, Vector3f dest) {
        float rx = JomlMath.fma(this.y, z, -this.z * y);
        float ry = JomlMath.fma(this.z, x, -this.x * z);
        float rz = JomlMath.fma(this.x, y, -this.y * x);
        return dest.set(rx, ry, rz);
    }

    public float distance(Vector3f v) {
        return distance(v.x, v.y, v.z);
    }

    public float distance(float x, float y, float z) {
        return JomlMath.sqrt(distanceSquared(x, y, z));
    }

    public float distanceSquared(Vector3f v) {
        return distanceSquared(v.x, v.y, v.z);
    }

    public float distanceSquared(float x, float y, float z) {
        float dx = this.x - x, dy = this.y - y, dz = this.z - z;
        return JomlMath.fma(dx, dx, JomlMath.fma(dy, dy, dz * dz));
    }

    public float dot(Vector3f v) {
        return dot(v.x, v.y, v.z);
    }

    public float dot(float x, float y, float z) {
        return JomlMath.fma(this.x, x, JomlMath.fma(this.y, y, this.z * z));
    }

    public float angleCos(Vector3f v) {
        return dot(v) / JomlMath.sqrt(lengthSquared() * v.lengthSquared());
    }

    public float angle(Vector3f v) {
        float cos = angleCos(v);
        cos = cos < 1 ? cos : 1;
        cos = cos > -1 ? cos : -1;
        return (float) java.lang.Math.acos(cos);
    }

    public Vector3f negate() {
        return negate(this);
    }

    public Vector3f negate(Vector3f dest) {
        return dest.set(-x, -y, -z);
    }

    public Vector3f absolute() {
        return set(java.lang.Math.abs(x), java.lang.Math.abs(y), java.lang.Math.abs(z));
    }

    public Vector3f min(Vector3f v) {
        return set(java.lang.Math.min(x, v.x), java.lang.Math.min(y, v.y), java.lang.Math.min(z, v.z));
    }

    public Vector3f max(Vector3f v) {
        return set(java.lang.Math.max(x, v.x), java.lang.Math.max(y, v.y), java.lang.Math.max(z, v.z));
    }

    public Vector3f lerp(Vector3f other, float t) {
        return lerp(other, t, this);
    }

    public Vector3f lerp(Vector3f other, float t, Vector3f dest) {
        return dest.set(JomlMath.fma(other.x - x, t, x), JomlMath.fma(other.y - y, t, y),
                JomlMath.fma(other.z - z, t, z));
    }

    public FloatBuffer get(FloatBuffer buffer) {
        int p = buffer.position();
        buffer.put(p, x).put(p + 1, y).put(p + 2, z);
        return buffer;
    }

    public boolean isFinite() {
        return !Float.isNaN(x) && !Float.isInfinite(x) && !Float.isNaN(y) && !Float.isInfinite(y)
                && !Float.isNaN(z) && !Float.isInfinite(z);
    }

    public boolean equals(float x, float y, float z) {
        return Float.floatToIntBits(this.x) == Float.floatToIntBits(x)
                && Float.floatToIntBits(this.y) == Float.floatToIntBits(y)
                && Float.floatToIntBits(this.z) == Float.floatToIntBits(z);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        Vector3f o = (Vector3f) obj;
        return equals(o.x, o.y, o.z);
    }

    @Override
    public int hashCode() {
        int result = 1;
        result = 31 * result + Float.floatToIntBits(x);
        result = 31 * result + Float.floatToIntBits(y);
        result = 31 * result + Float.floatToIntBits(z);
        return result;
    }

    @Override
    public String toString() {
        return "(" + JomlMath.format(x) + " " + JomlMath.format(y) + " " + JomlMath.format(z) + ")";
    }
}

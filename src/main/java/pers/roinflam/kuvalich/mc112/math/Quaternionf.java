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

// JOML 1.10.5 org.joml.Quaternionf 里本模组用到的部分，算法照原样
public class Quaternionf {

    public float x;
    public float y;
    public float z;
    public float w;

    public Quaternionf() {
        this.w = 1.0f;
    }

    public Quaternionf(float x, float y, float z, float w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
    }

    public Quaternionf(Quaternionf source) {
        this(source.x, source.y, source.z, source.w);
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

    public Quaternionf set(float x, float y, float z, float w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
        return this;
    }

    public Quaternionf set(Quaternionf q) {
        return set(q.x, q.y, q.z, q.w);
    }

    public Quaternionf identity() {
        return set(0, 0, 0, 1);
    }

    public float lengthSquared() {
        return JomlMath.fma(x, x, JomlMath.fma(y, y, JomlMath.fma(z, z, w * w)));
    }

    public Quaternionf normalize() {
        return normalize(this);
    }

    public Quaternionf normalize(Quaternionf dest) {
        float invNorm = JomlMath.invsqrt(lengthSquared());
        return dest.set(x * invNorm, y * invNorm, z * invNorm, w * invNorm);
    }

    public Quaternionf conjugate() {
        return conjugate(this);
    }

    public Quaternionf conjugate(Quaternionf dest) {
        return dest.set(-x, -y, -z, w);
    }

    public Quaternionf invert() {
        return invert(this);
    }

    public Quaternionf invert(Quaternionf dest) {
        float invNorm = 1.0f / lengthSquared();
        return dest.set(-x * invNorm, -y * invNorm, -z * invNorm, w * invNorm);
    }

    public float dot(Quaternionf o) {
        return x * o.x + y * o.y + z * o.z + w * o.w;
    }

    public Quaternionf rotationX(float angle) {
        float sin = JomlMath.sin(angle * 0.5f);
        float cos = JomlMath.cosFromSin(sin, angle * 0.5f);
        return set(sin, 0, 0, cos);
    }

    public Quaternionf rotationY(float angle) {
        float sin = JomlMath.sin(angle * 0.5f);
        float cos = JomlMath.cosFromSin(sin, angle * 0.5f);
        return set(0, sin, 0, cos);
    }

    public Quaternionf rotationZ(float angle) {
        float sin = JomlMath.sin(angle * 0.5f);
        float cos = JomlMath.cosFromSin(sin, angle * 0.5f);
        return set(0, 0, sin, cos);
    }

    public Quaternionf rotationZYX(float angleZ, float angleY, float angleX) {
        float sx = JomlMath.sin(angleX * 0.5f);
        float cx = JomlMath.cosFromSin(sx, angleX * 0.5f);
        float sy = JomlMath.sin(angleY * 0.5f);
        float cy = JomlMath.cosFromSin(sy, angleY * 0.5f);
        float sz = JomlMath.sin(angleZ * 0.5f);
        float cz = JomlMath.cosFromSin(sz, angleZ * 0.5f);
        float cycz = cy * cz;
        float sysz = sy * sz;
        float sycz = sy * cz;
        float cysz = cy * sz;
        return set(sx * cycz - cx * sysz, cx * sycz + sx * cysz, cx * cysz - sx * sycz, cx * cycz + sx * sysz);
    }

    public Quaternionf rotationAxis(float angle, float axisX, float axisY, float axisZ) {
        float hangle = angle / 2.0f;
        float sinAngle = JomlMath.sin(hangle);
        float invVLength = JomlMath.invsqrt(axisX * axisX + axisY * axisY + axisZ * axisZ);
        return set(axisX * invVLength * sinAngle, axisY * invVLength * sinAngle, axisZ * invVLength * sinAngle,
                JomlMath.cosFromSin(sinAngle, hangle));
    }

    public Quaternionf rotationAxis(float angle, Vector3f axis) {
        return rotationAxis(angle, axis.x, axis.y, axis.z);
    }

    public Quaternionf rotateX(float angle) {
        return rotateX(angle, this);
    }

    public Quaternionf rotateX(float angle, Quaternionf dest) {
        float sin = JomlMath.sin(angle * 0.5f);
        float cos = JomlMath.cosFromSin(sin, angle * 0.5f);
        return dest.set(w * sin + x * cos, y * cos + z * sin, z * cos - y * sin, w * cos - x * sin);
    }

    public Quaternionf rotateY(float angle) {
        return rotateY(angle, this);
    }

    public Quaternionf rotateY(float angle, Quaternionf dest) {
        float sin = JomlMath.sin(angle * 0.5f);
        float cos = JomlMath.cosFromSin(sin, angle * 0.5f);
        return dest.set(x * cos - z * sin, w * sin + y * cos, x * sin + z * cos, w * cos - y * sin);
    }

    public Quaternionf rotateZ(float angle) {
        return rotateZ(angle, this);
    }

    public Quaternionf rotateZ(float angle, Quaternionf dest) {
        float sin = JomlMath.sin(angle * 0.5f);
        float cos = JomlMath.cosFromSin(sin, angle * 0.5f);
        return dest.set(x * cos + y * sin, y * cos - x * sin, w * sin + z * cos, w * cos - z * sin);
    }

    public Quaternionf rotateAxis(float angle, float axisX, float axisY, float axisZ) {
        return rotateAxis(angle, axisX, axisY, axisZ, this);
    }

    public Quaternionf rotateAxis(float angle, Vector3f axis) {
        return rotateAxis(angle, axis.x, axis.y, axis.z, this);
    }

    public Quaternionf rotateAxis(float angle, float axisX, float axisY, float axisZ, Quaternionf dest) {
        float hangle = angle / 2.0f;
        float sinAngle = JomlMath.sin(hangle);
        float invVLength = JomlMath.invsqrt(JomlMath.fma(axisX, axisX, JomlMath.fma(axisY, axisY, axisZ * axisZ)));
        float rx = axisX * invVLength * sinAngle;
        float ry = axisY * invVLength * sinAngle;
        float rz = axisZ * invVLength * sinAngle;
        float rw = JomlMath.cosFromSin(sinAngle, hangle);
        return dest.set(
                JomlMath.fma(this.w, rx, JomlMath.fma(this.x, rw, JomlMath.fma(this.y, rz, -this.z * ry))),
                JomlMath.fma(this.w, ry, JomlMath.fma(-this.x, rz, JomlMath.fma(this.y, rw, this.z * rx))),
                JomlMath.fma(this.w, rz, JomlMath.fma(this.x, ry, JomlMath.fma(-this.y, rx, this.z * rw))),
                JomlMath.fma(this.w, rw, JomlMath.fma(-this.x, rx, JomlMath.fma(-this.y, ry, -this.z * rz))));
    }

    public Quaternionf mul(Quaternionf q) {
        return mul(q, this);
    }

    public Quaternionf mul(Quaternionf q, Quaternionf dest) {
        return dest.set(JomlMath.fma(w, q.x, JomlMath.fma(x, q.w, JomlMath.fma(y, q.z, -z * q.y))),
                JomlMath.fma(w, q.y, JomlMath.fma(-x, q.z, JomlMath.fma(y, q.w, z * q.x))),
                JomlMath.fma(w, q.z, JomlMath.fma(x, q.y, JomlMath.fma(-y, q.x, z * q.w))),
                JomlMath.fma(w, q.w, JomlMath.fma(-x, q.x, JomlMath.fma(-y, q.y, -z * q.z))));
    }

    public Quaternionf mul(float f) {
        return set(x * f, y * f, z * f, w * f);
    }

    public Quaternionf premul(Quaternionf q) {
        return q.mul(this, this);
    }

    public Quaternionf slerp(Quaternionf target, float alpha) {
        return slerp(target, alpha, this);
    }

    public Quaternionf slerp(Quaternionf target, float alpha, Quaternionf dest) {
        float cosom = JomlMath.fma(x, target.x, JomlMath.fma(y, target.y, JomlMath.fma(z, target.z, w * target.w)));
        float absCosom = java.lang.Math.abs(cosom);
        float scale0, scale1;
        if (1.0f - absCosom > 1E-6f) {
            float sinSqr = 1.0f - absCosom * absCosom;
            float sinom = JomlMath.invsqrt(sinSqr);
            float omega = JomlMath.atan2(sinSqr * sinom, absCosom);
            scale0 = (float) (java.lang.Math.sin((1.0 - alpha) * omega) * sinom);
            scale1 = (float) (java.lang.Math.sin(alpha * omega) * sinom);
        } else {
            scale0 = 1.0f - alpha;
            scale1 = alpha;
        }
        scale1 = cosom >= 0.0f ? scale1 : -scale1;
        float nx = JomlMath.fma(scale0, x, scale1 * target.x);
        float ny = JomlMath.fma(scale0, y, scale1 * target.y);
        float nz = JomlMath.fma(scale0, z, scale1 * target.z);
        float nw = JomlMath.fma(scale0, w, scale1 * target.w);
        return dest.set(nx, ny, nz, nw);
    }

    public Vector3f transform(Vector3f vec) {
        return transform(vec.x, vec.y, vec.z, vec);
    }

    public Vector3f transform(Vector3f vec, Vector3f dest) {
        return transform(vec.x, vec.y, vec.z, dest);
    }

    public Vector3f transform(float x, float y, float z, Vector3f dest) {
        float xx = this.x * this.x, yy = this.y * this.y, zz = this.z * this.z, ww = this.w * this.w;
        float xy = this.x * this.y, xz = this.x * this.z, yz = this.y * this.z, xw = this.x * this.w;
        float zw = this.z * this.w, yw = this.y * this.w, k = 1 / (xx + yy + zz + ww);
        return dest.set(
                JomlMath.fma((xx - yy - zz + ww) * k, x, JomlMath.fma(2 * (xy - zw) * k, y, (2 * (xz + yw) * k) * z)),
                JomlMath.fma(2 * (xy + zw) * k, x, JomlMath.fma((yy - xx - zz + ww) * k, y, (2 * (yz - xw) * k) * z)),
                JomlMath.fma(2 * (xz - yw) * k, x, JomlMath.fma(2 * (yz + xw) * k, y, ((zz - xx - yy + ww) * k) * z)));
    }

    public Quaternionf setFromNormalized(Matrix3f mat) {
        setFromNormalized(mat.m00, mat.m01, mat.m02, mat.m10, mat.m11, mat.m12, mat.m20, mat.m21, mat.m22);
        return this;
    }

    public Quaternionf setFromNormalized(Matrix4f mat) {
        setFromNormalized(mat.m00(), mat.m01(), mat.m02(), mat.m10(), mat.m11(), mat.m12(), mat.m20(), mat.m21(),
                mat.m22());
        return this;
    }

    public Quaternionf setFromUnnormalized(Matrix3f mat) {
        float nm00 = mat.m00, nm01 = mat.m01, nm02 = mat.m02;
        float nm10 = mat.m10, nm11 = mat.m11, nm12 = mat.m12;
        float nm20 = mat.m20, nm21 = mat.m21, nm22 = mat.m22;
        float lenX = JomlMath.invsqrt(nm00 * nm00 + nm01 * nm01 + nm02 * nm02);
        float lenY = JomlMath.invsqrt(nm10 * nm10 + nm11 * nm11 + nm12 * nm12);
        float lenZ = JomlMath.invsqrt(nm20 * nm20 + nm21 * nm21 + nm22 * nm22);
        setFromNormalized(nm00 * lenX, nm01 * lenX, nm02 * lenX, nm10 * lenY, nm11 * lenY, nm12 * lenY,
                nm20 * lenZ, nm21 * lenZ, nm22 * lenZ);
        return this;
    }

    private void setFromNormalized(float m00, float m01, float m02, float m10, float m11, float m12,
                                   float m20, float m21, float m22) {
        float t;
        float tr = m00 + m11 + m22;
        if (tr >= 0.0f) {
            t = JomlMath.sqrt(tr + 1.0f);
            w = t * 0.5f;
            t = 0.5f / t;
            x = (m12 - m21) * t;
            y = (m20 - m02) * t;
            z = (m01 - m10) * t;
        } else if (m00 >= m11 && m00 >= m22) {
            t = JomlMath.sqrt(m00 - (m11 + m22) + 1.0f);
            x = t * 0.5f;
            t = 0.5f / t;
            y = (m10 + m01) * t;
            z = (m02 + m20) * t;
            w = (m12 - m21) * t;
        } else if (m11 > m22) {
            t = JomlMath.sqrt(m11 - (m22 + m00) + 1.0f);
            y = t * 0.5f;
            t = 0.5f / t;
            z = (m21 + m12) * t;
            x = (m10 + m01) * t;
            w = (m20 - m02) * t;
        } else {
            t = JomlMath.sqrt(m22 - (m00 + m11) + 1.0f);
            z = t * 0.5f;
            t = 0.5f / t;
            x = (m02 + m20) * t;
            y = (m21 + m12) * t;
            w = (m01 - m10) * t;
        }
    }

    public Matrix3f get(Matrix3f dest) {
        return dest.set(this);
    }

    public Matrix4f get(Matrix4f dest) {
        return dest.set(this);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        Quaternionf o = (Quaternionf) obj;
        return Float.floatToIntBits(w) == Float.floatToIntBits(o.w)
                && Float.floatToIntBits(x) == Float.floatToIntBits(o.x)
                && Float.floatToIntBits(y) == Float.floatToIntBits(o.y)
                && Float.floatToIntBits(z) == Float.floatToIntBits(o.z);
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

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

// JOML 1.10.5 org.joml.Math 在默认选项下（不开 fastmath、不用 Math.fma）的行为
final class JomlMath {

    static final float PI_f = (float) java.lang.Math.PI;
    static final float PI2_f = PI_f * 2.0f;
    static final float PIHalf_f = (float) (java.lang.Math.PI * 0.5);

    private JomlMath() {
    }

    static float sin(float rad) {
        return (float) java.lang.Math.sin(rad);
    }

    static float cos(float rad) {
        return (float) java.lang.Math.cos(rad);
    }

    static float cosFromSin(float sin, float angle) {
        float cos = sqrt(1.0f - sin * sin);
        float a = angle + PIHalf_f;
        float b = a - (int) (a / PI2_f) * PI2_f;
        if (b < 0.0) {
            b = PI2_f + b;
        }
        if (b >= PI_f) {
            return -cos;
        }
        return cos;
    }

    static float sqrt(float r) {
        return (float) java.lang.Math.sqrt(r);
    }

    static float invsqrt(float r) {
        return 1.0f / (float) java.lang.Math.sqrt(r);
    }

    static float tan(float r) {
        return (float) java.lang.Math.tan(r);
    }

    static float atan2(float y, float x) {
        return (float) java.lang.Math.atan2(y, x);
    }

    static float fma(float a, float b, float c) {
        return a * b + c;
    }

    static float lerp(float a, float b, float t) {
        return fma(b - a, t, a);
    }

    static boolean absEqualsOne(float r) {
        return (Float.floatToRawIntBits(r) & 0x7FFFFFFF) == 0x3F800000;
    }

    static String format(float f) {
        return Float.toString(f);
    }
}

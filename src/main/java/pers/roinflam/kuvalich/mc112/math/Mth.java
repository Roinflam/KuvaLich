package pers.roinflam.kuvalich.mc112.math;

// 1.20.1 Mth 里本模组用到的部分，算法逐个照抄（sin / cos 查同一张 65536 格的表，atan2 是同一个快速近似），
// 结果和 1.20.1 一位不差。1.12.2 的 MathHelper 名字和重载都不一样，所以不直接转调。
public final class Mth {

    public static final float PI = (float) Math.PI;
    public static final float HALF_PI = (float) Math.PI / 2F;
    public static final float TWO_PI = (float) Math.PI * 2F;
    public static final float DEG_TO_RAD = (float) Math.PI / 180F;
    public static final float RAD_TO_DEG = 180F / (float) Math.PI;
    public static final float EPSILON = 1.0E-5F;
    public static final float SQRT_OF_TWO = (float) Math.sqrt(2.0);

    private static final float[] SIN = new float[65536];
    // 4805340802404319232L 是 2^44 的位型，atan2 靠它把小数部分挪到尾数低位查表
    private static final double FRAC_BIAS = Double.longBitsToDouble(4805340802404319232L);
    private static final double[] ASIN_TAB = new double[257];
    private static final double[] COS_TAB = new double[257];

    static {
        for (int i = 0; i < SIN.length; ++i) {
            SIN[i] = (float) Math.sin((double) i * Math.PI * 2.0D / 65536.0D);
        }
        for (int i = 0; i < 257; ++i) {
            double d1 = Math.asin((double) i / 256.0D);
            COS_TAB[i] = Math.cos(d1);
            ASIN_TAB[i] = d1;
        }
    }

    private Mth() {
    }

    public static float sin(float v) {
        return SIN[(int) (v * 10430.378F) & 0xFFFF];
    }

    public static float cos(float v) {
        return SIN[(int) (v * 10430.378F + 16384.0F) & 0xFFFF];
    }

    public static float sqrt(float v) {
        return (float) Math.sqrt(v);
    }

    public static int floor(float v) {
        int i = (int) v;
        return v < (float) i ? i - 1 : i;
    }

    public static int floor(double v) {
        int i = (int) v;
        return v < (double) i ? i - 1 : i;
    }

    public static long lfloor(double v) {
        long i = (long) v;
        return v < (double) i ? i - 1L : i;
    }

    public static float abs(float v) {
        return Math.abs(v);
    }

    public static int abs(int v) {
        return Math.abs(v);
    }

    public static int ceil(float v) {
        int i = (int) v;
        return v > (float) i ? i + 1 : i;
    }

    public static int ceil(double v) {
        int i = (int) v;
        return v > (double) i ? i + 1 : i;
    }

    public static int clamp(int v, int min, int max) {
        return Math.min(Math.max(v, min), max);
    }

    public static long clamp(long v, long min, long max) {
        return Math.min(Math.max(v, min), max);
    }

    public static float clamp(float v, float min, float max) {
        return v < min ? min : Math.min(v, max);
    }

    public static double clamp(double v, double min, double max) {
        return v < min ? min : Math.min(v, max);
    }

    public static double clampedLerp(double start, double end, double delta) {
        if (delta < 0.0D) {
            return start;
        }
        return delta > 1.0D ? end : lerp(delta, start, end);
    }

    public static float clampedLerp(float start, float end, float delta) {
        if (delta < 0.0F) {
            return start;
        }
        return delta > 1.0F ? end : lerp(delta, start, end);
    }

    public static int positiveModulo(int a, int b) {
        return Math.floorMod(a, b);
    }

    public static float positiveModulo(float a, float b) {
        return (a % b + b) % b;
    }

    public static double positiveModulo(double a, double b) {
        return (a % b + b) % b;
    }

    public static int wrapDegrees(int v) {
        int i = v % 360;
        if (i >= 180) {
            i -= 360;
        }
        if (i < -180) {
            i += 360;
        }
        return i;
    }

    public static float wrapDegrees(float v) {
        float f = v % 360.0F;
        if (f >= 180.0F) {
            f -= 360.0F;
        }
        if (f < -180.0F) {
            f += 360.0F;
        }
        return f;
    }

    public static double wrapDegrees(double v) {
        double d = v % 360.0D;
        if (d >= 180.0D) {
            d -= 360.0D;
        }
        if (d < -180.0D) {
            d += 360.0D;
        }
        return d;
    }

    public static float degreesDifference(float a, float b) {
        return wrapDegrees(b - a);
    }

    public static float degreesDifferenceAbs(float a, float b) {
        return abs(degreesDifference(a, b));
    }

    public static float frac(float v) {
        return v - (float) floor(v);
    }

    public static double frac(double v) {
        return v - (double) lfloor(v);
    }

    public static double inverseLerp(double v, double start, double end) {
        return (v - start) / (end - start);
    }

    public static float inverseLerp(float v, float start, float end) {
        return (v - start) / (end - start);
    }

    public static double atan2(double y, double x) {
        double d0 = x * x + y * y;
        if (Double.isNaN(d0)) {
            return Double.NaN;
        }
        boolean negY = y < 0.0D;
        if (negY) {
            y = -y;
        }
        boolean negX = x < 0.0D;
        if (negX) {
            x = -x;
        }
        boolean swap = y > x;
        if (swap) {
            double t = x;
            x = y;
            y = t;
        }
        double inv = fastInvSqrt(d0);
        x *= inv;
        y *= inv;
        double d2 = FRAC_BIAS + y;
        int i = (int) Double.doubleToRawLongBits(d2);
        double d3 = ASIN_TAB[i];
        double d4 = COS_TAB[i];
        double d5 = d2 - FRAC_BIAS;
        double d6 = y * d4 - x * d5;
        double d7 = (6.0D + d6 * d6) * d6 * 0.16666666666666666D;
        double r = d3 + d7;
        if (swap) {
            r = (Math.PI / 2D) - r;
        }
        if (negX) {
            r = Math.PI - r;
        }
        if (negY) {
            r = -r;
        }
        return r;
    }

    public static float invSqrt(float v) {
        return 1.0F / (float) Math.sqrt(v);
    }

    public static double invSqrt(double v) {
        return 1.0D / Math.sqrt(v);
    }

    public static double fastInvSqrt(double v) {
        double half = 0.5D * v;
        long i = Double.doubleToRawLongBits(v);
        i = 6910469410427058090L - (i >> 1);
        v = Double.longBitsToDouble(i);
        return v * (1.5D - half * v * v);
    }

    public static float fastInvCubeRoot(float v) {
        int i = Float.floatToIntBits(v);
        i = 1419967116 - i / 3;
        float f = Float.intBitsToFloat(i);
        f = 0.6666667F * f + 1.0F / (3.0F * f * f * v);
        return 0.6666667F * f + 1.0F / (3.0F * f * f * v);
    }

    public static int hsvToRgb(float hue, float saturation, float value) {
        int i = (int) (hue * 6.0F) % 6;
        float f = hue * 6.0F - (float) i;
        float f1 = value * (1.0F - saturation);
        float f2 = value * (1.0F - f * saturation);
        float f3 = value * (1.0F - (1.0F - f) * saturation);
        float r;
        float g;
        float b;
        switch (i) {
            case 0:
                r = value;
                g = f3;
                b = f1;
                break;
            case 1:
                r = f2;
                g = value;
                b = f1;
                break;
            case 2:
                r = f1;
                g = value;
                b = f3;
                break;
            case 3:
                r = f1;
                g = f2;
                b = value;
                break;
            case 4:
                r = f3;
                g = f1;
                b = value;
                break;
            case 5:
                r = value;
                g = f1;
                b = f2;
                break;
            default:
                throw new RuntimeException("Something went wrong when converting from HSV to RGB. Input was "
                        + hue + ", " + saturation + ", " + value);
        }
        return clamp((int) (r * 255.0F), 0, 255) << 16 | clamp((int) (g * 255.0F), 0, 255) << 8
                | clamp((int) (b * 255.0F), 0, 255);
    }

    public static int lerpInt(float delta, int start, int end) {
        return start + floor(delta * (float) (end - start));
    }

    public static float lerp(float delta, float start, float end) {
        return start + delta * (end - start);
    }

    public static double lerp(double delta, double start, double end) {
        return start + delta * (end - start);
    }

    public static float rotLerp(float delta, float start, float end) {
        return start + delta * wrapDegrees(end - start);
    }

    public static float square(float v) {
        return v * v;
    }

    public static double square(double v) {
        return v * v;
    }

    public static int square(int v) {
        return v * v;
    }

    public static long square(long v) {
        return v * v;
    }

    public static double map(double v, double fromMin, double fromMax, double toMin, double toMax) {
        return lerp(inverseLerp(v, fromMin, fromMax), toMin, toMax);
    }

    public static float map(float v, float fromMin, float fromMax, float toMin, float toMax) {
        return lerp(inverseLerp(v, fromMin, fromMax), toMin, toMax);
    }

    public static double clampedMap(double v, double fromMin, double fromMax, double toMin, double toMax) {
        return clampedLerp(toMin, toMax, inverseLerp(v, fromMin, fromMax));
    }

    public static float clampedMap(float v, float fromMin, float fromMax, float toMin, float toMax) {
        return clampedLerp(toMin, toMax, inverseLerp(v, fromMin, fromMax));
    }
}

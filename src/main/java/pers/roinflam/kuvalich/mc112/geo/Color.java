package pers.roinflam.kuvalich.mc112.geo;

/** 1.20.1 GeckoLib 4 的 {@code Color}（record，ARGB 打包成一个 int），取整方式照 4。 */
public final class Color {

    public static final Color WHITE = new Color(0xFFFFFFFF);
    public static final Color BLACK = new Color(0xFF000000);

    private final int argbInt;

    public Color(int argbInt) {
        this.argbInt = argbInt;
    }

    public static Color ofOpaque(int color) {
        return new Color(0xFF000000 | color);
    }

    public static Color ofARGB(int argb) {
        return new Color(argb);
    }

    public static Color ofRGB(float red, float green, float blue) {
        return ofRGBA(red, green, blue, 1.0F);
    }

    public static Color ofRGB(int r, int g, int b) {
        return ofRGBA(r, g, b, 255);
    }

    public static Color ofRGBA(float r, float g, float b, float a) {
        return ofRGBA((int) (r * 255f + 0.5), (int) (g * 255f + 0.5f), (int) (b * 255f + 0.5f), (int) (a * 255f + 0.5f));
    }

    public static Color ofRGBA(int r, int g, int b, int a) {
        return new Color(((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF));
    }

    public int argbInt() {
        return this.argbInt;
    }

    public int getColor() {
        return this.argbInt;
    }

    public int getAlpha() {
        return this.argbInt >> 24 & 0xFF;
    }

    public float getAlphaFloat() {
        return getAlpha() / 255f;
    }

    public int getRed() {
        return this.argbInt >> 16 & 0xFF;
    }

    public float getRedFloat() {
        return getRed() / 255f;
    }

    public int getGreen() {
        return this.argbInt >> 8 & 0xFF;
    }

    public float getGreenFloat() {
        return getGreen() / 255f;
    }

    public int getBlue() {
        return this.argbInt & 0xFF;
    }

    public float getBlueFloat() {
        return getBlue() / 255f;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Color && ((Color) other).argbInt == this.argbInt;
    }

    @Override
    public int hashCode() {
        return this.argbInt;
    }

    @Override
    public String toString() {
        return String.format("Color[%08X]", this.argbInt);
    }
}

package java.awt;

import java.io.Serializable;

/**
 * Functional stub of {@code java.awt.Color} for Android.
 *
 * OpenPDF (an iText fork) subclasses and uses {@code java.awt.Color} in its PDF
 * color handling (e.g. {@code ExtendedColor}/{@code GrayColor}). Android ships no
 * {@code java.awt} package, so without this stub OpenPDF's PDF-encryption path
 * (PdfStamper -> PdfWriter -> PdfContentByte -> GrayColor) crashes with
 * {@code NoClassDefFoundError} / {@code NoSuchMethodError}.
 *
 * This stub stores the color as an ARGB {@code int} and provides the constructors
 * and accessor methods OpenPDF actually invokes. Exact colorimetry is irrelevant
 * here: the values only feed PDF color spaces, never on-screen rendering.
 */
public class Color implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final Color black = new Color(0, 0, 0);
    public static final Color blue = new Color(0, 0, 255);
    public static final Color cyan = new Color(0, 255, 255);
    public static final Color darkGray = new Color(64, 64, 64);
    public static final Color gray = new Color(128, 128, 128);
    public static final Color green = new Color(0, 255, 0);
    public static final Color lightGray = new Color(192, 192, 192);
    public static final Color magenta = new Color(255, 0, 255);
    public static final Color orange = new Color(255, 200, 0);
    public static final Color pink = new Color(255, 175, 175);
    public static final Color red = new Color(255, 0, 0);
    public static final Color white = new Color(255, 255, 255);
    public static final Color yellow = new Color(255, 255, 0);

    private int value; // ARGB, alpha in the high byte

    public Color(int r, int g, int b) {
        this(r, g, b, 255);
    }

    public Color(int r, int g, int b, int a) {
        value = (clamp(a) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    public Color(int rgb) {
        value = (rgb & 0x00FFFFFF) | 0xFF000000;
    }

    public Color(float r, float g, float b) {
        this(r, g, b, 1.0f);
    }

    public Color(float r, float g, float b, float a) {
        value = (float2int(a) << 24) | (float2int(r) << 16) | (float2int(g) << 8) | float2int(b);
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    private static int float2int(float f) {
        float c = f < 0.0f ? 0.0f : (f > 1.0f ? 1.0f : f);
        int i = Math.round(c * 255.0f);
        return i < 0 ? 0 : (i > 255 ? 255 : i);
    }

    public int getRGB() {
        return value;
    }

    public int getAlpha() {
        return (value >>> 24) & 0xFF;
    }

    public int getRed() {
        return (value >> 16) & 0xFF;
    }

    public int getGreen() {
        return (value >> 8) & 0xFF;
    }

    public int getBlue() {
        return value & 0xFF;
    }

    public Color darker() {
        return new Color(getRed() * 3 / 5, getGreen() * 3 / 5, getBlue() * 3 / 5);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Color && ((Color) o).value == value;
    }

    @Override
    public int hashCode() {
        return value;
    }

    @Override
    public String toString() {
        return getClass().getName() + "[r=" + getRed() + ",g=" + getGreen()
                + ",b=" + getBlue() + ",a=" + getAlpha() + "]";
    }
}
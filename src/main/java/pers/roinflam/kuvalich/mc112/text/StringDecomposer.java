package pers.roinflam.kuvalich.mc112.text;

import net.minecraft.util.text.TextFormatting;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

// 照 1.20.1 StringDecomposer：逐码点拆字，落单的代理字符换成替换符，§ 格式符按旧式规则改样式
public final class StringDecomposer {

    private static final int REPLACEMENT_CHAR = 0xFFFD;
    private static final char SECTION_SIGN = (char) 167;
    private static final Optional<Object> STOP_ITERATION = Optional.of(Boolean.TRUE);
    private static final Map<Character, TextFormatting> BY_CODE = new HashMap<>();

    static {
        for (TextFormatting f : TextFormatting.values()) {
            // 1.12.2 的 toString 是「§ + 代码」
            BY_CODE.put(Character.toLowerCase(f.toString().charAt(1)), f);
        }
    }

    private StringDecomposer() {
    }

    @Nullable
    public static TextFormatting formattingByCode(char code) {
        return BY_CODE.get(Character.toLowerCase(code));
    }

    private static boolean feedChar(Style style, FormattedCharSink sink, int index, char c) {
        return Character.isSurrogate(c) ? sink.accept(index, style, REPLACEMENT_CHAR) : sink.accept(index, style, c);
    }

    public static boolean iterate(String text, Style style, FormattedCharSink sink) {
        int n = text.length();
        for (int j = 0; j < n; ++j) {
            char c0 = text.charAt(j);
            if (Character.isHighSurrogate(c0)) {
                if (j + 1 >= n) {
                    if (!sink.accept(j, style, REPLACEMENT_CHAR)) {
                        return false;
                    }
                    break;
                }
                char c1 = text.charAt(j + 1);
                if (Character.isLowSurrogate(c1)) {
                    if (!sink.accept(j, style, Character.toCodePoint(c0, c1))) {
                        return false;
                    }
                    ++j;
                } else if (!sink.accept(j, style, REPLACEMENT_CHAR)) {
                    return false;
                }
            } else if (!feedChar(style, sink, j, c0)) {
                return false;
            }
        }
        return true;
    }

    public static boolean iterateBackwards(String text, Style style, FormattedCharSink sink) {
        for (int j = text.length() - 1; j >= 0; --j) {
            char c0 = text.charAt(j);
            if (Character.isLowSurrogate(c0)) {
                if (j - 1 < 0) {
                    if (!sink.accept(0, style, REPLACEMENT_CHAR)) {
                        return false;
                    }
                    break;
                }
                char c1 = text.charAt(j - 1);
                if (Character.isHighSurrogate(c1)) {
                    --j;
                    if (!sink.accept(j, style, Character.toCodePoint(c1, c0))) {
                        return false;
                    }
                } else if (!sink.accept(j, style, REPLACEMENT_CHAR)) {
                    return false;
                }
            } else if (!feedChar(style, sink, j, c0)) {
                return false;
            }
        }
        return true;
    }

    public static boolean iterateFormatted(String text, Style style, FormattedCharSink sink) {
        return iterateFormatted(text, 0, style, sink);
    }

    public static boolean iterateFormatted(String text, int start, Style style, FormattedCharSink sink) {
        return iterateFormatted(text, start, style, style, sink);
    }

    public static boolean iterateFormatted(String text, int start, Style style, Style resetStyle,
                                           FormattedCharSink sink) {
        int n = text.length();
        Style current = style;
        for (int j = start; j < n; ++j) {
            char c0 = text.charAt(j);
            if (c0 == SECTION_SIGN) {
                if (j + 1 >= n) {
                    break;
                }
                TextFormatting f = formattingByCode(text.charAt(j + 1));
                if (f != null) {
                    current = f == TextFormatting.RESET ? resetStyle : current.applyLegacyFormat(f);
                }
                ++j;
            } else if (Character.isHighSurrogate(c0)) {
                if (j + 1 >= n) {
                    if (!sink.accept(j, current, REPLACEMENT_CHAR)) {
                        return false;
                    }
                    break;
                }
                char c2 = text.charAt(j + 1);
                if (Character.isLowSurrogate(c2)) {
                    if (!sink.accept(j, current, Character.toCodePoint(c0, c2))) {
                        return false;
                    }
                    ++j;
                } else if (!sink.accept(j, current, REPLACEMENT_CHAR)) {
                    return false;
                }
            } else if (!feedChar(current, sink, j, c0)) {
                return false;
            }
        }
        return true;
    }

    public static boolean iterateFormatted(FormattedText text, Style style, FormattedCharSink sink) {
        return !text.visit((s, str) -> iterateFormatted(str, 0, s, sink) ? Optional.empty() : STOP_ITERATION,
                style).isPresent();
    }

    public static String filterBrokenSurrogates(String text) {
        StringBuilder sb = new StringBuilder();
        iterate(text, Style.EMPTY, (i, s, cp) -> {
            sb.appendCodePoint(cp);
            return true;
        });
        return sb.toString();
    }

    public static String getPlainText(FormattedText text) {
        StringBuilder sb = new StringBuilder();
        iterateFormatted(text, Style.EMPTY, (i, s, cp) -> {
            sb.appendCodePoint(cp);
            return true;
        });
        return sb.toString();
    }
}

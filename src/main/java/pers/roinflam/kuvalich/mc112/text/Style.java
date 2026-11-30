package pers.roinflam.kuvalich.mc112.text;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Objects;

// 1.20.1 Style 的纯数据版，两端通用。点击、悬停事件本模组没用到，没带。
public final class Style {

    public static final ResourceLocation DEFAULT_FONT = new ResourceLocation("minecraft", "default");
    public static final Style EMPTY = new Style(null, null, null, null, null, null, null, null);

    @Nullable
    final TextColor color;
    @Nullable
    final Boolean bold;
    @Nullable
    final Boolean italic;
    @Nullable
    final Boolean underlined;
    @Nullable
    final Boolean strikethrough;
    @Nullable
    final Boolean obfuscated;
    @Nullable
    final String insertion;
    @Nullable
    final ResourceLocation font;

    private Style(@Nullable TextColor color, @Nullable Boolean bold, @Nullable Boolean italic,
                  @Nullable Boolean underlined, @Nullable Boolean strikethrough, @Nullable Boolean obfuscated,
                  @Nullable String insertion, @Nullable ResourceLocation font) {
        this.color = color;
        this.bold = bold;
        this.italic = italic;
        this.underlined = underlined;
        this.strikethrough = strikethrough;
        this.obfuscated = obfuscated;
        this.insertion = insertion;
        this.font = font;
    }

    @Nullable
    public TextColor getColor() {
        return color;
    }

    public boolean isBold() {
        return bold == Boolean.TRUE;
    }

    public boolean isItalic() {
        return italic == Boolean.TRUE;
    }

    public boolean isStrikethrough() {
        return strikethrough == Boolean.TRUE;
    }

    public boolean isUnderlined() {
        return underlined == Boolean.TRUE;
    }

    public boolean isObfuscated() {
        return obfuscated == Boolean.TRUE;
    }

    public boolean isEmpty() {
        return this == EMPTY;
    }

    @Nullable
    public String getInsertion() {
        return insertion;
    }

    @Nonnull
    public ResourceLocation getFont() {
        return font != null ? font : DEFAULT_FONT;
    }

    @Nonnull
    public Style withColor(@Nullable TextColor c) {
        return new Style(c, bold, italic, underlined, strikethrough, obfuscated, insertion, font);
    }

    @Nonnull
    public Style withColor(@Nullable TextFormatting f) {
        return withColor(f != null ? TextColor.fromLegacyFormat(f) : null);
    }

    @Nonnull
    public Style withColor(int rgb) {
        return withColor(TextColor.fromRgb(rgb));
    }

    @Nonnull
    public Style withBold(@Nullable Boolean v) {
        return new Style(color, v, italic, underlined, strikethrough, obfuscated, insertion, font);
    }

    @Nonnull
    public Style withItalic(@Nullable Boolean v) {
        return new Style(color, bold, v, underlined, strikethrough, obfuscated, insertion, font);
    }

    @Nonnull
    public Style withUnderlined(@Nullable Boolean v) {
        return new Style(color, bold, italic, v, strikethrough, obfuscated, insertion, font);
    }

    @Nonnull
    public Style withStrikethrough(@Nullable Boolean v) {
        return new Style(color, bold, italic, underlined, v, obfuscated, insertion, font);
    }

    @Nonnull
    public Style withObfuscated(@Nullable Boolean v) {
        return new Style(color, bold, italic, underlined, strikethrough, v, insertion, font);
    }

    @Nonnull
    public Style withInsertion(@Nullable String v) {
        return new Style(color, bold, italic, underlined, strikethrough, obfuscated, v, font);
    }

    @Nonnull
    public Style withFont(@Nullable ResourceLocation v) {
        return new Style(color, bold, italic, underlined, strikethrough, obfuscated, insertion, v);
    }

    @Nonnull
    public Style applyFormat(@Nonnull TextFormatting f) {
        return applyFormats(f);
    }

    // 旧式格式符（§ 代码）：颜色会把粗体、斜体这些清掉
    @Nonnull
    public Style applyLegacyFormat(@Nonnull TextFormatting f) {
        Boolean b = bold, i = italic, s = strikethrough, u = underlined, o = obfuscated;
        TextColor c = color;
        switch (f) {
            case OBFUSCATED:
                o = true;
                break;
            case BOLD:
                b = true;
                break;
            case STRIKETHROUGH:
                s = true;
                break;
            case UNDERLINE:
                u = true;
                break;
            case ITALIC:
                i = true;
                break;
            case RESET:
                return EMPTY;
            default:
                o = false;
                b = false;
                s = false;
                u = false;
                i = false;
                c = TextColor.fromLegacyFormat(f);
        }
        return new Style(c, b, i, u, s, o, insertion, font);
    }

    @Nonnull
    public Style applyFormats(@Nonnull TextFormatting... formats) {
        Boolean b = bold, i = italic, s = strikethrough, u = underlined, o = obfuscated;
        TextColor c = color;
        for (TextFormatting f : formats) {
            switch (f) {
                case OBFUSCATED:
                    o = true;
                    break;
                case BOLD:
                    b = true;
                    break;
                case STRIKETHROUGH:
                    s = true;
                    break;
                case UNDERLINE:
                    u = true;
                    break;
                case ITALIC:
                    i = true;
                    break;
                case RESET:
                    return EMPTY;
                default:
                    c = TextColor.fromLegacyFormat(f);
            }
        }
        return new Style(c, b, i, u, s, o, insertion, font);
    }

    // 自己没设的项从 parent 继承
    @Nonnull
    public Style applyTo(@Nonnull Style parent) {
        if (this == EMPTY) {
            return parent;
        }
        if (parent == EMPTY) {
            return this;
        }
        return new Style(
                color != null ? color : parent.color,
                bold != null ? bold : parent.bold,
                italic != null ? italic : parent.italic,
                underlined != null ? underlined : parent.underlined,
                strikethrough != null ? strikethrough : parent.strikethrough,
                obfuscated != null ? obfuscated : parent.obfuscated,
                insertion != null ? insertion : parent.insertion,
                font != null ? font : parent.font);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Style)) {
            return false;
        }
        Style s = (Style) o;
        return isBold() == s.isBold()
                && Objects.equals(getColor(), s.getColor())
                && isItalic() == s.isItalic()
                && isObfuscated() == s.isObfuscated()
                && isStrikethrough() == s.isStrikethrough()
                && isUnderlined() == s.isUnderlined()
                && Objects.equals(getInsertion(), s.getInsertion())
                && Objects.equals(getFont(), s.getFont());
    }

    @Override
    public int hashCode() {
        return Objects.hash(color, bold, italic, underlined, strikethrough, obfuscated, insertion);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("{");
        append(sb, "color", color);
        append(sb, "bold", bold);
        append(sb, "italic", italic);
        append(sb, "underlined", underlined);
        append(sb, "strikethrough", strikethrough);
        append(sb, "obfuscated", obfuscated);
        append(sb, "insertion", insertion);
        append(sb, "font", font);
        return sb.append('}').toString();
    }

    private static void append(StringBuilder sb, String name, @Nullable Object value) {
        if (value == null) {
            return;
        }
        if (sb.length() > 1) {
            sb.append(',');
        }
        sb.append(name).append('=').append(value);
    }
}

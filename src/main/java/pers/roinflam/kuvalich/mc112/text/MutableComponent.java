package pers.roinflam.kuvalich.mc112.text;

import net.minecraft.util.text.TextFormatting;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;

public final class MutableComponent implements Component {

    private final ComponentContents contents;
    private final List<Component> siblings;
    private Style style;

    MutableComponent(ComponentContents contents, List<Component> siblings, Style style) {
        this.contents = contents;
        this.siblings = siblings;
        this.style = style;
    }

    @Nonnull
    public static MutableComponent create(@Nonnull ComponentContents contents) {
        return new MutableComponent(contents, new ArrayList<>(), Style.EMPTY);
    }

    @Override
    public ComponentContents getContents() {
        return contents;
    }

    @Override
    public List<Component> getSiblings() {
        return siblings;
    }

    public MutableComponent setStyle(Style style) {
        this.style = style;
        return this;
    }

    @Override
    public Style getStyle() {
        return style;
    }

    public MutableComponent append(String text) {
        return append(Component.literal(text));
    }

    public MutableComponent append(Component sibling) {
        siblings.add(sibling);
        return this;
    }

    public MutableComponent withStyle(UnaryOperator<Style> op) {
        setStyle(op.apply(getStyle()));
        return this;
    }

    public MutableComponent withStyle(Style s) {
        setStyle(s.applyTo(getStyle()));
        return this;
    }

    public MutableComponent withStyle(TextFormatting... formats) {
        setStyle(getStyle().applyFormats(formats));
        return this;
    }

    public MutableComponent withStyle(TextFormatting format) {
        setStyle(getStyle().applyFormat(format));
        return this;
    }

    // 不缓存：拆出来的序列每次遍历都现取翻译，切语言后照样对
    @Override
    public FormattedCharSequence getVisualOrderText() {
        return TextLanguage.getVisualOrder(this);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MutableComponent)) {
            return false;
        }
        MutableComponent m = (MutableComponent) o;
        return contents.equals(m.contents) && style.equals(m.style) && siblings.equals(m.siblings);
    }

    @Override
    public int hashCode() {
        return Objects.hash(contents, style, siblings);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(contents.toString());
        boolean hasStyle = !style.isEmpty();
        boolean hasSiblings = !siblings.isEmpty();
        if (hasStyle || hasSiblings) {
            sb.append('[');
            if (hasStyle) {
                sb.append("style=").append(style);
            }
            if (hasStyle && hasSiblings) {
                sb.append(", ");
            }
            if (hasSiblings) {
                sb.append("siblings=").append(siblings);
            }
            sb.append(']');
        }
        return sb.toString();
    }
}

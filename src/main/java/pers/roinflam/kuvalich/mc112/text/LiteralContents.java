package pers.roinflam.kuvalich.mc112.text;

import javax.annotation.Nonnull;
import java.util.Optional;

public final class LiteralContents implements ComponentContents {

    private final String text;

    public LiteralContents(@Nonnull String text) {
        this.text = text;
    }

    @Nonnull
    public String text() {
        return text;
    }

    @Override
    public <T> Optional<T> visit(FormattedText.ContentConsumer<T> consumer) {
        return consumer.accept(text);
    }

    @Override
    public <T> Optional<T> visit(FormattedText.StyledContentConsumer<T> consumer, Style style) {
        return consumer.accept(style, text);
    }

    @Override
    public boolean equals(Object o) {
        return this == o || o instanceof LiteralContents && text.equals(((LiteralContents) o).text);
    }

    @Override
    public int hashCode() {
        return text.hashCode();
    }

    @Override
    public String toString() {
        return "literal{" + text + "}";
    }
}

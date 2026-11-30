package pers.roinflam.kuvalich.mc112.text;

import java.util.Optional;

public interface ComponentContents {

    ComponentContents EMPTY = new ComponentContents() {
        @Override
        public String toString() {
            return "empty";
        }
    };

    default <T> Optional<T> visit(FormattedText.StyledContentConsumer<T> consumer, Style style) {
        return Optional.empty();
    }

    default <T> Optional<T> visit(FormattedText.ContentConsumer<T> consumer) {
        return Optional.empty();
    }
}

package pers.roinflam.kuvalich.mc112.text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public interface FormattedText {

    Optional<Boolean> STOP_ITERATION = Optional.of(Boolean.TRUE);

    FormattedText EMPTY = new FormattedText() {
        @Override
        public <T> Optional<T> visit(ContentConsumer<T> consumer) {
            return Optional.empty();
        }

        @Override
        public <T> Optional<T> visit(StyledContentConsumer<T> consumer, Style style) {
            return Optional.empty();
        }
    };

    <T> Optional<T> visit(ContentConsumer<T> consumer);

    <T> Optional<T> visit(StyledContentConsumer<T> consumer, Style style);

    static FormattedText of(String text) {
        return new FormattedText() {
            @Override
            public <T> Optional<T> visit(ContentConsumer<T> consumer) {
                return consumer.accept(text);
            }

            @Override
            public <T> Optional<T> visit(StyledContentConsumer<T> consumer, Style style) {
                return consumer.accept(style, text);
            }
        };
    }

    static FormattedText of(String text, Style own) {
        return new FormattedText() {
            @Override
            public <T> Optional<T> visit(ContentConsumer<T> consumer) {
                return consumer.accept(text);
            }

            @Override
            public <T> Optional<T> visit(StyledContentConsumer<T> consumer, Style style) {
                return consumer.accept(own.applyTo(style), text);
            }
        };
    }

    static FormattedText composite(FormattedText... parts) {
        return composite(Collections.unmodifiableList(new ArrayList<>(Arrays.asList(parts))));
    }

    static FormattedText composite(List<? extends FormattedText> parts) {
        return new FormattedText() {
            @Override
            public <T> Optional<T> visit(ContentConsumer<T> consumer) {
                for (FormattedText part : parts) {
                    Optional<T> r = part.visit(consumer);
                    if (r.isPresent()) {
                        return r;
                    }
                }
                return Optional.empty();
            }

            @Override
            public <T> Optional<T> visit(StyledContentConsumer<T> consumer, Style style) {
                for (FormattedText part : parts) {
                    Optional<T> r = part.visit(consumer, style);
                    if (r.isPresent()) {
                        return r;
                    }
                }
                return Optional.empty();
            }
        };
    }

    default String getString() {
        StringBuilder sb = new StringBuilder();
        visit(s -> {
            sb.append(s);
            return Optional.empty();
        });
        return sb.toString();
    }

    interface ContentConsumer<T> {
        Optional<T> accept(String text);
    }

    interface StyledContentConsumer<T> {
        Optional<T> accept(Style style, String text);
    }
}

package pers.roinflam.kuvalich.mc112.text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.IntUnaryOperator;

// 1.20.1 FormattedCharSequence。放在文字包而不是界面包：Component.getVisualOrderText 两端都要能编译。
@FunctionalInterface
public interface FormattedCharSequence {

    FormattedCharSequence EMPTY = sink -> true;

    boolean accept(FormattedCharSink sink);

    static FormattedCharSequence codepoint(int codepoint, Style style) {
        return sink -> sink.accept(0, style, codepoint);
    }

    static FormattedCharSequence forward(String text, Style style) {
        return text.isEmpty() ? EMPTY : sink -> StringDecomposer.iterate(text, style, sink);
    }

    static FormattedCharSequence forward(String text, Style style, IntUnaryOperator mapper) {
        return text.isEmpty() ? EMPTY : sink -> StringDecomposer.iterate(text, style, decorateOutput(sink, mapper));
    }

    static FormattedCharSequence backward(String text, Style style) {
        return text.isEmpty() ? EMPTY : sink -> StringDecomposer.iterateBackwards(text, style, sink);
    }

    static FormattedCharSequence backward(String text, Style style, IntUnaryOperator mapper) {
        return text.isEmpty() ? EMPTY
                : sink -> StringDecomposer.iterateBackwards(text, style, decorateOutput(sink, mapper));
    }

    static FormattedCharSink decorateOutput(FormattedCharSink sink, IntUnaryOperator mapper) {
        return (index, style, cp) -> sink.accept(index, style, mapper.applyAsInt(cp));
    }

    static FormattedCharSequence composite() {
        return EMPTY;
    }

    static FormattedCharSequence composite(FormattedCharSequence only) {
        return only;
    }

    static FormattedCharSequence composite(FormattedCharSequence first, FormattedCharSequence second) {
        return fromPair(first, second);
    }

    static FormattedCharSequence composite(FormattedCharSequence... parts) {
        return fromList(Collections.unmodifiableList(new ArrayList<>(Arrays.asList(parts))));
    }

    static FormattedCharSequence composite(List<FormattedCharSequence> parts) {
        switch (parts.size()) {
            case 0:
                return EMPTY;
            case 1:
                return parts.get(0);
            case 2:
                return fromPair(parts.get(0), parts.get(1));
            default:
                return fromList(Collections.unmodifiableList(new ArrayList<>(parts)));
        }
    }

    static FormattedCharSequence fromPair(FormattedCharSequence first, FormattedCharSequence second) {
        return sink -> first.accept(sink) && second.accept(sink);
    }

    static FormattedCharSequence fromList(List<FormattedCharSequence> parts) {
        return sink -> {
            for (FormattedCharSequence part : parts) {
                if (!part.accept(sink)) {
                    return false;
                }
            }
            return true;
        };
    }
}

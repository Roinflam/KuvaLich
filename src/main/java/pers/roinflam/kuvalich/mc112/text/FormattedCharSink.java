package pers.roinflam.kuvalich.mc112.text;

@FunctionalInterface
public interface FormattedCharSink {
    boolean accept(int index, Style style, int codepoint);
}

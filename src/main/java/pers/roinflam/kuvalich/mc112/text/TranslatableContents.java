package pers.roinflam.kuvalich.mc112.text;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 照 1.20.1 TranslatableContents 拆模板：只认 %s、%n$s、%%，别的写法整串原样显示
public final class TranslatableContents implements ComponentContents {

    public static final Object[] NO_ARGS = new Object[0];
    private static final FormattedText TEXT_PERCENT = FormattedText.of("%");
    private static final FormattedText TEXT_NULL = FormattedText.of("null");
    private static final Pattern FORMAT_PATTERN = Pattern.compile("%(?:(\\d+)\\$)?([A-Za-z%]|$)");

    private final String key;
    @Nullable
    private final String fallback;
    private final Object[] args;
    @Nullable
    private String decomposedFrom;
    private List<FormattedText> decomposedParts = Collections.emptyList();

    public TranslatableContents(@Nonnull String key, @Nullable String fallback, @Nonnull Object[] args) {
        this.key = key;
        this.fallback = fallback;
        this.args = args;
    }

    // 按当前翻译串缓存：语言一换，串变了就重拆
    private synchronized List<FormattedText> decompose() {
        String s = fallback != null ? TextLanguage.getOrDefault(key, fallback) : TextLanguage.getOrDefault(key);
        if (!s.equals(decomposedFrom)) {
            List<FormattedText> parts = new ArrayList<>();
            try {
                decomposeTemplate(s, parts);
            } catch (FormatException | IllegalArgumentException e) {
                parts.clear();
                parts.add(FormattedText.of(s));
            }
            decomposedParts = Collections.unmodifiableList(parts);
            decomposedFrom = s;
        }
        return decomposedParts;
    }

    private void decomposeTemplate(String template, List<FormattedText> out) {
        Matcher matcher = FORMAT_PATTERN.matcher(template);
        int next = 0;
        int j = 0;
        while (matcher.find(j)) {
            int k = matcher.start();
            int l = matcher.end();
            if (k > j) {
                String s = template.substring(j, k);
                if (s.indexOf('%') != -1) {
                    throw new FormatException();
                }
                out.add(FormattedText.of(s));
            }
            String type = matcher.group(2);
            String whole = template.substring(k, l);
            if ("%".equals(type) && "%%".equals(whole)) {
                out.add(TEXT_PERCENT);
            } else {
                if (!"s".equals(type)) {
                    throw new FormatException();
                }
                String index = matcher.group(1);
                int i = index != null ? Integer.parseInt(index) - 1 : next++;
                out.add(getArgument(i));
            }
            j = l;
        }
        if (j < template.length()) {
            String rest = template.substring(j);
            if (rest.indexOf('%') != -1) {
                throw new FormatException();
            }
            out.add(FormattedText.of(rest));
        }
    }

    private FormattedText getArgument(int i) {
        if (i < 0 || i >= args.length) {
            throw new FormatException();
        }
        Object o = args[i];
        if (o instanceof Component) {
            return (Component) o;
        }
        return o == null ? TEXT_NULL : FormattedText.of(o.toString());
    }

    @Override
    public <T> Optional<T> visit(FormattedText.StyledContentConsumer<T> consumer, Style style) {
        for (FormattedText part : decompose()) {
            Optional<T> r = part.visit(consumer, style);
            if (r.isPresent()) {
                return r;
            }
        }
        return Optional.empty();
    }

    @Override
    public <T> Optional<T> visit(FormattedText.ContentConsumer<T> consumer) {
        for (FormattedText part : decompose()) {
            Optional<T> r = part.visit(consumer);
            if (r.isPresent()) {
                return r;
            }
        }
        return Optional.empty();
    }

    @Nonnull
    public String getKey() {
        return key;
    }

    @Nullable
    public String getFallback() {
        return fallback;
    }

    @Nonnull
    public Object[] getArgs() {
        return args;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TranslatableContents)) {
            return false;
        }
        TranslatableContents t = (TranslatableContents) o;
        return Objects.equals(key, t.key) && Objects.equals(fallback, t.fallback) && Arrays.equals(args, t.args);
    }

    @Override
    public int hashCode() {
        int i = Objects.hashCode(key);
        i = 31 * i + Objects.hashCode(fallback);
        return 31 * i + Arrays.hashCode(args);
    }

    @Override
    public String toString() {
        return "translation{key='" + key + "'" + (fallback != null ? ", fallback='" + fallback + "'" : "")
                + ", args=" + Arrays.toString(args) + "}";
    }

    private static final class FormatException extends RuntimeException {
        FormatException() {
            super(null, null, false, false);
        }
    }
}

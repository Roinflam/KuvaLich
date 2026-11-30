package pers.roinflam.kuvalich.mc112.text;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

// 取翻译串。1.12.2 的 text.translation.I18n 在客户端跟着客户端语言走（语言重载时原版会换掉它背后的表），
// 专用服上是 en_us，和 1.20.1 服务端 Language 的行为一致。测试里可以换成自己的表。
public final class TextLanguage {

    public interface Lookup {
        @Nullable
        String get(@Nonnull String key);
    }

    private static final Lookup VANILLA = new Lookup() {
        @Override
        @SuppressWarnings("deprecation")
        public String get(@Nonnull String key) {
            return net.minecraft.util.text.translation.I18n.canTranslate(key)
                    ? net.minecraft.util.text.translation.I18n.translateToLocal(key) : null;
        }
    };

    private static volatile Lookup lookup = VANILLA;

    private TextLanguage() {
    }

    public static void setLookup(@Nullable Lookup custom) {
        lookup = custom == null ? VANILLA : custom;
    }

    public static boolean has(@Nonnull String key) {
        return lookup.get(key) != null;
    }

    @Nonnull
    public static String getOrDefault(@Nonnull String key) {
        return getOrDefault(key, key);
    }

    @Nonnull
    public static String getOrDefault(@Nonnull String key, @Nonnull String fallback) {
        String s = lookup.get(key);
        return s != null ? s : fallback;
    }

    // 1.20.1 Language.getVisualOrder 的从左到右版：1.12.2 不做双向重排
    @Nonnull
    public static FormattedCharSequence getVisualOrder(@Nonnull FormattedText text) {
        return sink -> !text.visit((style, s) -> StringDecomposer.iterateFormatted(s, style, sink)
                ? Optional.empty() : FormattedText.STOP_ITERATION, Style.EMPTY).isPresent();
    }

    @Nonnull
    public static List<FormattedCharSequence> getVisualOrder(@Nonnull List<FormattedText> lines) {
        List<FormattedCharSequence> out = new ArrayList<>(lines.size());
        for (FormattedText line : lines) {
            out.add(getVisualOrder(line));
        }
        return Collections.unmodifiableList(out);
    }
}

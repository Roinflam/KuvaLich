package pers.roinflam.kuvalich.mc112.text;

import net.minecraft.util.text.ITextComponent;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

// 1.20.1 Component 的纯数据版：逻辑侧和客户端共用，翻译在取字的那一刻按当前语言做。
// 发给玩家、交给原版接口时用 toVanilla() 转 ITextComponent（RGB 落到 16 色）；自己画字时照原 RGB 画。
public interface Component extends FormattedText {

    Style getStyle();

    ComponentContents getContents();

    List<Component> getSiblings();

    @Override
    default String getString() {
        return FormattedText.super.getString();
    }

    default String getString(int maxLength) {
        StringBuilder sb = new StringBuilder();
        visit(s -> {
            int room = maxLength - sb.length();
            if (room <= 0) {
                return STOP_ITERATION;
            }
            sb.append(s.length() <= room ? s : s.substring(0, room));
            return Optional.empty();
        });
        return sb.toString();
    }

    default MutableComponent plainCopy() {
        return MutableComponent.create(getContents());
    }

    default MutableComponent copy() {
        return new MutableComponent(getContents(), new ArrayList<>(getSiblings()), getStyle());
    }

    FormattedCharSequence getVisualOrderText();

    @Override
    default <T> Optional<T> visit(StyledContentConsumer<T> consumer, Style parent) {
        Style style = getStyle().applyTo(parent);
        Optional<T> r = getContents().visit(consumer, style);
        if (r.isPresent()) {
            return r;
        }
        for (Component c : getSiblings()) {
            Optional<T> r2 = c.visit(consumer, style);
            if (r2.isPresent()) {
                return r2;
            }
        }
        return Optional.empty();
    }

    @Override
    default <T> Optional<T> visit(ContentConsumer<T> consumer) {
        Optional<T> r = getContents().visit(consumer);
        if (r.isPresent()) {
            return r;
        }
        for (Component c : getSiblings()) {
            Optional<T> r2 = c.visit(consumer);
            if (r2.isPresent()) {
                return r2;
            }
        }
        return Optional.empty();
    }

    default List<Component> toFlatList() {
        return toFlatList(Style.EMPTY);
    }

    default List<Component> toFlatList(Style parent) {
        List<Component> list = new ArrayList<>();
        visit((style, s) -> {
            if (!s.isEmpty()) {
                list.add(literal(s).withStyle(style));
            }
            return Optional.empty();
        }, parent);
        return list;
    }

    default boolean contains(Component other) {
        if (equals(other)) {
            return true;
        }
        return Collections.indexOfSubList(toFlatList(), other.toFlatList(getStyle())) != -1;
    }

    @Nonnull
    default ITextComponent toVanilla() {
        return VanillaText.toVanilla(this);
    }

    static Component nullToEmpty(@Nullable String s) {
        return s != null ? literal(s) : empty();
    }

    static MutableComponent literal(String text) {
        return MutableComponent.create(new LiteralContents(text));
    }

    static MutableComponent translatable(String key) {
        return MutableComponent.create(new TranslatableContents(key, null, TranslatableContents.NO_ARGS));
    }

    static MutableComponent translatable(String key, Object... args) {
        return MutableComponent.create(new TranslatableContents(key, null, args));
    }

    static MutableComponent translatableWithFallback(String key, @Nullable String fallback) {
        return MutableComponent.create(new TranslatableContents(key, fallback, TranslatableContents.NO_ARGS));
    }

    static MutableComponent translatableWithFallback(String key, @Nullable String fallback, Object... args) {
        return MutableComponent.create(new TranslatableContents(key, fallback, args));
    }

    static MutableComponent empty() {
        return MutableComponent.create(ComponentContents.EMPTY);
    }

    @Nonnull
    static MutableComponent fromVanilla(@Nullable ITextComponent vanilla) {
        return VanillaText.fromVanilla(vanilla);
    }
}

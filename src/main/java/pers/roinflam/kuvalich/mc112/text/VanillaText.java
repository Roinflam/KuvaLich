package pers.roinflam.kuvalich.mc112.text;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

// Component 和原版 ITextComponent 互转。原版只有 16 色，RGB 就近落色；字体没有对应，丢掉。
public final class VanillaText {

    private VanillaText() {
    }

    @Nonnull
    public static ITextComponent toVanilla(@Nonnull Component c) {
        ITextComponent out = contentsToVanilla(c);
        applyStyle(c.getStyle(), out.getStyle());
        for (Component sibling : c.getSiblings()) {
            out.appendSibling(toVanilla(sibling));
        }
        return out;
    }

    private static ITextComponent contentsToVanilla(Component c) {
        ComponentContents contents = c.getContents();
        if (contents instanceof LiteralContents) {
            return new TextComponentString(((LiteralContents) contents).text());
        }
        if (contents instanceof TranslatableContents) {
            TranslatableContents t = (TranslatableContents) contents;
            if (t.getFallback() != null) {
                // 原版翻译组件不带后备串，只好在这一端先拼好
                return new TextComponentString(MutableComponent.create(t).getString());
            }
            Object[] args = t.getArgs();
            Object[] converted = new Object[args.length];
            for (int i = 0; i < args.length; i++) {
                Object a = args[i];
                converted[i] = a instanceof Component ? toVanilla((Component) a) : a == null ? "null" : a;
            }
            return new TextComponentTranslation(t.getKey(), converted);
        }
        return new TextComponentString("");
    }

    private static void applyStyle(@Nonnull Style from, @Nonnull net.minecraft.util.text.Style to) {
        if (from.isEmpty()) {
            return;
        }
        if (from.color != null) {
            to.setColor(from.color.toLegacy());
        }
        if (from.bold != null) {
            to.setBold(from.bold);
        }
        if (from.italic != null) {
            to.setItalic(from.italic);
        }
        if (from.underlined != null) {
            to.setUnderlined(from.underlined);
        }
        if (from.strikethrough != null) {
            to.setStrikethrough(from.strikethrough);
        }
        if (from.obfuscated != null) {
            to.setObfuscated(from.obfuscated);
        }
        if (from.insertion != null) {
            to.setInsertion(from.insertion);
        }
    }

    @Nonnull
    public static MutableComponent fromVanilla(@Nullable ITextComponent vanilla) {
        if (vanilla == null) {
            return Component.empty();
        }
        MutableComponent out;
        if (vanilla instanceof TextComponentString) {
            out = Component.literal(((TextComponentString) vanilla).getText());
        } else if (vanilla instanceof TextComponentTranslation) {
            TextComponentTranslation t = (TextComponentTranslation) vanilla;
            Object[] args = t.getFormatArgs();
            Object[] converted = new Object[args.length];
            for (int i = 0; i < args.length; i++) {
                converted[i] = args[i] instanceof ITextComponent ? fromVanilla((ITextComponent) args[i]) : args[i];
            }
            out = Component.translatable(t.getKey(), converted);
        } else {
            out = Component.literal(vanilla.getUnformattedComponentText());
        }
        out.setStyle(fromVanillaStyle(vanilla.getStyle()));
        for (ITextComponent sibling : vanilla.getSiblings()) {
            out.append(fromVanilla(sibling));
        }
        return out;
    }

    // 原版的 getBold 这类会顺着父样式往上取，这里只取出为真的项，免得把继承来的值钉死成 false
    @Nonnull
    private static Style fromVanillaStyle(@Nonnull net.minecraft.util.text.Style s) {
        if (s.isEmpty()) {
            return Style.EMPTY;
        }
        Style out = Style.EMPTY;
        TextFormatting color = s.getColor();
        if (color != null && color.isColor()) {
            out = out.withColor(color);
        }
        if (s.getBold()) {
            out = out.withBold(true);
        }
        if (s.getItalic()) {
            out = out.withItalic(true);
        }
        if (s.getUnderlined()) {
            out = out.withUnderlined(true);
        }
        if (s.getStrikethrough()) {
            out = out.withStrikethrough(true);
        }
        if (s.getObfuscated()) {
            out = out.withObfuscated(true);
        }
        if (s.getInsertion() != null) {
            out = out.withInsertion(s.getInsertion());
        }
        return out;
    }
}

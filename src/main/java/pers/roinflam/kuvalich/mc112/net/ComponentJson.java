package pers.roinflam.kuvalich.mc112.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.netty.handler.codec.DecoderException;
import net.minecraft.util.ResourceLocation;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.ComponentContents;
import pers.roinflam.kuvalich.mc112.text.LiteralContents;
import pers.roinflam.kuvalich.mc112.text.MutableComponent;
import pers.roinflam.kuvalich.mc112.text.Style;
import pers.roinflam.kuvalich.mc112.text.TextColor;
import pers.roinflam.kuvalich.mc112.text.TranslatableContents;

// 键名照 1.20.1 Component.Serializer。样式只带 Style 有的几项；粗体这类只写 true，本模组没有显式写 false 去盖父样式的地方
final class ComponentJson {

    private ComponentJson() {
    }

    static String toJson(Component c) {
        return write(c).toString();
    }

    static Component fromJson(String json) {
        try {
            return read(new JsonParser().parse(json));
        } catch (JsonParseException | IllegalStateException | ClassCastException e) {
            throw new DecoderException("文字组件读不出：" + e.getMessage(), e);
        }
    }

    private static JsonObject write(Component c) {
        JsonObject o = new JsonObject();
        writeStyle(c.getStyle(), o);
        ComponentContents contents = c.getContents();
        if (contents instanceof TranslatableContents t) {
            o.addProperty("translate", t.getKey());
            if (t.getFallback() != null) {
                o.addProperty("fallback", t.getFallback());
            }
            Object[] args = t.getArgs();
            if (args.length > 0) {
                JsonArray with = new JsonArray();
                for (Object arg : args) {
                    if (arg instanceof Component ac) {
                        with.add(write(ac));
                    } else {
                        with.add(new JsonPrimitive(String.valueOf(arg)));
                    }
                }
                o.add("with", with);
            }
        } else if (contents instanceof LiteralContents l) {
            o.addProperty("text", l.text());
        } else {
            StringBuilder sb = new StringBuilder();
            contents.visit(s -> {
                sb.append(s);
                return java.util.Optional.empty();
            });
            o.addProperty("text", sb.toString());
        }
        if (!c.getSiblings().isEmpty()) {
            JsonArray extra = new JsonArray();
            for (Component s : c.getSiblings()) {
                extra.add(write(s));
            }
            o.add("extra", extra);
        }
        return o;
    }

    private static void writeStyle(Style s, JsonObject o) {
        if (s.isEmpty()) {
            return;
        }
        TextColor color = s.getColor();
        if (color != null) {
            o.addProperty("color", color.serialize());
        }
        if (s.isBold()) {
            o.addProperty("bold", true);
        }
        if (s.isItalic()) {
            o.addProperty("italic", true);
        }
        if (s.isUnderlined()) {
            o.addProperty("underlined", true);
        }
        if (s.isStrikethrough()) {
            o.addProperty("strikethrough", true);
        }
        if (s.isObfuscated()) {
            o.addProperty("obfuscated", true);
        }
        if (s.getInsertion() != null) {
            o.addProperty("insertion", s.getInsertion());
        }
        if (!Style.DEFAULT_FONT.equals(s.getFont())) {
            o.addProperty("font", s.getFont().toString());
        }
    }

    private static MutableComponent read(JsonElement e) {
        if (e.isJsonPrimitive()) {
            return Component.literal(e.getAsString());
        }
        if (e.isJsonArray()) {
            MutableComponent first = null;
            for (JsonElement part : e.getAsJsonArray()) {
                MutableComponent c = read(part);
                if (first == null) {
                    first = c;
                } else {
                    first.append(c);
                }
            }
            if (first == null) {
                throw new JsonParseException("空数组");
            }
            return first;
        }
        JsonObject o = e.getAsJsonObject();
        MutableComponent c;
        if (o.has("text")) {
            c = Component.literal(o.get("text").getAsString());
        } else if (o.has("translate")) {
            String key = o.get("translate").getAsString();
            String fallback = o.has("fallback") ? o.get("fallback").getAsString() : null;
            Object[] args = TranslatableContents.NO_ARGS;
            if (o.has("with")) {
                JsonArray with = o.getAsJsonArray("with");
                args = new Object[with.size()];
                for (int i = 0; i < args.length; i++) {
                    args[i] = unwrap(read(with.get(i)));
                }
            }
            c = MutableComponent.create(new TranslatableContents(key, fallback, args));
        } else {
            throw new JsonParseException("不认识的文字组件：" + o);
        }
        c.setStyle(readStyle(o));
        if (o.has("extra")) {
            for (JsonElement s : o.getAsJsonArray("extra")) {
                c.append(read(s));
            }
        }
        return c;
    }

    // 同 1.20.1：没样式、没子组件的纯文字参数还原成字符串
    private static Object unwrap(Component c) {
        if (c.getStyle().isEmpty() && c.getSiblings().isEmpty() && c.getContents() instanceof LiteralContents l) {
            return l.text();
        }
        return c;
    }

    private static Style readStyle(JsonObject o) {
        Style s = Style.EMPTY;
        if (o.has("color")) {
            TextColor color = TextColor.parseColor(o.get("color").getAsString());
            if (color != null) {
                s = s.withColor(color);
            }
        }
        if (o.has("bold")) {
            s = s.withBold(o.get("bold").getAsBoolean());
        }
        if (o.has("italic")) {
            s = s.withItalic(o.get("italic").getAsBoolean());
        }
        if (o.has("underlined")) {
            s = s.withUnderlined(o.get("underlined").getAsBoolean());
        }
        if (o.has("strikethrough")) {
            s = s.withStrikethrough(o.get("strikethrough").getAsBoolean());
        }
        if (o.has("obfuscated")) {
            s = s.withObfuscated(o.get("obfuscated").getAsBoolean());
        }
        if (o.has("insertion")) {
            s = s.withInsertion(o.get("insertion").getAsString());
        }
        if (o.has("font")) {
            s = s.withFont(new ResourceLocation(o.get("font").getAsString()));
        }
        return s;
    }
}

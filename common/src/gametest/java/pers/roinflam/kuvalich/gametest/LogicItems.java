package pers.roinflam.kuvalich.gametest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CollectionTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.LiteralContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 物品的逻辑值：id、数量、名字、耐久、附魔，加上物品数据里剩下的键值，写成一行和存法无关的文本。
 *
 * <p>数值不分 byte / int / long、float / double，空的复合和列表不写，嵌在数据里的物品也按逻辑值写。
 * 这样同一件物品不管存成旧 NBT 还是 1.21.1 的组件，读出来的文本应当一样。
 * 只读不写：所有取值都在拷贝上做。</p>
 */
public final class LogicItems {

    /** 这些键在 1.21.1 都挪成了单独的组件，逻辑值里单独列，不算进数据 */
    private static final Set<String> OWN_FIELDS = Set.of("Damage", "Enchantments", "StoredEnchantments", "RepairCost",
            "Unbreakable", "HideFlags", "CustomModelData", "AttributeModifiers", "display");
    // GeckoLib 播过动画就写进去的全服自增编号，两次跑不一样
    private static final Set<String> UNSTABLE = Set.of("GeckoLibID");

    private LogicItems() {
    }

    public static String render(ItemStack s) {
        if (s == null || s.isEmpty()) {
            return "-";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(BuiltInRegistries.ITEM.getKey(s.getItem())).append(" x").append(s.getCount());
        CompoundTag tag = s.getTag();
        if (s.hasCustomHoverName()) {
            sb.append(" 名字=").append(component(s.getHoverName()));
        }
        // 不毁的物品 isDamageableItem 是 false，但 Damage 照样存着
        if (s.getMaxDamage() > 0) {
            sb.append(" 耐久=").append(s.getDamageValue()).append('/').append(s.getMaxDamage());
        }
        if (tag == null) {
            return sb.toString();
        }
        enchantments(sb, " 附魔", tag.getList("Enchantments", Tag.TAG_COMPOUND));
        enchantments(sb, " 存储附魔", tag.getList("StoredEnchantments", Tag.TAG_COMPOUND));
        if (tag.getInt("RepairCost") != 0) {
            sb.append(" 修理=").append(tag.getInt("RepairCost"));
        }
        if (tag.getBoolean("Unbreakable")) {
            sb.append(" 不毁");
        }
        if (tag.getInt("HideFlags") != 0) {
            sb.append(" 隐藏=").append(tag.getInt("HideFlags"));
        }
        if (tag.contains("CustomModelData", Tag.TAG_ANY_NUMERIC)) {
            sb.append(" 模型=").append(tag.getInt("CustomModelData"));
        }
        CompoundTag display = tag.getCompound("display");
        if (display.contains("Lore", Tag.TAG_LIST)) {
            List<String> lore = new ArrayList<>();
            for (Tag line : display.getList("Lore", Tag.TAG_STRING)) {
                lore.add(json(line.getAsString()));
            }
            sb.append(" 描述=").append(lore);
        }
        if (display.contains("color", Tag.TAG_ANY_NUMERIC)) {
            sb.append(" 染色=").append(String.format("#%06X", display.getInt("color")));
        }
        if (tag.contains("AttributeModifiers", Tag.TAG_LIST)) {
            List<String> mods = new ArrayList<>();
            for (Tag t : tag.getList("AttributeModifiers", Tag.TAG_COMPOUND)) {
                CompoundTag m = (CompoundTag) t;
                mods.add(m.getString("AttributeName") + " " + m.getString("Slot") + " " + number(m.get("Amount"))
                        + " op" + m.getInt("Operation") + " " + m.getString("Name") + " " + m.get("UUID"));
            }
            mods.sort(null);
            sb.append(" 属性=").append(mods);
        }
        Map<String, String> data = data(s);
        if (!data.isEmpty()) {
            sb.append(" {");
            boolean first = true;
            for (Map.Entry<String, String> e : data.entrySet()) {
                sb.append(first ? "" : "; ").append(e.getKey()).append('=').append(e.getValue());
                first = false;
            }
            sb.append('}');
        }
        return sb.toString();
    }

    /** 物品数据里除去单列字段之后的键值，路径排好序 */
    public static Map<String, String> data(ItemStack s) {
        Map<String, String> out = new TreeMap<>();
        CompoundTag tag = s.getTag();
        if (tag == null) {
            return out;
        }
        CompoundTag rest = tag.copy();
        OWN_FIELDS.forEach(rest::remove);
        UNSTABLE.forEach(rest::remove);
        CompoundTag display = tag.getCompound("display").copy();
        display.remove("Name");
        display.remove("Lore");
        display.remove("color");
        if (!display.isEmpty()) {
            rest.put("display", display);
        }
        flatten("", rest, out);
        return out;
    }

    /** 任意一棵 NBT 按逻辑值摊平：路径 = 值，嵌着的物品写成 {@code <物品逻辑值>} */
    public static Map<String, String> flatten(CompoundTag root) {
        Map<String, String> out = new TreeMap<>();
        flatten("", root, out);
        return out;
    }

    private static void flatten(String path, Tag t, Map<String, String> out) {
        if (t instanceof CompoundTag c) {
            if (looksLikeItem(c)) {
                out.put(path, "<" + nestedItem(c) + ">");
                return;
            }
            if (c.isEmpty()) {
                return;
            }
            for (String k : c.getAllKeys()) {
                flatten(path.isEmpty() ? k : path + "." + k, c.get(k), out);
            }
        } else if (t instanceof ListTag list) {
            for (int i = 0; i < list.size(); i++) {
                Tag e = list.get(i);
                String p = path + "[" + i + "]";
                if (e instanceof CompoundTag c && c.isEmpty()) {
                    out.put(p, "-");
                } else {
                    flatten(p, e, out);
                }
            }
        } else if (t instanceof CollectionTag<?>) {
            // 数组（UUID 的 [I;…] 之类）照 NBT 原文写，这样 UUID 别名换得上
            out.put(path, t.toString());
        } else {
            out.put(path, scalar(t));
        }
    }

    private static boolean looksLikeItem(CompoundTag c) {
        return c.contains("id", Tag.TAG_STRING)
                && (c.contains("Count", Tag.TAG_ANY_NUMERIC) || c.contains("count", Tag.TAG_ANY_NUMERIC));
    }

    private static String nestedItem(CompoundTag c) {
        ItemStack s = ItemStack.of(c);
        if (!s.isEmpty()) {
            return render(s);
        }
        String id = c.getString("id");
        int count = c.contains("Count", Tag.TAG_ANY_NUMERIC) ? c.getInt("Count") : c.getInt("count");
        if (count <= 0 || "minecraft:air".equals(id)) {
            return "-";
        }
        // 读不出（id 没注册）：原样保留的那种，把里面的东西也摊开写，看得出有没有丢
        Map<String, String> inner = flatten(c.getCompound("tag"));
        return "读不出 " + id + " x" + count + (inner.isEmpty() ? "" : " " + inner);
    }

    private static void enchantments(StringBuilder sb, String label, ListTag list) {
        if (list.isEmpty()) {
            return;
        }
        Map<String, Integer> known = new TreeMap<>();
        Map<String, Integer> unknown = new TreeMap<>();
        for (Tag t : list) {
            CompoundTag e = (CompoundTag) t;
            ResourceLocation id = EnchantmentHelper.getEnchantmentId(e);
            int lvl = EnchantmentHelper.getEnchantmentLevel(e);
            if (id != null && BuiltInRegistries.ENCHANTMENT.containsKey(id)) {
                known.merge(id.toString(), lvl, Math::max);
            } else {
                unknown.merge(String.valueOf(id), lvl, Math::max);
            }
        }
        if (!known.isEmpty()) {
            sb.append(label).append(known);
        }
        if (!unknown.isEmpty()) {
            sb.append(label).append("（没注册）").append(unknown);
        }
    }

    private static String scalar(Tag t) {
        if (t instanceof StringTag) {
            return quote(t.getAsString());
        }
        return number(t);
    }

    static String number(Tag t) {
        if (t instanceof NumericTag n) {
            return switch (t.getId()) {
                case Tag.TAG_FLOAT -> Float.toString(n.getAsFloat());
                case Tag.TAG_DOUBLE -> Double.toString(n.getAsDouble());
                default -> Long.toString(n.getAsLong());
            };
        }
        return String.valueOf(t);
    }

    private static String quote(String s) {
        return '"' + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + '"';
    }

    private static String json(String raw) {
        Component c;
        try {
            c = Component.Serializer.fromJson(raw);
        } catch (RuntimeException e) {
            return "坏文本" + quote(raw);
        }
        return c == null ? "null" : component(c);
    }

    /** 文本组件按结构写：字面文字、翻译键和参数、颜色和粗斜体，再接子组件；不依赖序列化成 JSON 时键的先后 */
    public static String component(Component c) {
        StringBuilder sb = new StringBuilder();
        ComponentContents contents = c.getContents();
        if (contents instanceof LiteralContents lit) {
            sb.append(quote(lit.text()));
        } else if (contents instanceof TranslatableContents tr) {
            sb.append("tr(").append(tr.getKey());
            for (Object arg : tr.getArgs()) {
                sb.append(", ").append(arg instanceof Component ac ? component(ac) : quote(String.valueOf(arg)));
            }
            sb.append(')');
        } else if (contents == ComponentContents.EMPTY) {
            sb.append("\"\"");
        } else {
            sb.append(contents);
        }
        String style = style(c.getStyle());
        if (!style.isEmpty()) {
            sb.append('·').append(style);
        }
        if (!c.getSiblings().isEmpty()) {
            List<String> parts = new ArrayList<>();
            for (Component sib : c.getSiblings()) {
                parts.add(component(sib));
            }
            sb.append('+').append(parts);
        }
        return sb.toString();
    }

    private static String style(Style s) {
        List<String> parts = new ArrayList<>();
        if (s.getColor() != null) {
            parts.add(s.getColor().serialize());
        }
        if (s.isBold()) {
            parts.add("粗");
        }
        if (s.isItalic()) {
            parts.add("斜");
        }
        if (s.isUnderlined()) {
            parts.add("下划线");
        }
        if (s.isStrikethrough()) {
            parts.add("删除线");
        }
        if (s.isObfuscated()) {
            parts.add("乱码");
        }
        // 显式写了 italic:false（原版给自定义名字默认斜体，模组常这样去掉）。Style 不公开这个字段、equals 也不分，
        // 只能看序列化出来有没有这个键
        if (!s.isItalic() && Component.Serializer.toJson(Component.empty().withStyle(s)).contains("\"italic\":false")) {
            parts.add("不斜");
        }
        return String.join(",", parts);
    }
}

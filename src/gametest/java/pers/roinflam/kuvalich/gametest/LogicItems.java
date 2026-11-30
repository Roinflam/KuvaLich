package pers.roinflam.kuvalich.gametest;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTPrimitive;
import net.minecraft.nbt.NBTTagByteArray;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLongArray;
import net.minecraft.nbt.NBTTagString;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.ComponentContents;
import pers.roinflam.kuvalich.mc112.text.LiteralContents;
import pers.roinflam.kuvalich.mc112.text.Style;
import pers.roinflam.kuvalich.mc112.text.TranslatableContents;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.KuvaStackIO;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraftforge.common.util.Constants;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 物品的逻辑值：id、数量、名字、耐久、附魔，加上物品数据里剩下的键值，写成一行和存法无关的文本。
 *
 * <p>数值不分 byte / int / long、float / double，空的复合和列表不写，嵌在数据里的物品也按逻辑值写。
 * 这样同一件物品不管存成旧 NBT 还是 1.21.1 的组件，读出来的文本应当一样。
 * 只读不写：所有取值都在拷贝上做。</p>
 */
public final class LogicItems {

    /** 这些键在 1.21.1 都挪成了单独的组件，逻辑值里单独列，不算进数据 */
    private static final Set<String> OWN_FIELDS = Compat.setOf("Damage", "Enchantments", "ench", "StoredEnchantments", "RepairCost",
            "Unbreakable", "HideFlags", "CustomModelData", "AttributeModifiers", "display");
    // GeckoLib 播过动画就写进去的全服自增编号，两次跑不一样
    private static final Set<String> UNSTABLE = Compat.setOf("GeckoLibID");

    private LogicItems() {
    }

    public static String render(ItemStack s) {
        if (s == null || s.isEmpty()) {
            return "-";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(Item.REGISTRY.getNameForObject(s.getItem())).append(" x").append(s.getCount());
        NBTTagCompound tag = s.getTagCompound();
        if (KuvaItemData.hasName(s)) {
            sb.append(" 名字=").append(component(KuvaItemData.getName(s)));
        }
        // 不毁的物品 isDamageableItem 是 false，但 Damage 照样存着
        if (s.getMaxDamage() > 0) {
            sb.append(" 耐久=").append(s.getItemDamage()).append('/').append(s.getMaxDamage());
        }
        if (tag == null) {
            return sb.toString();
        }
        enchantments(sb, " 附魔", tag.getTagList("ench", Constants.NBT.TAG_COMPOUND));
        enchantments(sb, " 存储附魔", tag.getTagList("StoredEnchantments", Constants.NBT.TAG_COMPOUND));
        if (tag.getInteger("RepairCost") != 0) {
            sb.append(" 修理=").append(tag.getInteger("RepairCost"));
        }
        if (tag.getBoolean("Unbreakable")) {
            sb.append(" 不毁");
        }
        if (tag.getInteger("HideFlags") != 0) {
            sb.append(" 隐藏=").append(tag.getInteger("HideFlags"));
        }
        if (tag.hasKey("CustomModelData", Constants.NBT.TAG_ANY_NUMERIC)) {
            sb.append(" 模型=").append(tag.getInteger("CustomModelData"));
        }
        NBTTagCompound display = tag.getCompoundTag("display");
        if (display.hasKey("Lore", Constants.NBT.TAG_LIST)) {
            List<String> lore = new ArrayList<>();
            for (NBTBase line : display.getTagList("Lore", Constants.NBT.TAG_STRING)) {
                lore.add(quote(((NBTTagString) line).getString()));
            }
            sb.append(" 描述=").append(lore);
        }
        if (display.hasKey("color", Constants.NBT.TAG_ANY_NUMERIC)) {
            sb.append(" 染色=").append(String.format("#%06X", display.getInteger("color")));
        }
        if (tag.hasKey("AttributeModifiers", Constants.NBT.TAG_LIST)) {
            List<String> mods = new ArrayList<>();
            for (NBTBase t : tag.getTagList("AttributeModifiers", Constants.NBT.TAG_COMPOUND)) {
                NBTTagCompound m = (NBTTagCompound) t;
                mods.add(m.getString("AttributeName") + " " + m.getString("Slot") + " " + number(m.getTag("Amount"))
                        + " op" + m.getInteger("Operation") + " " + m.getString("Name") + " " + uuid(m));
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
        NBTTagCompound tag = s.getTagCompound();
        if (tag == null) {
            return out;
        }
        NBTTagCompound rest = tag.copy();
        OWN_FIELDS.forEach(rest::removeTag);
        UNSTABLE.forEach(rest::removeTag);
        NBTTagCompound display = tag.getCompoundTag("display").copy();
        display.removeTag("Name");
        display.removeTag("LocName");
        display.removeTag("Lore");
        display.removeTag("color");
        if (!display.hasNoTags()) {
            rest.setTag("display", display);
        }
        flatten("", rest, out);
        return out;
    }

    /** 任意一棵 NBT 按逻辑值摊平：路径 = 值，嵌着的物品写成 {@code <物品逻辑值>} */
    public static Map<String, String> flatten(NBTTagCompound root) {
        Map<String, String> out = new TreeMap<>();
        flatten("", root, out);
        return out;
    }

    private static void flatten(String path, NBTBase t, Map<String, String> out) {
        if (t instanceof NBTTagCompound c) {
            if (looksLikeItem(c)) {
                out.put(path, "<" + nestedItem(c) + ">");
                return;
            }
            if (c.hasNoTags()) {
                return;
            }
            for (String k : c.getKeySet()) {
                flatten(path.isEmpty() ? k : path + "." + k, c.getTag(k), out);
            }
        } else if (t instanceof NBTTagList list) {
            for (int i = 0; i < list.tagCount(); i++) {
                NBTBase e = list.get(i);
                String p = path + "[" + i + "]";
                if (e instanceof NBTTagCompound c && c.hasNoTags()) {
                    out.put(p, "-");
                } else {
                    flatten(p, e, out);
                }
            }
        } else if (t instanceof NBTTagByteArray || t instanceof NBTTagIntArray || t instanceof NBTTagLongArray) {
            // 数组（UUID 的 [I;…] 之类）照 NBT 原文写，这样 UUID 别名换得上
            out.put(path, t.toString());
        } else {
            out.put(path, scalar(t));
        }
    }

    private static boolean looksLikeItem(NBTTagCompound c) {
        return c.hasKey("id", Constants.NBT.TAG_STRING)
                && (c.hasKey("Count", Constants.NBT.TAG_ANY_NUMERIC) || c.hasKey("count", Constants.NBT.TAG_ANY_NUMERIC));
    }

    private static String nestedItem(NBTTagCompound c) {
        ItemStack s = KuvaStackIO.load(c).stack();
        if (!s.isEmpty()) {
            return render(s);
        }
        String id = c.getString("id");
        int count = c.hasKey("Count", Constants.NBT.TAG_ANY_NUMERIC) ? c.getInteger("Count") : c.getInteger("count");
        if (count <= 0 || "minecraft:air".equals(id)) {
            return "-";
        }
        // 读不出（id 没注册）：原样保留的那种，把里面的东西也摊开写，看得出有没有丢
        Map<String, String> inner = flatten(c.getCompoundTag("tag"));
        return "读不出 " + id + " x" + count + (inner.isEmpty() ? "" : " " + inner);
    }

    private static void enchantments(StringBuilder sb, String label, NBTTagList list) {
        if (list.hasNoTags()) {
            return;
        }
        Map<String, Integer> known = new TreeMap<>();
        Map<String, Integer> unknown = new TreeMap<>();
        for (NBTBase t : list) {
            NBTTagCompound e = (NBTTagCompound) t;
            // 1.12.2：附魔写的是数字 id
            int numeric = e.getShort("id");
            int lvl = e.getShort("lvl");
            Enchantment ench = Enchantment.getEnchantmentByID(numeric);
            if (ench != null && Enchantment.REGISTRY.getNameForObject(ench) != null) {
                known.merge(Enchantment.REGISTRY.getNameForObject(ench).toString(), lvl, Math::max);
            } else {
                unknown.merge(String.valueOf(numeric), lvl, Math::max);
            }
        }
        if (!known.isEmpty()) {
            sb.append(label).append(known);
        }
        if (!unknown.isEmpty()) {
            sb.append(label).append("（没注册）").append(unknown);
        }
    }

    private static String scalar(NBTBase t) {
        if (t instanceof NBTTagString) {
            return quote(((NBTTagString) t).getString());
        }
        return number(t);
    }

    static String number(NBTBase t) {
        if (t instanceof NBTPrimitive n) {
            return switch (t.getId()) {
                case Constants.NBT.TAG_FLOAT -> Float.toString(n.getFloat());
                case Constants.NBT.TAG_DOUBLE -> Double.toString(n.getDouble());
                default -> Long.toString(n.getLong());
            };
        }
        return String.valueOf(t);
    }

    // 1.12.2 把 UUID 拆成 UUIDMost / UUIDLeast 两个 long，这里按 1.20.1 的 [I;…] 写法还原
    private static String uuid(NBTTagCompound m) {
        if (!m.hasUniqueId("UUID")) {
            return "null";
        }
        java.util.UUID id = m.getUniqueId("UUID");
        long hi = id.getMostSignificantBits();
        long lo = id.getLeastSignificantBits();
        return "[I;" + (int) (hi >> 32) + "," + (int) hi + "," + (int) (lo >> 32) + "," + (int) lo + "]";
    }

    private static String quote(String s) {
        return '"' + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + '"';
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
        // 显式写了 italic:false（原版给自定义名字默认斜体，模组常这样去掉）。Style 不公开这个字段，
        // 只能看 toString 里有没有
        if (!s.isItalic() && s.toString().contains("italic=false")) {
            parts.add("不斜");
        }
        return String.join(",", parts);
    }
}

package pers.roinflam.kuvalich.gametest;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.AdventureModePredicate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.KuvaStackIO;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * 物品的逻辑值：id、数量、名字、耐久、附魔，加上物品数据里剩下的键值，写成一行和存法无关的文本。
 *
 * <p>数值不分 byte / int / long、float / double，空的列表不写，空的复合当空物品写，嵌在数据里的物品也按逻辑值写。
 * 这样同一件物品不管存成旧 NBT 还是 1.21.1 的组件，读出来的文本应当一样。
 * 只读不写：所有取值都在拷贝上做。</p>
 *
 * <p>1.21.1 这份从组件取值，写出来的字段和顺序同 1.20.1 那份从 NBT 取的：{@code HideFlags} 按各组件的
 * {@code show_in_tooltip} 拼回原来的位，潜影盒这类容器的内容照旧写在 {@code BlockEntityTag.Items} 下。
 * 认不得的组件另写在末尾的「组件」里，免得两边不一样时被藏掉。</p>
 */
public final class LogicItems {

    /** 这些键在 1.21.1 都挪成了单独的组件，逻辑值里单独列，不算进数据 */
    private static final Set<String> OWN_FIELDS = Set.of("Damage", "Enchantments", "StoredEnchantments", "RepairCost",
            "Unbreakable", "HideFlags", "CustomModelData", "AttributeModifiers", "display");
    /** 玩家数据里存单个物品的键：安魂卡三格、战甲八格加幻纹格 */
    private static final Set<String> ITEM_SLOT_KEYS = Set.of("oneCard", "twoCard", "threeCard",
            "one", "two", "three", "four", "five", "six", "seven", "eight", "ephemera");
    // GeckoLib 播过动画就写进去的全服自增编号，两次跑不一样
    private static final Set<String> UNSTABLE = Set.of("GeckoLibID");
    /** 上面单列过、或者按数据写的组件；剩下的进「组件」 */
    private static final Set<DataComponentType<?>> HANDLED = Set.of(DataComponents.CUSTOM_NAME, DataComponents.DAMAGE,
            DataComponents.ENCHANTMENTS, DataComponents.STORED_ENCHANTMENTS, DataComponents.REPAIR_COST,
            DataComponents.UNBREAKABLE, DataComponents.CAN_BREAK, DataComponents.CAN_PLACE_ON,
            DataComponents.HIDE_ADDITIONAL_TOOLTIP, DataComponents.CUSTOM_MODEL_DATA, DataComponents.LORE,
            DataComponents.DYED_COLOR, DataComponents.ATTRIBUTE_MODIFIERS, DataComponents.CUSTOM_DATA,
            DataComponents.CONTAINER);

    private LogicItems() {
    }

    public static String render(ItemStack s) {
        if (s == null || s.isEmpty()) {
            return "-";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(BuiltInRegistries.ITEM.getKey(s.getItem())).append(" x").append(s.getCount());
        Component name = KuvaItemData.getName(s);
        if (name != null) {
            sb.append(" 名字=").append(component(name));
        }
        // 不毁的物品 isDamageableItem 是 false，但 Damage 照样存着
        if (s.getMaxDamage() > 0) {
            sb.append(" 耐久=").append(s.getDamageValue()).append('/').append(s.getMaxDamage());
        }
        enchantments(sb, " 附魔", s.get(DataComponents.ENCHANTMENTS));
        enchantments(sb, " 存储附魔", s.get(DataComponents.STORED_ENCHANTMENTS));
        int repairCost = s.getOrDefault(DataComponents.REPAIR_COST, 0);
        if (repairCost != 0) {
            sb.append(" 修理=").append(repairCost);
        }
        if (s.has(DataComponents.UNBREAKABLE)) {
            sb.append(" 不毁");
        }
        int hide = hideFlags(s);
        if (hide != 0) {
            sb.append(" 隐藏=").append(hide);
        }
        CustomModelData model = s.get(DataComponents.CUSTOM_MODEL_DATA);
        if (model != null) {
            sb.append(" 模型=").append(model.value());
        }
        ItemLore lore = s.get(DataComponents.LORE);
        if (lore != null && !lore.lines().isEmpty()) {
            List<String> lines = new ArrayList<>();
            for (Component line : lore.lines()) {
                lines.add(component(line));
            }
            sb.append(" 描述=").append(lines);
        }
        DyedItemColor dyed = s.get(DataComponents.DYED_COLOR);
        if (dyed != null) {
            sb.append(" 染色=").append(String.format("#%06X", dyed.rgb()));
        }
        // 1.20.1 只有物品上自己写了 AttributeModifiers 才有这项；1.21.1 每件武器都带默认的那份，跟默认一样的不算
        ItemAttributeModifiers mods = s.get(DataComponents.ATTRIBUTE_MODIFIERS);
        ItemAttributeModifiers defaults = s.getPrototype().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        if (mods != null && !mods.modifiers().equals(defaults.modifiers())) {
            List<String> lines = new ArrayList<>();
            for (ItemAttributeModifiers.Entry e : mods.modifiers()) {
                lines.add(e.attribute().unwrapKey().map(k -> k.location().toString()).orElse("?") + " "
                        + e.slot().getSerializedName() + " " + e.modifier().amount()
                        + " op" + e.modifier().operation().id() + " " + e.modifier().id());
            }
            lines.sort(null);
            sb.append(" 属性=").append(lines);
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
        Map<String, String> other = otherComponents(s);
        if (!other.isEmpty()) {
            sb.append(" 组件").append(other);
        }
        return sb.toString();
    }

    /**
     * 1.20.1 的 HideFlags 拆进了各组件的 {@code show_in_tooltip}，这里按原来的位拼回去。
     * 附魔、挖掘 / 放置限制、纹饰的组件不公开这个开关，只能比一下「打开提示」以后变没变。
     */
    private static int hideFlags(ItemStack s) {
        int bits = 0;
        ItemEnchantments ench = s.get(DataComponents.ENCHANTMENTS);
        if (ench != null && !ench.equals(ench.withTooltip(true))) {
            bits |= 1;
        }
        ItemAttributeModifiers mods = s.get(DataComponents.ATTRIBUTE_MODIFIERS);
        if (mods != null && !mods.showInTooltip()) {
            bits |= 2;
        }
        Unbreakable unbreakable = s.get(DataComponents.UNBREAKABLE);
        if (unbreakable != null && !unbreakable.showInTooltip()) {
            bits |= 4;
        }
        AdventureModePredicate canBreak = s.get(DataComponents.CAN_BREAK);
        if (canBreak != null && !canBreak.equals(canBreak.withTooltip(true))) {
            bits |= 8;
        }
        AdventureModePredicate canPlace = s.get(DataComponents.CAN_PLACE_ON);
        if (canPlace != null && !canPlace.equals(canPlace.withTooltip(true))) {
            bits |= 16;
        }
        if (s.has(DataComponents.HIDE_ADDITIONAL_TOOLTIP)) {
            bits |= 32;
        }
        DyedItemColor dyed = s.get(DataComponents.DYED_COLOR);
        if (dyed != null && !dyed.showInTooltip()) {
            bits |= 64;
        }
        ArmorTrim trim = s.get(DataComponents.TRIM);
        if (trim != null && !trim.equals(trim.withTooltip(true))) {
            bits |= 128;
        }
        return bits;
    }

    /** 物品数据里除去单列字段之后的键值，路径排好序 */
    public static Map<String, String> data(ItemStack s) {
        Map<String, String> out = new TreeMap<>();
        if (KuvaItemData.hasData(s)) {
            CompoundTag tag = KuvaItemData.dataCopy(s);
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
        }
        // 1.20.1 的容器内容在 BlockEntityTag.Items 里，只列有东西的格子、按格子先后排
        ItemContainerContents container = s.get(DataComponents.CONTAINER);
        if (container != null) {
            int i = 0;
            for (ItemStack inner : container.nonEmptyItems()) {
                out.put("BlockEntityTag.Items[" + i++ + "]", "<" + render(inner) + ">");
            }
        }
        return out;
    }

    /** 没有单列、也不是数据的组件：组件 id = 值，去掉的组件写成 {@code !id} */
    private static Map<String, String> otherComponents(ItemStack s) {
        Map<String, String> out = new TreeMap<>();
        for (Map.Entry<DataComponentType<?>, Optional<?>> e : s.getComponentsPatch().entrySet()) {
            DataComponentType<?> type = e.getKey();
            if (HANDLED.contains(type)) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
            // GeckoLib 的动画编号同 GeckoLibID，两次跑不一样
            if (id == null || "geckolib".equals(id.getNamespace())) {
                continue;
            }
            out.put(e.getValue().isPresent() ? id.toString() : "!" + id, e.getValue().map(String::valueOf).orElse(""));
        }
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
                // 1.21.1 的空物品存成空 compound（KuvaStackIO.save），1.20.1 存的是数量 0 的空气，两边都写成空物品。
                // 空的 compound 不一定是物品（moduleMastery 这种空表），按键名认安魂卡槽和战甲槽，列表里的一律当物品
                if (path.endsWith("]") || ITEM_SLOT_KEYS.contains(path.substring(path.lastIndexOf('.') + 1))) {
                    out.put(path, "<->");
                }
                return;
            }
            for (String k : c.getAllKeys()) {
                flatten(path.isEmpty() ? k : path + "." + k, c.get(k), out);
            }
        } else if (t instanceof ListTag list) {
            for (int i = 0; i < list.size(); i++) {
                Tag e = list.get(i);
                String p = path + "[" + i + "]";
                flatten(p, e, out);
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
        KuvaStackIO.Loaded loaded = KuvaStackIO.load(c, KuvaTestKit.registries());
        if (!loaded.unreadable()) {
            if (loaded.stack().isEmpty()) {
                return "-";
            }
            // 1.20.1 一格能放下超过 99 的一堆，读的时候拆开了，这里合回去按一堆写
            int total = loaded.stack().getCount();
            for (ItemStack extra : loaded.extra()) {
                total += extra.getCount();
            }
            return render(loaded.stack().copyWithCount(total));
        }
        String id = c.getString("id");
        int count = c.contains("Count", Tag.TAG_ANY_NUMERIC) ? c.getInt("Count") : c.getInt("count");
        // 读不出：原样保留的那种，把里面的东西也摊开写，看得出有没有丢
        Map<String, String> inner = flatten(rawData(c));
        return "读不出 " + id + " x" + count + (inner.isEmpty() ? "" : " " + inner);
    }

    /** 读不出的物品里的数据：旧格式是 {@code tag}；新格式是组件，custom_data 摊在根上，别的组件按 id 挂着 */
    private static CompoundTag rawData(CompoundTag c) {
        if (KuvaStackIO.legacyFormat(c)) {
            return c.getCompound("tag");
        }
        CompoundTag components = c.getCompound("components").copy();
        CompoundTag out = components.getCompound("minecraft:custom_data").copy();
        components.remove("minecraft:custom_data");
        for (String k : components.getAllKeys()) {
            out.put(k, components.get(k));
        }
        return out;
    }

    private static void enchantments(StringBuilder sb, String label, ItemEnchantments list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        Map<String, Integer> known = new TreeMap<>();
        for (Object2IntMap.Entry<Holder<Enchantment>> e : list.entrySet()) {
            String id = e.getKey().unwrapKey().map(k -> k.location().toString()).orElse("?");
            known.merge(id, e.getIntValue(), Math::max);
        }
        sb.append(label).append(known);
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

    /** 文本组件按结构写：字面文字、翻译键和参数、颜色和粗斜体，再接子组件；不依赖序列化成 JSON 时键的先后 */
    public static String component(Component c) {
        StringBuilder sb = new StringBuilder();
        ComponentContents contents = c.getContents();
        // 1.21.1 的空文本也是 PlainTextContents（text 为空串），写出来同 1.20.1 的 EMPTY
        if (contents instanceof PlainTextContents lit) {
            sb.append(quote(lit.text()));
        } else if (contents instanceof TranslatableContents tr) {
            sb.append("tr(").append(tr.getKey());
            for (Object arg : tr.getArgs()) {
                sb.append(", ").append(arg instanceof Component ac ? component(ac) : quote(String.valueOf(arg)));
            }
            sb.append(')');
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
        if (!s.isItalic() && Component.Serializer.toJson(Component.empty().withStyle(s), KuvaTestKit.registries())
                .contains("\"italic\":false")) {
            parts.add("不斜");
        }
        return String.join(",", parts);
    }
}

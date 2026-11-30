package pers.roinflam.kuvalich.ephemera;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTBase;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.MutableComponent;
import pers.roinflam.kuvalich.mc112.text.TextColor;
import pers.roinflam.kuvalich.mc112.text.TextLanguage;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumRarity;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.world.World;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.KuvaPalette;

import java.util.ArrayList;
import java.util.List;
import net.minecraftforge.common.util.Constants;

/**
 * 幻纹物品：款式和外观参数都在 NBT 里，每件各存各的，不能叠
 */
public class EphemeraItem extends Item {

    public static final String TAG_TYPE = "Ephemera";
    public static final String TAG_ELEMENT = "Element";
    public static final String TAG_ORIGIN = "Origin";
    public static final String TAG_COLOR1 = "Color1";
    public static final String TAG_COLOR2 = "Color2";
    public static final String TAG_GRADIENT = "Gradient";
    public static final String TAG_SCALE = "Scale";
    public static final String TAG_Y_OFFSET = "YOffset";

    public static final int GRADIENT_OFF = 0;
    public static final int GRADIENT_VERTICAL = 1;
    public static final int GRADIENT_RADIAL = 2;
    public static final int GRADIENT_FLOW = 3;

    public static final float SCALE_MIN = 0.5F;
    public static final float SCALE_MAX = 2.0F;
    public static final float Y_OFFSET_MIN = -0.5F;
    public static final float Y_OFFSET_MAX = 0.5F;
    /** 三个通道里最亮的那个至少到这个值，免得调成黑色看不见 */
    public static final int MIN_BRIGHTNESS = 0x40;

    // 1.12.2 没有 Item.Properties，叠堆上限直接设
    public EphemeraItem() {
        setMaxStackSize(1);
    }

    public static ItemStack create(EphemeraType type, String element, String origin) {
        ItemStack stack = new ItemStack(KuvaLichItems.EPHEMERA.get());
        KuvaItemData.update(stack, tag -> {
            tag.setString(TAG_TYPE, type.id());
            tag.setString(TAG_ELEMENT, EphemeraType.normalizeElement(element));
            if (origin != null && !origin.isEmpty()) {
                tag.setString(TAG_ORIGIN, origin);
            }
        });
        return stack;
    }

    @Nullable
    public static EphemeraType getType(ItemStack stack) {
        return EphemeraType.byId(KuvaItemData.getString(stack, TAG_TYPE, ""));
    }

    /** 缺键或不认识的元素按默认元素 */
    public static String getElement(ItemStack stack) {
        return EphemeraType.normalizeElement(KuvaItemData.getString(stack, TAG_ELEMENT, ""));
    }

    public static String getOrigin(ItemStack stack) {
        return KuvaItemData.getString(stack, TAG_ORIGIN, "");
    }

    public static int getColor1(ItemStack stack) {
        return readColor(stack, TAG_COLOR1);
    }

    public static int getColor2(ItemStack stack) {
        return readColor(stack, TAG_COLOR2);
    }

    public static int getGradient(ItemStack stack) {
        return KuvaItemData.has(stack, TAG_GRADIENT, Constants.NBT.TAG_ANY_NUMERIC)
                ? clampGradient(KuvaItemData.getInt(stack, TAG_GRADIENT, 0)) : GRADIENT_OFF;
    }

    public static float getScale(ItemStack stack) {
        return KuvaItemData.has(stack, TAG_SCALE, Constants.NBT.TAG_ANY_NUMERIC)
                ? clampScale(KuvaItemData.getFloat(stack, TAG_SCALE, 0.0F)) : 1.0F;
    }

    public static float getYOffset(ItemStack stack) {
        return KuvaItemData.has(stack, TAG_Y_OFFSET, Constants.NBT.TAG_ANY_NUMERIC)
                ? clampYOffset(KuvaItemData.getFloat(stack, TAG_Y_OFFSET, 0.0F)) : 0.0F;
    }

    public static void setColors(ItemStack stack, int color1, int color2) {
        KuvaItemData.update(stack, tag -> {
            tag.setInteger(TAG_COLOR1, clampColor(color1));
            tag.setInteger(TAG_COLOR2, clampColor(color2));
        });
    }

    public static void setGradient(ItemStack stack, int gradient) {
        KuvaItemData.update(stack, tag -> tag.setInteger(TAG_GRADIENT, clampGradient(gradient)));
    }

    public static void setScale(ItemStack stack, float scale) {
        KuvaItemData.update(stack, tag -> tag.setFloat(TAG_SCALE, clampScale(scale)));
    }

    public static void setYOffset(ItemStack stack, float yOffset) {
        KuvaItemData.update(stack, tag -> tag.setFloat(TAG_Y_OFFSET, clampYOffset(yOffset)));
    }

    /** 恢复默认：颜色、渐变、大小、高度的键全删掉，读出来就是缺省值 */
    public static void resetLook(ItemStack stack) {
        KuvaItemData.remove(stack, TAG_COLOR1, TAG_COLOR2, TAG_GRADIENT, TAG_SCALE, TAG_Y_OFFSET);
    }

    /**
     * 调整面板的一次提交：每项先夹到范围内，和缺省值相同的那项把键删掉，只留真正调过的。
     * 所以调回默认的物品和没调过的一模一样，能叠的比较、提示框里「已调整」那行都按这个判断
     */
    public static void applyLook(ItemStack stack, int color1, int color2, int gradient, float scale, float yOffset) {
        int def = EphemeraType.defaultColor(getElement(stack));
        float s = quantize(clampScale(scale));
        float y = quantize(clampYOffset(yOffset));
        KuvaItemData.update(stack, tag -> {
            putOrRemove(tag, TAG_COLOR1, clampColor(color1), def);
            putOrRemove(tag, TAG_COLOR2, clampColor(color2), def);
            putOrRemove(tag, TAG_GRADIENT, clampGradient(gradient), GRADIENT_OFF);
            if (s == 1.0F) {
                tag.removeTag(TAG_SCALE);
            } else {
                tag.setFloat(TAG_SCALE, s);
            }
            if (y == 0.0F) {
                tag.removeTag(TAG_Y_OFFSET);
            } else {
                tag.setFloat(TAG_Y_OFFSET, y);
            }
        });
    }

    private static void putOrRemove(NBTTagCompound tag, String key, int value, int def) {
        if (value == def) {
            tag.removeTag(key);
        } else {
            tag.setInteger(key, value);
        }
    }

    /** 大小、高度只留两位小数：滑条拖出来的浮点尾巴不进存盘，也免得 0.99999 和 1 算两种外观 */
    public static float quantize(float v) {
        return Math.round(v * 100.0F) / 100.0F;
    }

    /** 颜色、渐变、大小、高度里有调过的 */
    public static boolean isTuned(ItemStack stack) {
        return KuvaItemData.has(stack, TAG_COLOR1) || KuvaItemData.has(stack, TAG_COLOR2)
                || KuvaItemData.has(stack, TAG_GRADIENT) || KuvaItemData.has(stack, TAG_SCALE)
                || KuvaItemData.has(stack, TAG_Y_OFFSET);
    }

    private static int readColor(ItemStack stack, String key) {
        if (KuvaItemData.has(stack, key, Constants.NBT.TAG_ANY_NUMERIC)) {
            return clampColor(KuvaItemData.getInt(stack, key, 0));
        }
        return getType(stack) == null ? KuvaPalette.LICH : EphemeraType.defaultColor(getElement(stack));
    }

    /** 只留 RGB 三个字节；太暗的按比例提亮到 {@link #MIN_BRIGHTNESS}，色相不变 */
    public static int clampColor(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int max = Math.max(r, Math.max(g, b));
        if (max >= MIN_BRIGHTNESS) {
            return rgb & 0xFFFFFF;
        }
        if (max == 0) {
            return (MIN_BRIGHTNESS << 16) | (MIN_BRIGHTNESS << 8) | MIN_BRIGHTNESS;
        }
        r = r * MIN_BRIGHTNESS / max;
        g = g * MIN_BRIGHTNESS / max;
        b = b * MIN_BRIGHTNESS / max;
        return (r << 16) | (g << 8) | b;
    }

    public static int clampGradient(int gradient) {
        return gradient < GRADIENT_OFF || gradient > GRADIENT_FLOW ? GRADIENT_OFF : gradient;
    }

    public static float clampScale(float scale) {
        return Float.isFinite(scale) ? Math.max(SCALE_MIN, Math.min(SCALE_MAX, scale)) : 1.0F;
    }

    public static float clampYOffset(float yOffset) {
        return Float.isFinite(yOffset) ? Math.max(Y_OFFSET_MIN, Math.min(Y_OFFSET_MAX, yOffset)) : 0.0F;
    }

    /** tooltip 的正文几行；服务端也能调（GameTest 直接比这里的文本和颜色） */
    public static List<Component> tooltipLines(ItemStack stack) {
        List<Component> lines = new ArrayList<>();
        EphemeraType type = getType(stack);
        TextColor muted = TextColor.fromRgb(KuvaPalette.MUTED);
        if (type == null) {
            lines.add(Component.translatable("item.kuvalich.ephemera.unknown")
                    .withStyle(s -> s.withColor(muted)));
            return lines;
        }
        String element = getElement(stack);
        TextColor elementColor = TextColor.fromRgb(EphemeraType.defaultColor(element));
        lines.add(Component.translatable("item.kuvalich.ephemera.style",
                        Component.translatable(type.nameKey()).withStyle(s -> s.withColor(elementColor)))
                .withStyle(s -> s.withColor(muted)));
        lines.add(Component.translatable("item.kuvalich.ephemera.element",
                        Component.translatable("kuvaweapon.type." + element).withStyle(s -> s.withColor(elementColor)))
                .withStyle(s -> s.withColor(muted)));
        String origin = getOrigin(stack);
        if (!origin.isEmpty()) {
            lines.add(Component.translatable("item.kuvalich.ephemera.origin",
                            Component.literal(origin).withStyle(s -> s.withColor(TextColor.fromRgb(KuvaPalette.LICH))))
                    .withStyle(s -> s.withColor(muted)));
        }
        lines.add(Component.translatable("item.kuvalich.ephemera.colors", swatch(getColor1(stack)), swatch(getColor2(stack)))
                .withStyle(s -> s.withColor(muted)));
        if (isTuned(stack)) {
            lines.add(Component.translatable("item.kuvalich.ephemera.tuned").withStyle(s -> s.withColor(muted)));
        }
        lines.add(Component.translatable(type.descKey()).withStyle(s -> s.withColor(muted).withItalic(true)));
        return lines;
    }

    public static MutableComponent swatch(int rgb) {
        return Component.literal("■").withStyle(s -> s.withColor(TextColor.fromRgb(rgb)));
    }

    public void appendHoverText(@Nonnull ItemStack stack, @Nullable World level, @Nonnull List<Component> tooltip,
                                @Nonnull ITooltipFlag flag) {
        tooltip.addAll(tooltipLines(stack));
    }

    // 1.12.2 的提示框收的是带格式码的字符串，RGB 在这里落到 16 色；只在客户端调到
    @Override
    public void addInformation(@Nonnull ItemStack stack, @Nullable World level, @Nonnull List<String> tooltip,
                               @Nonnull ITooltipFlag flag) {
        List<Component> lines = new ArrayList<>();
        appendHoverText(stack, level, lines, flag);
        for (Component line : lines) {
            tooltip.add(line.toVanilla().getFormattedText());
        }
    }

    @Override
    public @Nonnull EnumRarity getRarity(@Nonnull ItemStack stack) {
        return EnumRarity.EPIC;
    }

    @Override
    public @Nonnull String getItemStackDisplayName(@Nonnull ItemStack stack) {
        return TextLanguage.getOrDefault(getUnlocalizedName(stack)).trim();
    }
}

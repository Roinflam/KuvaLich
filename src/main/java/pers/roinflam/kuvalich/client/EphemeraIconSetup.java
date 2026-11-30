package pers.roinflam.kuvalich.client;

import net.minecraft.util.ResourceLocation;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.List;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 幻纹物品图标：按款式换模型，发光那两层按主色染
 */
public final class EphemeraIconSetup {

    public static final ResourceLocation STYLE_PROPERTY = KuvaIds.of(Reference.MOD_ID, "ephemera_style");

    // 序号写死在这里和 models/item/ephemera.json 的 overrides 里，往款式表加款时两边一起补
    private static final List<EphemeraType> ORDER = Compat.listOf(
            EphemeraType.SURGE, EphemeraType.ORBIT, EphemeraType.PLUME,
            EphemeraType.WING, EphemeraType.COIL, EphemeraType.VORTEX,
            EphemeraType.HALO, EphemeraType.PLACARD, EphemeraType.TORQUE,
            EphemeraType.HORN, EphemeraType.DISC, EphemeraType.CRYSTAL,
            EphemeraType.SCREEN, EphemeraType.TAILS, EphemeraType.HOOK,
            EphemeraType.THORN, EphemeraType.HELIX, EphemeraType.VINE);

    // 乘法染色到不了比主色更亮的颜色，所以亮芯单放一层，染成主色往白里混一半的颜色；贴图脚本按同一个比例出预览
    private static final float HOT_MIX = 0.5F;

    private EphemeraIconSetup() {
    }

    static void registerItemProperties() {
        // 属性值会被夹到 0~1，所以第 n 款返回 n/20，最多 20 款；再加款要连 json 的刻度一起改
        Services.client().registerItemProperty(KuvaLichItems.EPHEMERA.get(), STYLE_PROPERTY,
                (stack, level, entity, seed) -> {
                    EphemeraType type = EphemeraItem.getType(stack);
                    int index = type == null ? -1 : ORDER.indexOf(type);
                    return index < 0 ? 0.0F : (index + 1) / 20.0F;
                });
    }

    static void registerItemColors(KuvaClient.ItemColorSink sink) {
        sink.register((stack, tintIndex) -> switch (tintIndex) {
            case 1 -> EphemeraItem.getColor1(stack);
            case 2 -> mixWhite(EphemeraItem.getColor1(stack), HOT_MIX);
            default -> -1;
        }, KuvaLichItems.EPHEMERA.get());
    }

    static int mixWhite(int rgb, float t) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        r = Math.round(r + (255 - r) * t);
        g = Math.round(g + (255 - g) * t);
        b = Math.round(b + (255 - b) * t);
        return (r << 16) | (g << 8) | b;
    }
}

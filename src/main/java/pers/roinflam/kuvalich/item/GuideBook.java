package pers.roinflam.kuvalich.item;

import net.minecraft.util.text.TextFormatting;
import pers.roinflam.kuvalich.mc112.text.Component;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumRarity;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.world.World;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/**
 * 赤毒玄骸 冒险指南
 *
 * <p>右键打开自带的指南界面（{@code client/gui/guide/GuideScreen}）。首次进服由
 * {@link pers.roinflam.kuvalich.event.BookGiveHandler} 发放一本。</p>
 *
 * <p>界面类只在客户端存在，这里经 {@link #OPEN_SCREEN} 钩子间接打开，
 * 专用服务端加载本类时不会去解析客户端类。</p>
 *
 * @author RoinFlam
 */
public class GuideBook extends Item {

    /** 打开指南界面；默认什么都不做，客户端启动完成后换成真的 */
    public static Runnable OPEN_SCREEN = () -> {
    };

    public GuideBook(@Nonnull Properties properties) {
        super(properties.stacksTo(1).rarity(EnumRarity.UNCOMMON));
    }

    @Nonnull
    @Override
    public ActionResult<ItemStack> use(@Nonnull World level, @Nonnull EntityPlayer player, @Nonnull EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (level.isClientSide()) {
            OPEN_SCREEN.run();
        }
        return ActionResult.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(@Nonnull ItemStack stack, @Nullable World level,
                                @Nonnull List<Component> tooltip, @Nonnull ITooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".tooltip")
                .withStyle(TextFormatting.GRAY, TextFormatting.ITALIC));
    }
}

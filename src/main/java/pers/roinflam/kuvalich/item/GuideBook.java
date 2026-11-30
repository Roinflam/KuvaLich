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
import net.minecraft.util.EnumActionResult;
import pers.roinflam.kuvalich.mc112.text.TextLanguage;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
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

    public GuideBook() {
        setMaxStackSize(1);
    }

    @Override
    public @Nonnull EnumRarity getRarity(@Nonnull ItemStack stack) {
        return EnumRarity.UNCOMMON;
    }

    @Nonnull
    @Override
    public ActionResult<ItemStack> onItemRightClick(@Nonnull World level, @Nonnull EntityPlayer player, @Nonnull EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (level.isRemote) {
            OPEN_SCREEN.run();
        }
        // 1.12.2：没有 CONSUME，两端都回 SUCCESS
        return ActionResult.newResult(EnumActionResult.SUCCESS, stack);
    }

    public void appendHoverText(@Nonnull ItemStack stack, @Nullable World level,
                                @Nonnull List<Component> tooltip, @Nonnull ITooltipFlag flag) {
        tooltip.add(Component.translatable(getUnlocalizedName() + ".tooltip")
                .withStyle(TextFormatting.GRAY, TextFormatting.ITALIC));
    }

    // 1.12.2 的提示框收的是带格式码的字符串；只在客户端调到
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
    public @Nonnull String getItemStackDisplayName(@Nonnull ItemStack stack) {
        return TextLanguage.getOrDefault(getUnlocalizedName(stack)).trim();
    }
}

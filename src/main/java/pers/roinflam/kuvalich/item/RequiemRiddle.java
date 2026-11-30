package pers.roinflam.kuvalich.item;

import pers.roinflam.kuvalich.mc112.text.Component;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumRarity;
import net.minecraft.world.World;
import javax.annotation.Nonnull;
import pers.roinflam.kuvalich.base.item.AbstractRequiemCard;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.fx.FxId;
import pers.roinflam.kuvalich.fx.KuvaFx;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.utils.KuvaPalette;
import pers.roinflam.kuvalich.utils.PlayerFeedback;
import pers.roinflam.kuvalich.mc112.text.TextLanguage;

import net.minecraft.util.EnumActionResult;

/**
 * 安魂谜语
 * Requiem Riddle
 *
 * 使用后可直接查看谜语答案
 * Use to directly view riddle answers
 */
public class RequiemRiddle extends Item {

    public RequiemRiddle() {
        setMaxStackSize(16);
    }

    /**
     * 获取卡片名称组件
     * Get card name component
     */
    private Component getCardName(int id) {
        return Component.translatable(AbstractRequiemCard.getCard(id).getUnlocalizedName());
    }

    /**
     * 右键使用物品（1.20.1新API）
     * Use item on right click (1.20.1 new API)
     */
    @Override
    public @Nonnull ActionResult<ItemStack> onItemRightClick(@Nonnull World level, @Nonnull EntityPlayer player, @Nonnull EnumHand hand) {
        ItemStack itemstack = player.getHeldItem(hand);

        if (!level.isRemote) {
            RequiemCard requiemCard = KuvaPlayerData.get().card(player);
            if (requiemCard != null) {
                if (requiemCard.getOneAnswer() == -1 ||
                        requiemCard.getTwoAnswer() == -1 ||
                        requiemCard.getThreeAnswer() == -1) {

                    // 尚未解密完成 / Not yet fully decrypted
                    // 这里原先多传了一个 getKuvaLevel()，但译文里没有任何占位符，
                    //    Component.translatable 会把多余参数静默丢弃 —— 删掉以免误导
                    PlayerFeedback.chat(player, KuvaPalette.DANGER,
                            "message.kuvalich.requiemRiddleNotAnswer");

                    player.getCooldownTracker().setCooldown(itemstack.getItem(), 200);
                } else {
                    // 显示答案 / Show answers
                    PlayerFeedback.chat(player, KuvaPalette.ACCENT,
                            "message.kuvalich.requiemRiddleAnswer",
                            getCardName(requiemCard.getOneAnswer()),
                            getCardName(requiemCard.getTwoAnswer()),
                            getCardName(requiemCard.getThreeAnswer()));

                    // 三条答案一起亮出来：解密 HUD 滑入，三格同时走一遍揭示（只给本人）
                    if (player instanceof EntityPlayerMP serverPlayer) {
                        KuvaFx.player(serverPlayer, FxId.RIDDLE_SOLVED, serverPlayer.getPositionVector(), -1, 0, 0);
                    }

                    itemstack.shrink(1);
                }
            }
        }

        return ActionResult.newResult(EnumActionResult.SUCCESS, itemstack);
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

package pers.roinflam.kuvalich.item;

import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumRarity;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.mercy.MercyServer;
import pers.roinflam.kuvalich.nemesis.LichDirector;
import pers.roinflam.kuvalich.nemesis.LichState;
import pers.roinflam.kuvalich.nemesis.SummonMode;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.utils.KuvaPalette;
import pers.roinflam.kuvalich.utils.PlayerFeedback;
import pers.roinflam.kuvalich.mc112.text.TextLanguage;


/**
 * 安魂通牒：召来自己的玄骸，不必等它攒满怒气
 *
 * <p>只对用的人自己那只有效：还没有玄骸、它已经在来的路上或就在附近、或者它到不了这里（这个维度它不来、
 * 和平难度、正在处决）时都不会用掉，动作栏说明原因。召的过程交给玄骸导演：先发一句通讯，
 * 过一小会儿在面前现身（对着方块用时优先落在点击面外侧那一格），带召唤的演出、显形期间不出手也不挨打。
 * 用了以后怒气直接填满、无视冷却。创造模式也能用（狩猎平时不找创造模式的玩家，通牒例外），不消耗。
 * 用完 2 秒冷却，防连点。</p>
 */
public class RequiemUltimatum extends Item {

    public RequiemUltimatum() {
        setMaxStackSize(16);
    }

    /** 用完以后的冷却（tick），防连点 */
    private static final int USE_COOLDOWN = 40;

    @Override
    public @Nonnull ActionResult<ItemStack> onItemRightClick(@Nonnull World level, @Nonnull EntityPlayer player, @Nonnull EnumHand hand) {
        ItemStack itemstack = player.getHeldItem(hand);
        if (level.isRemote) {
            return ActionResult.newResult(EnumActionResult.SUCCESS, itemstack);
        }
        if (player instanceof EntityPlayerMP serverPlayer && tryCall(serverPlayer, itemstack, null)) {
            // 1.12.2：没有 CONSUME，用 SUCCESS
            return ActionResult.newResult(EnumActionResult.SUCCESS, itemstack);
        }
        return ActionResult.newResult(EnumActionResult.FAIL, itemstack);
    }

    /** 对着方块用：现身时优先落在点击面外侧那一格 */
    @Override
    public @Nonnull EnumActionResult onItemUse(@Nonnull EntityPlayer user, @Nonnull World level, @Nonnull BlockPos pos,
                                               @Nonnull EnumHand hand, @Nonnull EnumFacing facing,
                                               float hitX, float hitY, float hitZ) {
        if (level.isRemote) {
            return EnumActionResult.SUCCESS;
        }
        if (!(user instanceof EntityPlayerMP player)) {
            return EnumActionResult.FAIL;
        }
        BlockPos feet = pos.offset(facing);
        return tryCall(player, user.getHeldItem(hand), feet) ? EnumActionResult.SUCCESS : EnumActionResult.FAIL;
    }

    /**
     * 召一次：条件不满足时动作栏说明原因、不消耗，返回 false
     *
     * @param preferredFeet 面前落点优先试的那一格，可以为空
     */
    public static boolean tryCall(EntityPlayerMP player, ItemStack stack, @Nullable BlockPos preferredFeet) {
        RequiemCard card = KuvaPlayerData.get().card(player);
        if (card == null || !card.hasLich()) {
            PlayerFeedback.actionBar(player, KuvaPalette.MUTED, "message.kuvalich.ultimatum.no_lich");
            return false;
        }
        LichState state = LichDirector.stateOf(player);
        if (state == LichState.ARRIVING || state == LichState.PRESENT || state == LichState.DOWNED
                || state == LichState.DEPARTING) {
            PlayerFeedback.actionBar(player, KuvaPalette.LICH, "message.kuvalich.ultimatum.already", card.getLichName());
            return false;
        }
        if (!canReach(player)) {
            PlayerFeedback.actionBar(player, KuvaPalette.DANGER, "message.kuvalich.ultimatum.blocked");
            return false;
        }

        float rageBefore = card.getLichRage();
        card.setLichRage(1.0F);
        if (!LichDirector.summonNow(player, SummonMode.ULTIMATUM, preferredFeet)) {
            card.setLichRage(rageBefore);
            PlayerFeedback.actionBar(player, KuvaPalette.LICH, "message.kuvalich.ultimatum.already", card.getLichName());
            return false;
        }
        // 先记下物品：最后一张用掉后 stack 变空，getItem() 就成了空气
        Item item = stack.getItem();
        if (!player.capabilities.isCreativeMode) {
            stack.shrink(1);
        }
        player.getCooldownTracker().setCooldown(item, USE_COOLDOWN);
        PlayerFeedback.actionBar(player, KuvaPalette.LICH, "message.kuvalich.ultimatum.called", card.getLichName());
        return true;
    }

    /** 它能不能来：这个维度它来、不是和平难度、玩家没在处决。创造模式照样能召 */
    private static boolean canReach(EntityPlayerMP player) {
        String dim = dimensionKey(player.world);
        if (!ModConfig.KUVA_LICH.lichHuntDimensions.get().contains(dim)) {
            return false;
        }
        if (player.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            return false;
        }
        return !MercyServer.isBusy(player);
    }

    // 1.12.2 没有维度键：原版三个维度写成 minecraft:overworld 这样，和配置里的维度名单对得上，别的模组的维度用类型名
    private static String dimensionKey(World world) {
        DimensionType type = world.provider.getDimensionType();
        if (type == DimensionType.OVERWORLD || type == DimensionType.NETHER || type == DimensionType.THE_END) {
            return "minecraft:" + type.getName();
        }
        return type.getName();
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

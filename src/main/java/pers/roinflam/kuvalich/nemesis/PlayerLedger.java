package pers.roinflam.kuvalich.nemesis;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.utils.KuvaStackIO;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraftforge.common.util.Constants;

/**
 * 玩家身上的账、收件箱、盟友名册，放在 {@code PlayerPersisted/kuvalich} 下。
 *
 * <p>不放进安魂卡能力：回退旧 jar 时能力只写回自己认识的键，新字段连同里面的物品会被抹掉，
 * {@code PlayerPersisted} 旧版原样读写；重生、从末地回来也由 Forge 自己复制过去。</p>
 *
 * <p>每次都从玩家身上现取、不缓存：重生后旧玩家对象作废，拿着旧的去投递会出现一份投两次。</p>
 */
public final class PlayerLedger {

    public static final String ROOT = "kuvalich";
    private static final String FINALE = "finale";
    private static final String INBOX = "inbox";
    private static final String ALLIES = "allies";
    private static final String ACTIVE_ALLY = "activeAlly";
    private static final String ALLY_COOLDOWN_UNTIL = "allyCooldownUntil";

    private PlayerLedger() {
    }

    private static NBTTagCompound read(EntityPlayer player) {
        return KuvaPlayerData.get().persistedRead(player).getCompoundTag(ROOT);
    }

    // read 取不到时给的是一份没挂上去的新 tag，写回要经 persistedForWrite 挂上
    private static void write(EntityPlayer player, NBTTagCompound root) {
        KuvaPlayerData.get().persistedForWrite(player).put(ROOT, root);
    }

    static HolderLookup.Provider regs(EntityPlayer player) {
        return player.level().registryAccess();
    }

    // ==================== 账 ====================

    @Nullable
    public static Finale getFinale(EntityPlayer player) {
        NBTTagCompound root = read(player);
        return root.contains(FINALE, Constants.NBT.TAG_COMPOUND) ? Finale.load(root.getCompoundTag(FINALE), regs(player)) : null;
    }

    public static boolean hasFinale(EntityPlayer player) {
        return read(player).contains(FINALE, Constants.NBT.TAG_COMPOUND);
    }

    public static void setFinale(EntityPlayer player, @Nullable Finale finale) {
        NBTTagCompound root = read(player);
        if (finale == null) {
            root.remove(FINALE);
        } else {
            root.put(FINALE, finale.save(regs(player)));
        }
        write(player, root);
    }

    /**
     * 选了感化：落定之前先在账上记一笔。落定出错留下的账，巡检和登录补落定都按这里记的选择来，
     * 不会把选了感化的按消灭补发。只写 NBT，代数对不上不记
     */
    public static void markFinaleConvert(EntityPlayer player, int generation) {
        NBTTagCompound root = read(player);
        if (!root.contains(FINALE, Constants.NBT.TAG_COMPOUND)) {
            return;
        }
        NBTTagCompound f = root.getCompoundTag(FINALE);
        if (f.getInt("gen") != generation) {
            return;
        }
        f.setBoolean("convert", true);
        root.put(FINALE, f);
        write(player, root);
    }

    public static boolean finaleMarkedConvert(EntityPlayer player) {
        return read(player).getCompoundTag(FINALE).getBoolean("convert");
    }

    /** 放进已经序列化好的账（{@link Finale#save} 的结果），只写 NBT，不会抛 */
    public static void putFinaleTag(EntityPlayer player, NBTTagCompound finale) {
        NBTTagCompound root = read(player);
        root.put(FINALE, finale);
        write(player, root);
    }

    /**
     * 账里 drops / returns 中读不出物品的原始条目（副本），落定时原样接进收件箱；数量 ≤ 0 的本来就是空的，不要。
     * 和 {@link Finale#load} 发东西用的是同一个判定，一条不会既发出去又留下
     *
     * @param withDrops false = 只取 returns（感化不给掉落）
     */
    static NBTTagList unreadableFinaleItems(EntityPlayer player, boolean withDrops) {
        NBTTagCompound f = read(player).getCompoundTag(FINALE);
        HolderLookup.Provider regs = regs(player);
        NBTTagList out = new NBTTagList();
        for (String key : withDrops ? new String[]{"drops", "returns"} : new String[]{"returns"}) {
            NBTTagList list = f.getTagList(key, Constants.NBT.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                KuvaStackIO.Loaded r = KuvaStackIO.load(list.getCompoundTag(i), regs);
                if (r.unreadable()) {
                    out.add(r.raw());
                }
            }
        }
        return out;
    }

    // ==================== 收件箱 ====================

    public static List<ItemStack> getInbox(EntityPlayer player) {
        return readItems(read(player).getTagList(INBOX, Constants.NBT.TAG_COMPOUND), player.getGameProfile().getName() + " 的收件箱",
                regs(player));
    }

    public static void setInbox(EntityPlayer player, Collection<ItemStack> items) {
        NBTTagCompound root = read(player);
        List<ItemStack> split = splitStacks(items);
        if (split.isEmpty()) {
            root.remove(INBOX);
        } else {
            root.put(INBOX, writeItems(split, regs(player)));
        }
        write(player, root);
        Inbox.inboxGrew(player);
    }

    // 原样接在后面，不把已有条目读出来再写回：读不出来的（比如所属模组暂时卸了）会在重写时丢掉
    public static void addToInbox(EntityPlayer player, Collection<ItemStack> items) {
        appendToInbox(player, writeItems(items, regs(player)));
    }

    /** 接上已经序列化好的条目（{@link #writeItems} 的结果）。只动 NBT，不跑物品代码 */
    public static void appendToInbox(EntityPlayer player, NBTTagList add) {
        if (add.isEmpty()) {
            return;
        }
        NBTTagCompound root = read(player);
        NBTTagList inbox = root.getTagList(INBOX, Constants.NBT.TAG_COMPOUND).copy();
        inbox.addAll(add);
        root.put(INBOX, inbox);
        write(player, root);
        Inbox.inboxGrew(player);
    }

    /**
     * 锁着的格子（读不出的原样数据）被别的入口直接写进了东西：原来那份接进收件箱，调用方已经把它从格子上拿掉了。
     * 拿不到玩家、在客户端或者写收件箱失败，只能记日志
     */
    public static void displacedToInbox(@Nullable EntityPlayer player, NBTTagCompound raw, String what) {
        if (player == null || player.level().isClientSide()) {
            LogUtil.error(what + "，拿不到玩家，原来的数据：" + raw);
            return;
        }
        try {
            NBTTagList add = new NBTTagList();
            add.add(raw.copy());
            appendToInbox(player, add);
            LogUtil.warn(what + "，原来的数据已放进 " + player.getGameProfile().getName() + " 的收件箱：" + raw);
        } catch (RuntimeException e) {
            LogUtil.error(what + "，原来的数据没能放进收件箱：" + raw, e);
        }
    }

    public static boolean hasInbox(EntityPlayer player) {
        return !read(player).getTagList(INBOX, Constants.NBT.TAG_COMPOUND).isEmpty();
    }

    /** 收件箱里还有几件（按数量加总，读不出来的条目不算） */
    public static int inboxCount(EntityPlayer player) {
        int n = 0;
        NBTTagList list = read(player).getTagList(INBOX, Constants.NBT.TAG_COMPOUND);
        HolderLookup.Provider regs = regs(player);
        for (int i = 0; i < list.size(); i++) {
            ItemStack stack = KuvaStackIO.load(list.getCompoundTag(i), regs).stack();
            n += stack.isEmpty() ? 0 : stack.getCount();
        }
        return n;
    }

    /** 收件箱原样的条目（副本），投递用 */
    static NBTTagList inboxTag(EntityPlayer player) {
        return read(player).getTagList(INBOX, Constants.NBT.TAG_COMPOUND).copy();
    }

    static void putInboxTag(EntityPlayer player, NBTTagList list) {
        NBTTagCompound root = read(player);
        if (list.isEmpty()) {
            root.remove(INBOX);
        } else {
            root.put(INBOX, list);
        }
        write(player, root);
    }

    /**
     * 清账：东西接进收件箱、账清掉，同一次写进去。物品先在外面序列化好，写的这一步不会半途抛出
     *
     * @param raw 账里读不出来的原始条目，原样接在后面
     */
    static void settleFinale(EntityPlayer player, Collection<ItemStack> items, NBTTagList raw) {
        NBTTagList add = writeItems(items, regs(player));
        NBTTagCompound root = read(player);
        NBTTagList inbox = root.getTagList(INBOX, Constants.NBT.TAG_COMPOUND).copy();
        inbox.addAll(add);
        inbox.addAll(raw);
        if (inbox.isEmpty()) {
            root.remove(INBOX);
        } else {
            root.put(INBOX, inbox);
        }
        root.remove(FINALE);
        write(player, root);
        Inbox.inboxGrew(player);
    }

    // ==================== 盟友名册（条目格式由盟友那一批定，这里只原样存取） ====================

    public static List<NBTTagCompound> getAllies(EntityPlayer player) {
        NBTTagList list = read(player).getTagList(ALLIES, Constants.NBT.TAG_COMPOUND);
        List<NBTTagCompound> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            out.add(list.getCompoundTag(i).copy());
        }
        return out;
    }

    public static void setAllies(EntityPlayer player, List<NBTTagCompound> allies) {
        NBTTagCompound root = read(player);
        NBTTagList list = new NBTTagList();
        for (NBTTagCompound ally : allies) {
            list.add(ally.copy());
        }
        root.put(ALLIES, list);
        write(player, root);
    }

    /** 出战的那一条（代数），-1 = 没指定 */
    public static int getActiveAlly(EntityPlayer player) {
        NBTTagCompound root = read(player);
        return root.contains(ACTIVE_ALLY, Constants.NBT.TAG_ANY_NUMERIC) ? root.getInt(ACTIVE_ALLY) : -1;
    }

    public static void setActiveAlly(EntityPlayer player, int generation) {
        NBTTagCompound root = read(player);
        root.setInteger(ACTIVE_ALLY, generation);
        write(player, root);
    }

    /** 盟友冷却截止，主世界 gameTime；0 = 没有冷却 */
    public static long getAllyCooldownUntil(EntityPlayer player) {
        return read(player).getLong(ALLY_COOLDOWN_UNTIL);
    }

    public static void setAllyCooldownUntil(EntityPlayer player, long until) {
        NBTTagCompound root = read(player);
        root.setLong(ALLY_COOLDOWN_UNTIL, until);
        write(player, root);
    }

    // ==================== 物品列表 ====================

    /**
     * 按堆叠上限拆开：1.20.1 的 {@code ItemStack.save} 把数量写成 byte，一堆超过 127 存盘读回就成了空气。
     * 空堆丢掉，返回的都是副本
     */
    public static List<ItemStack> splitStacks(Collection<ItemStack> items) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack stack : items) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            int max = Math.max(1, stack.getMaxStackSize());
            int left = stack.getCount();
            while (left > 0) {
                int n = Math.min(max, left);
                out.add(stack.copyWithCount(n));
                left -= n;
            }
        }
        return out;
    }

    public static NBTTagList writeItems(Collection<ItemStack> items, HolderLookup.Provider regs) {
        NBTTagList list = new NBTTagList();
        for (ItemStack stack : splitStacks(items)) {
            list.add(KuvaStackIO.save(stack, regs));
        }
        return list;
    }

    /** 读不出来的条目（数量 ≤ 0、物品已不存在）记 error，不静默跳过 */
    public static List<ItemStack> readItems(NBTTagList list, String what, HolderLookup.Provider regs) {
        List<ItemStack> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            NBTTagCompound tag = list.getCompoundTag(i);
            ItemStack stack = KuvaStackIO.load(tag, regs).stack();
            if (stack.isEmpty()) {
                LogUtil.error(what + " 第 " + i + " 条读不出物品，已跳过：" + tag);
                continue;
            }
            out.add(stack);
        }
        return out;
    }
}

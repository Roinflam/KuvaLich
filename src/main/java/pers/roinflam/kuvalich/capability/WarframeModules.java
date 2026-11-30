package pers.roinflam.kuvalich.capability;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.utils.KuvaStackIO;

/**
 * 战甲模组Capability
 * Warframe Modules Capability
 *
 * 存储玩家的战甲模组数据（8个槽位）
 * Stores player's warframe module data (8 slots)
 *
 * <p>性能修复（本次）：新增 {@code version} 脏标记计数器。</p>
 *
 * <p>问题：{@code WarframeModuleSyncPacket.syncIfChanged} 原先每 5 tick、每玩家
 * 都要对 8 个 {@link ItemStack} 做 {@code tag.hashCode()} 递归全树遍历来做脏检测。
 * 60 人在线时约为每秒 4 × 60 × 8 = 1920 次深度 hash，纯属白烧主线程。</p>
 *
 * <p>修复：所有 setter 在内容<b>真正发生变化</b>时才递增 {@code version}，
 * 同步包只需比较一个 int。变更判定用 {@link ItemStack#matches}，
 * 同引用会短路返回，因此菜单打开期间高频调用 setter 也几乎零开销。</p>
 */
public class WarframeModules {

    private ItemStack one;
    private ItemStack two;
    private ItemStack three;
    private ItemStack four;
    private ItemStack five;
    private ItemStack six;
    private ItemStack seven;
    private ItemStack eight;
    /** 幻纹格；颜色、渐变、大小这些外观参数都在物品自己的 NBT 里 */
    private ItemStack ephemera;

    // 存档键，下标和 unreadable 对应
    private static final String[] KEYS = {"one", "two", "three", "four", "five", "six", "seven", "eight", "ephemera"};

    // 读不出的（所属模组没装）原样留着、存回去照写；那一格本身是空的，军械库里不让往里放
    private final NBTTagCompound[] unreadable = new NBTTagCompound[KEYS.length];

    // 锁着的格子被绕过写进东西时，原来的数据投进这个玩家的收件箱
    @Nullable
    private EntityPlayer owner;

    /**
     * 数据版本号（脏标记）
     * <p>任意槽位内容发生实际变化时递增。用于同步包做 O(1) 脏检测，
     * 替代原先每 5 tick 的全量 NBT 深度 hash。</p>
     */
    private int version = 0;

    public WarframeModules() {
        resetAll();
    }

    /**
     * 重置所有槽位
     * Reset all slots
     */
    private void resetAll() {
        this.one = ItemStack.EMPTY;
        this.two = ItemStack.EMPTY;
        this.three = ItemStack.EMPTY;
        this.four = ItemStack.EMPTY;
        this.five = ItemStack.EMPTY;
        this.six = ItemStack.EMPTY;
        this.seven = ItemStack.EMPTY;
        this.eight = ItemStack.EMPTY;
        this.ephemera = ItemStack.EMPTY;
    }

    // ==================== 版本号 / Version ====================

    /**
     * 获取当前数据版本号
     *
     * @return 版本号，内容变化时递增
     */
    public int getVersion() {
        return version;
    }

    /**
     * 强制标记为已变更（用于克隆、反序列化等整体替换场景）
     */
    private void markDirty() {
        version++;
    }

    /**
     * 判断新值是否与旧值内容不同（相同引用会短路，开销极低）
     *
     * @param oldStack 旧值
     * @param newStack 新值
     * @return 内容不同返回 true
     */
    private static boolean isChanged(ItemStack oldStack, ItemStack newStack) {
        return !ItemStack.matches(oldStack, newStack);
    }

    /** 第 {@code index} 格（0～7 是模组，8 是幻纹格）是读不出的东西 */
    public boolean isUnreadable(int index) {
        return index >= 0 && index < unreadable.length && unreadable[index] != null;
    }

    // 往读不出的格子里放空的照旧留着原样；放进实打实的东西只能留一样，原来的挪进收件箱
    private ItemStack place(int index, @Nullable ItemStack stack) {
        ItemStack newStack = stack != null ? stack : ItemStack.EMPTY;
        if (!newStack.isEmpty() && unreadable[index] != null) {
            NBTTagCompound raw = unreadable[index];
            unreadable[index] = null;
            PlayerLedger.displacedToInbox(owner, raw,
                    "战甲模组 " + KEYS[index] + " 格是读不出的东西，被换成了 " + newStack.getDisplayName().getString());
        }
        return newStack;
    }

    public void bindOwner(@Nullable EntityPlayer player) {
        if (this.owner == null) {
            this.owner = player;
        }
    }

    // ==================== Getters and Setters ====================

    public ItemStack getOne() { return one; }

    public void setOne(ItemStack one) {
        ItemStack newStack = place(0, one);
        if (isChanged(this.one, newStack)) { markDirty(); }
        this.one = newStack;
    }

    public ItemStack getTwo() { return two; }

    public void setTwo(ItemStack two) {
        ItemStack newStack = place(1, two);
        if (isChanged(this.two, newStack)) { markDirty(); }
        this.two = newStack;
    }

    public ItemStack getThree() { return three; }

    public void setThree(ItemStack three) {
        ItemStack newStack = place(2, three);
        if (isChanged(this.three, newStack)) { markDirty(); }
        this.three = newStack;
    }

    public ItemStack getFour() { return four; }

    public void setFour(ItemStack four) {
        ItemStack newStack = place(3, four);
        if (isChanged(this.four, newStack)) { markDirty(); }
        this.four = newStack;
    }

    public ItemStack getFive() { return five; }

    public void setFive(ItemStack five) {
        ItemStack newStack = place(4, five);
        if (isChanged(this.five, newStack)) { markDirty(); }
        this.five = newStack;
    }

    public ItemStack getSix() { return six; }

    public void setSix(ItemStack six) {
        ItemStack newStack = place(5, six);
        if (isChanged(this.six, newStack)) { markDirty(); }
        this.six = newStack;
    }

    public ItemStack getSeven() { return seven; }

    public void setSeven(ItemStack seven) {
        ItemStack newStack = place(6, seven);
        if (isChanged(this.seven, newStack)) { markDirty(); }
        this.seven = newStack;
    }

    public ItemStack getEight() { return eight; }

    public void setEight(ItemStack eight) {
        ItemStack newStack = place(7, eight);
        if (isChanged(this.eight, newStack)) { markDirty(); }
        this.eight = newStack;
    }

    public ItemStack getEphemera() { return ephemera; }

    /**
     * 调用方一律传拷贝进来，界面那边的格子和这里不能是同一个对象。
     * 原地改了这件的 NBT 不会让版本号变，要改外观得改完拷贝一份再调这个
     */
    public void setEphemera(ItemStack ephemera) {
        ItemStack newStack = place(8, ephemera);
        if (isChanged(this.ephemera, newStack)) { markDirty(); }
        this.ephemera = newStack;
    }

    /**
     * 克隆数据
     * Clone data
     *
     * <p>无条件标记脏，保证重生/维度传送后必定重新同步一次。</p>
     */
    public void clone(WarframeModules warframeModules) {
        if (warframeModules == null) {
            return;
        }

        // 锁格先照抄过来再放：那边锁着的格子是空的，放的时候不会把这边的原数据当成被挤掉
        for (int i = 0; i < unreadable.length; i++) {
            unreadable[i] = warframeModules.unreadable[i] == null ? null : warframeModules.unreadable[i].copy();
        }
        this.setOne(warframeModules.getOne());
        this.setTwo(warframeModules.getTwo());
        this.setThree(warframeModules.getThree());
        this.setFour(warframeModules.getFour());
        this.setFive(warframeModules.getFive());
        this.setSix(warframeModules.getSix());
        this.setSeven(warframeModules.getSeven());
        this.setEight(warframeModules.getEight());
        this.setEphemera(warframeModules.getEphemera().copy());

        markDirty();
    }

    // ==================== NBT序列化 / NBT Serialization ====================

    /**
     * 序列化到NBT
     * Serialize to NBT
     */
    // 旧签名给外部的老调用留着；没绑玩家时 1.20.1 存读物品用不上 regs
    public NBTTagCompound serializeNBT() {
        return serializeNBT(fallbackRegs());
    }

    public void deserializeNBT(NBTTagCompound nbt) {
        deserializeNBT(fallbackRegs(), nbt);
    }

    private HolderLookup.Provider fallbackRegs() {
        return owner != null ? owner.level().registryAccess() : RegistryAccess.EMPTY;
    }

    public NBTTagCompound serializeNBT(HolderLookup.Provider regs) {
        NBTTagCompound nbt = new NBTTagCompound();

        nbt.put("one", saveSlot(0, getOne(), regs));
        nbt.put("two", saveSlot(1, getTwo(), regs));
        nbt.put("three", saveSlot(2, getThree(), regs));
        nbt.put("four", saveSlot(3, getFour(), regs));
        nbt.put("five", saveSlot(4, getFive(), regs));
        nbt.put("six", saveSlot(5, getSix(), regs));
        nbt.put("seven", saveSlot(6, getSeven(), regs));
        nbt.put("eight", saveSlot(7, getEight(), regs));
        nbt.put("ephemera", saveSlot(8, getEphemera(), regs));

        return nbt;
    }

    private NBTTagCompound saveSlot(int index, ItemStack stack, HolderLookup.Provider regs) {
        if (stack.isEmpty() && unreadable[index] != null) {
            return unreadable[index].copy();
        }
        return KuvaStackIO.save(stack, regs);
    }

    private ItemStack loadSlot(int index, NBTTagCompound nbt, HolderLookup.Provider regs) {
        KuvaStackIO.Loaded r = KuvaStackIO.load(nbt.getCompoundTag(KEYS[index]), regs);
        unreadable[index] = r.raw();
        return r.stack();
    }

    /**
     * 从NBT反序列化
     * Deserialize from NBT
     *
     * <p>无条件标记脏，保证读档后必定重新同步一次。</p>
     */
    public void deserializeNBT(HolderLookup.Provider regs, NBTTagCompound nbt) {
        if (nbt == null) {
            return;
        }

        this.one = loadSlot(0, nbt, regs);
        this.two = loadSlot(1, nbt, regs);
        this.three = loadSlot(2, nbt, regs);
        this.four = loadSlot(3, nbt, regs);
        this.five = loadSlot(4, nbt, regs);
        this.six = loadSlot(5, nbt, regs);
        this.seven = loadSlot(6, nbt, regs);
        this.eight = loadSlot(7, nbt, regs);
        // 老档没有这个键：getCompound 给空 tag，读出来是空
        this.ephemera = loadSlot(8, nbt, regs);

        markDirty();
    }
}

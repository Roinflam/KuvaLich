package pers.roinflam.kuvalich.platform;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.entity.player.EntityPlayer;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;

import javax.annotation.Nullable;

/**
 * 玩家身上的模组数据。
 * <p>
 * 和 {@code capability/} 的两个数据类一起挪进 common；在那之前放在 forge 模块的同名包里，接口本身不碰 Forge 的类。
 * </p>
 */
public interface KuvaPlayerData {

    static KuvaPlayerData get() {
        return Holder.INSTANCE.get();
    }

    /**
     * 安魂卡和玄骸档案。已经从世界移除的玩家对象（重生、换维度前的旧对象）上取到 null，和 Forge 能力失效时一样；
     * 拿着旧对象的代码靠这个发现自己该换新对象了。
     */
    @Nullable
    RequiemCard card(EntityPlayer player);

    /** 战甲模组槽和幻纹格，移除后同 {@link #card}。 */
    @Nullable
    WarframeModules modules(EntityPlayer player);

    /**
     * 死亡重生后还在的那棵数据（Forge 的 {@code PlayerPersisted}），只许读。
     * 玩家从没写过时给的是一份没挂到玩家身上的空 tag，读的时候不能往存档里多写出一个空节点。
     */
    NBTTagCompound persistedRead(EntityPlayer player);

    /** 同一棵数据，要写时取：不存在就建好挂上，返回的就是挂着的那份，直接改。 */
    NBTTagCompound persistedForWrite(EntityPlayer player);

    /** 玩家身上不跟着重生走的自定义数据（Forge 的 {@code getPersistentData()} 根上、{@code PlayerPersisted} 以外的部分）。 */
    NBTTagCompound volatileData(EntityPlayer player);

    final class Holder {
        static final Services.Lazy<KuvaPlayerData> INSTANCE =
                new Services.Lazy<>(pers.roinflam.kuvalich.forge.platform.ForgePlayerData::new);

        private Holder() {
        }
    }
}

package pers.roinflam.kuvalich.mc112.migration;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pers.roinflam.kuvalich.utils.Reference;

/**
 * 「旧档世界」：新版第一次打开一个已经存在、又没有本模组新版标记的世界时记下来，存进世界数据，之后不再变。
 * <p>
 * 只有 2.0.0 升上来的世界才认的东西（老卡按当前等级上限算、隐藏药水残留的修饰符）都先问这里。
 * 新建的世界记成不是旧档，以后手写 NBT 弄出来的同样格式的东西也不会被当成老东西。
 * <p>
 * 「已经存在」按读进来时的世界总时长判：新建的世界在第一个 tick 之前是 0，玩过的都大于 0。
 * 标记和 {@code level.dat} 在同一次存盘里写，不会出现时长已经存下去、标记没存的情况。
 */
@Mod.EventBusSubscriber(modid = Reference.MOD_ID)
public final class LegacyWorld {

    private static final Logger LOGGER = LogManager.getLogger("kuvalich");

    /** 存在 {@code data/kuvalich_world.dat} */
    public static final String DATA_NAME = Reference.MOD_ID + "_world";

    private static volatile boolean legacy;

    private LegacyWorld() {
    }

    /** 当前打开的世界是不是从 2.0.0 升上来的。没有打开的世界时是 false。 */
    public static boolean isLegacyWorld() {
        return legacy;
    }

    /**
     * 客户端没有世界数据，连专用服时由同步包把服务端的结论写过来；退出时写回 false。
     * 单人游戏里客户端和内置服务端共用这一份，不用另写。
     */
    public static void applyFromServer(boolean fromServer) {
        legacy = fromServer;
    }

    static boolean decide(long totalWorldTime) {
        return totalWorldTime > 0L;
    }

    /**
     * 读出这个世界的标记，没有就按现在的总时长定下来并登记存盘。
     * 同一个世界反复调结果不变：第一次之后读到的都是存下的那份。
     */
    public static boolean resolve(MapStorage storage, long totalWorldTime) {
        Data data = (Data) storage.getOrLoadData(Data.class, DATA_NAME);
        if (data == null) {
            data = new Data(DATA_NAME);
            data.legacy = decide(totalWorldTime);
            storage.setData(DATA_NAME, data);
            data.markDirty();
            if (data.legacy) {
                LOGGER.info("这个世界是旧版存档升上来的，按旧档世界处理（老模组卡按当前等级上限算、清隐藏药水残留的属性修饰符）");
            }
        }
        return data.legacy;
    }

    // 要比本模组读玩家、加载区块实体都早：WorldEvent.Load 在出生点区块加载和玩家进服之前发
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onWorldLoad(WorldEvent.Load event) {
        World world = event.getWorld();
        if (world.isRemote || world.provider.getDimension() != 0) {
            return;
        }
        legacy = resolve(world.getMapStorage(), world.getTotalWorldTime());
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        World world = event.getWorld();
        if (!world.isRemote && world.provider.getDimension() == 0) {
            legacy = false;
        }
    }

    public static final class Data extends WorldSavedData {

        private static final String KEY = "LegacyWorld";

        boolean legacy;

        // MapStorage 按 (String) 构造器反射建
        public Data(String name) {
            super(name);
        }

        public boolean isLegacy() {
            return legacy;
        }

        @Override
        public void readFromNBT(NBTTagCompound nbt) {
            legacy = nbt.getBoolean(KEY);
        }

        @Override
        public NBTTagCompound writeToNBT(NBTTagCompound compound) {
            compound.setBoolean(KEY, legacy);
            return compound;
        }
    }
}

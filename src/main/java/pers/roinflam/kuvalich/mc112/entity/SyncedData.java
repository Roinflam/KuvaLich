package pers.roinflam.kuvalich.mc112.entity;

import com.google.common.base.Optional;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializer;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

// 实体同步数据：1.20.1 SynchedEntityData 的写法换到 EntityDataManager。
// 序列化器照 1.20.1 的名字给；1.12.2 的可空 UUID 是 Guava 的 Optional，不是 java.util 的
public final class SyncedData {

    public static final DataSerializer<Integer> INT = DataSerializers.VARINT;
    public static final DataSerializer<Boolean> BOOLEAN = DataSerializers.BOOLEAN;
    public static final DataSerializer<Byte> BYTE = DataSerializers.BYTE;
    public static final DataSerializer<Float> FLOAT = DataSerializers.FLOAT;
    public static final DataSerializer<String> STRING = DataSerializers.STRING;
    public static final DataSerializer<Optional<UUID>> OPTIONAL_UUID = DataSerializers.OPTIONAL_UNIQUE_ID;
    public static final DataSerializer<NBTTagCompound> COMPOUND_TAG = DataSerializers.COMPOUND_TAG;

    private SyncedData() {
    }

    public static <T> DataParameter<T> defineId(Class<? extends Entity> owner, DataSerializer<T> serializer) {
        return EntityDataManager.createKey(owner, serializer);
    }

    // 1.20.1 SynchedEntityData#hasItem。1.12.2 没有公开的查法，按编号在全部条目里找
    public static boolean hasItem(@Nullable EntityDataManager data, DataParameter<?> key) {
        if (data == null) {
            return false;
        }
        List<EntityDataManager.DataEntry<?>> all = data.getAll();
        if (all == null) {
            return false;
        }
        for (EntityDataManager.DataEntry<?> e : all) {
            if (e.getKey().getId() == key.getId()) {
                return true;
            }
        }
        return false;
    }

    // 全部条目（拷贝出来的，改它不影响实体；要改值用 EntityDataManager#set）
    public static List<EntityDataManager.DataEntry<?>> items(EntityDataManager data) {
        List<EntityDataManager.DataEntry<?>> all = data.getAll();
        return all == null ? Collections.emptyList() : all;
    }
}

package pers.roinflam.kuvalich.datafix;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * 原版实体区块修复器不认本模组实体：Entities 列表里有一只读不出类型，整个列表连同
 * 同区块的掉落物、展示框、原版生物都原样跳过，物品和效果升级后就没了。
 * 修之前把本模组实体（任意一层 Passengers 里的也算）临时换成僵尸，修完换回来。
 * 3465 到 3955 之间没有专门改僵尸的修复，僵尸的类型只多带手持和盔甲，赤毒实体身上的装备也一起修了。
 */
public final class EntityChunkStandIn {

    public static final String STAND_IN = "minecraft:zombie";
    // 原 id 跟着实体自己走，不按列表下标记：修复器把列表重排或拆开时也找得回来
    static final String ORIGINAL_ID = "KuvaLichOriginalId";
    private static final String PREFIX = "kuvalich:";

    private EntityChunkStandIn() {
    }

    public static boolean hasModEntities(CompoundTag chunk) {
        return anyModEntity(chunk.getList("Entities", Tag.TAG_COMPOUND));
    }

    // 原地改，调用方自己先拷一份
    public static int hide(CompoundTag chunk) {
        return hideAll(chunk.getList("Entities", Tag.TAG_COMPOUND));
    }

    public static int restore(CompoundTag chunk) {
        return restoreAll(chunk.getList("Entities", Tag.TAG_COMPOUND));
    }

    private static boolean isModEntity(CompoundTag entity) {
        return entity.contains("id", Tag.TAG_STRING) && entity.getString("id").startsWith(PREFIX);
    }

    private static boolean anyModEntity(ListTag entities) {
        for (int i = 0; i < entities.size(); i++) {
            CompoundTag entity = entities.getCompound(i);
            if (isModEntity(entity) || anyModEntity(entity.getList("Passengers", Tag.TAG_COMPOUND))) {
                return true;
            }
        }
        return false;
    }

    private static int hideAll(ListTag entities) {
        int count = 0;
        for (int i = 0; i < entities.size(); i++) {
            CompoundTag entity = entities.getCompound(i);
            if (isModEntity(entity)) {
                entity.putString(ORIGINAL_ID, entity.getString("id"));
                entity.putString("id", STAND_IN);
                count++;
            }
            count += hideAll(entity.getList("Passengers", Tag.TAG_COMPOUND));
        }
        return count;
    }

    private static int restoreAll(ListTag entities) {
        int count = 0;
        for (int i = 0; i < entities.size(); i++) {
            CompoundTag entity = entities.getCompound(i);
            if (entity.contains(ORIGINAL_ID, Tag.TAG_STRING)) {
                entity.putString("id", entity.getString(ORIGINAL_ID));
                entity.remove(ORIGINAL_ID);
                count++;
            }
            count += restoreAll(entity.getList("Passengers", Tag.TAG_COMPOUND));
        }
        return count;
    }
}

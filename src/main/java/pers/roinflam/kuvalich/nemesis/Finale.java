package pers.roinflam.kuvalich.nemesis;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTBase;
import net.minecraft.item.ItemStack;
import javax.annotation.Nullable;

import java.util.List;
import com.github.bsideup.jabel.Desugar;
import net.minecraftforge.common.util.Constants;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 一场终结定案后的账：定案时把这只玄骸的身份和要发的东西全部定好，落定时整条取走。
 *
 * @param drops   定案时掷好的击杀奖励
 * @param returns 被没收、要还给玩家的东西
 */
public @Desugar record Finale(int generation, long seed, String name, int rank, int weapon, int weaponLevel, String weaponType,
                     String ephemera, List<ItemStack> drops, List<ItemStack> returns, String dim, double x, double y,
                     double z) {

    public Finale {
        name = name == null ? "" : name;
        weaponType = weaponType == null ? "" : weaponType;
        ephemera = ephemera == null ? "" : ephemera;
        dim = dim == null ? "" : dim;
        drops = PlayerLedger.splitStacks(drops == null ? Compat.listOf() : drops);
        returns = PlayerLedger.splitStacks(returns == null ? Compat.listOf() : returns);
    }

    /** GameTest 用：不为 null 时在 save 开头调一下，在里面抛异常就是「物品序列化出错」 */
    @Nullable
    public static volatile Runnable faultOnSave;

    public NBTTagCompound save(HolderLookup.Provider regs) {
        if (faultOnSave != null) {
            faultOnSave.run();
        }
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("gen", generation);
        tag.setLong("seed", seed);
        tag.setString("name", name);
        tag.setInteger("rank", rank);
        tag.setInteger("weapon", weapon);
        tag.setInteger("weaponLevel", weaponLevel);
        tag.setString("weaponType", weaponType);
        tag.setString("ephemera", ephemera);
        tag.put("drops", PlayerLedger.writeItems(drops, regs));
        tag.put("returns", PlayerLedger.writeItems(returns, regs));
        tag.setString("dim", dim);
        tag.setDouble("x", x);
        tag.setDouble("y", y);
        tag.setDouble("z", z);
        return tag;
    }

    public static Finale load(NBTTagCompound tag, HolderLookup.Provider regs) {
        String what = "终结账（第 " + tag.getInt("gen") + " 代 " + tag.getString("name") + "）";
        return new Finale(tag.getInt("gen"), tag.getLong("seed"), tag.getString("name"), tag.getInt("rank"),
                tag.contains("weapon", Constants.NBT.TAG_ANY_NUMERIC) ? tag.getInt("weapon") : -1, tag.getInt("weaponLevel"),
                tag.getString("weaponType"), tag.getString("ephemera"),
                PlayerLedger.readItems(tag.getTagList("drops", Constants.NBT.TAG_COMPOUND), what + "的掉落", regs),
                PlayerLedger.readItems(tag.getTagList("returns", Constants.NBT.TAG_COMPOUND), what + "的归还", regs),
                tag.getString("dim"), tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
    }
}

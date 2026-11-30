package pers.roinflam.kuvalich.mc112.registry;

import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// 1.12.2 没有菜单注册表，界面经 IGuiHandler 按整数编号开。编号按登记顺序从 0 起，两端登记顺序一样所以对得上。
public final class MenuType<T extends Container> {

    private static final List<MenuType<?>> BY_ID = new ArrayList<>();

    private final Factory<T> factory;
    private final int id;
    @Nullable
    private ResourceLocation name;

    public MenuType(@Nonnull Factory<T> factory) {
        this.factory = factory;
        synchronized (BY_ID) {
            this.id = BY_ID.size();
            BY_ID.add(this);
        }
    }

    public int getId() {
        return id;
    }

    @Nullable
    public ResourceLocation getName() {
        return name;
    }

    public void setName(@Nonnull ResourceLocation name) {
        if (this.name != null && !this.name.equals(name)) {
            throw new IllegalStateException("菜单类型已经有名字了：" + this.name);
        }
        this.name = name;
    }

    // 1.20.1 的界面标题是方块注册名对应的 container.<命名空间>.<名>
    @Nonnull
    public String titleKey() {
        ResourceLocation n = name;
        return n == null ? "container.unknown" : "container." + n.getResourceDomain() + "." + n.getResourcePath();
    }

    // windowId 在 1.12.2 由 FML 开界面后写进 Container.windowId，这里传进去的值只给构造用
    @Nonnull
    public T create(int windowId, @Nonnull InventoryPlayer inv, @Nonnull BlockPos pos) {
        return factory.create(windowId, inv, pos);
    }

    @Nullable
    public static MenuType<?> byId(int id) {
        synchronized (BY_ID) {
            return id >= 0 && id < BY_ID.size() ? BY_ID.get(id) : null;
        }
    }

    @Nonnull
    public static List<MenuType<?>> all() {
        synchronized (BY_ID) {
            return Collections.unmodifiableList(new ArrayList<>(BY_ID));
        }
    }

    @Override
    public String toString() {
        return "MenuType{" + name + "#" + id + "}";
    }

    @FunctionalInterface
    public interface Factory<T extends Container> {
        T create(int windowId, InventoryPlayer inv, BlockPos pos);
    }
}

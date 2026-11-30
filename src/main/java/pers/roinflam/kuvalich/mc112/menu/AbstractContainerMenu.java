package pers.roinflam.kuvalich.mc112.menu;

import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;

import java.util.ArrayList;
import java.util.List;

/**
 * 补上 1.20.1 菜单的数据槽：{@link #addDataSlot} / {@link #addDataSlots} 登记的值在
 * {@link #detectAndSendChanges} 里变了就按窗口属性发出去，客户端在 {@link #updateProgressBar} 收。
 * 数据槽的编号就是登记顺序，两端照同样的顺序登记就对得上。
 */
public abstract class AbstractContainerMenu extends Container {

    private final List<DataSlot> dataSlots = new ArrayList<>();

    protected DataSlot addDataSlot(DataSlot slot) {
        dataSlots.add(slot);
        return slot;
    }

    protected void addDataSlots(ContainerData data) {
        for (int i = 0; i < data.getCount(); i++) {
            addDataSlot(DataSlot.forContainer(data, i));
        }
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        for (int i = 0; i < dataSlots.size(); i++) {
            DataSlot slot = dataSlots.get(i);
            if (slot.checkAndClearUpdateFlag()) {
                int value = slot.get();
                for (IContainerListener listener : listeners) {
                    listener.sendWindowProperty(this, i, value);
                }
            }
        }
    }

    // 刚打开时整份发一遍，同 1.20.1 的 sendAllDataToRemote
    @Override
    public void addListener(IContainerListener listener) {
        super.addListener(listener);
        for (int i = 0; i < dataSlots.size(); i++) {
            listener.sendWindowProperty(this, i, dataSlots.get(i).get());
        }
    }

    // 1.12.2 原版这个方法只在客户端有，覆写本身不碰客户端类
    @Override
    public void updateProgressBar(int id, int data) {
        if (id >= 0 && id < dataSlots.size()) {
            dataSlots.get(id).set(data);
        }
    }

    /** 1.20.1 的 setData，客户端收到数据槽的值时走这里。 */
    public void setData(int id, int data) {
        updateProgressBar(id, data);
    }
}

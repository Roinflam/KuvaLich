package pers.roinflam.kuvalich.mc112.menu;

// 1.20.1 ContainerData 的同名替身，经 AbstractContainerMenu.addDataSlots 走窗口属性同步
public interface ContainerData {

    int get(int index);

    void set(int index, int value);

    int getCount();
}

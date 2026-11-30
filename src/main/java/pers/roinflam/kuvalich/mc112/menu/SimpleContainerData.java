package pers.roinflam.kuvalich.mc112.menu;

public class SimpleContainerData implements ContainerData {

    private final int[] ints;

    public SimpleContainerData(int size) {
        this.ints = new int[size];
    }

    @Override
    public int get(int index) {
        return ints[index];
    }

    @Override
    public void set(int index, int value) {
        ints[index] = value;
    }

    @Override
    public int getCount() {
        return ints.length;
    }
}

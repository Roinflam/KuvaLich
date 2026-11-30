package pers.roinflam.kuvalich.mc112.menu;

// 1.20.1 DataSlot 的同名替身。线上按 short 传，同 1.20.1：超出 -32768～32767 的值到客户端会被截成 16 位
public abstract class DataSlot {

    private int prevValue;

    public static DataSlot forContainer(ContainerData data, int index) {
        return new DataSlot() {
            @Override
            public int get() {
                return data.get(index);
            }

            @Override
            public void set(int value) {
                data.set(index, value);
            }
        };
    }

    public static DataSlot shared(int[] values, int index) {
        return new DataSlot() {
            @Override
            public int get() {
                return values[index];
            }

            @Override
            public void set(int value) {
                values[index] = value;
            }
        };
    }

    public static DataSlot standalone() {
        return new DataSlot() {
            private int value;

            @Override
            public int get() {
                return value;
            }

            @Override
            public void set(int value) {
                this.value = value;
            }
        };
    }

    public abstract int get();

    public abstract void set(int value);

    public boolean checkAndClearUpdateFlag() {
        int v = get();
        boolean changed = v != prevValue;
        prevValue = v;
        return changed;
    }
}

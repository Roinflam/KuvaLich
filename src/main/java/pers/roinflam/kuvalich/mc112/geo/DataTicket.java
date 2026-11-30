package pers.roinflam.kuvalich.mc112.geo;

/** 1.20.1 GeckoLib 4 {@code DataTicket}：动画状态里附加数据的键，按对象本身判等。 */
public final class DataTicket<D> {

    private final String id;
    private final Class<? extends D> objectType;

    public DataTicket(String id, Class<? extends D> objectType) {
        this.id = id;
        this.objectType = objectType;
    }

    public String id() {
        return this.id;
    }

    public Class<? extends D> objectType() {
        return this.objectType;
    }

    @Override
    public String toString() {
        return "DataTicket[" + this.id + "]";
    }
}

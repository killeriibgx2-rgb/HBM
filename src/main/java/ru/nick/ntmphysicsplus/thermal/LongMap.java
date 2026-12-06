package ru.nick.ntmphysicsplus.thermal;

/**
 * Minimal open-addressing long -> object map (no boxing, zero dependencies).
 * Used for sparse brick storage: cold world costs nothing.
 */
public final class LongMap<V> {

    private long[] keys;
    private Object[] values;
    private int mask;
    private int size;
    private int resizeAt;

    public LongMap() {
        this(64);
    }

    public LongMap(int expected) {
        int cap = 16;
        while (cap < expected * 2) {
            cap <<= 1;
        }
        keys = new long[cap];
        values = new Object[cap];
        mask = cap - 1;
        resizeAt = cap / 2;
    }

    @SuppressWarnings("unchecked")
    public V get(long key) {
        int i = index(key);
        while (values[i] != null) {
            if (keys[i] == key) {
                return (V) values[i];
            }
            i = (i + 1) & mask;
        }
        return null;
    }

    public boolean containsKey(long key) {
        int i = index(key);
        while (values[i] != null) {
            if (keys[i] == key) {
                return true;
            }
            i = (i + 1) & mask;
        }
        return false;
    }

    public void put(long key, V value) {
        int i = index(key);
        while (values[i] != null) {
            if (keys[i] == key) {
                values[i] = value;
                return;
            }
            i = (i + 1) & mask;
        }
        keys[i] = key;
        values[i] = value;
        size++;
        if (size >= resizeAt) {
            grow();
        }
    }

    /** Insert without resize checks (used internally by {@link #grow()}). */
    private void insertRaw(long key, V value) {
        int i = index(key);
        while (values[i] != null) {
            if (keys[i] == key) {
                values[i] = value;
                return;
            }
            i = (i + 1) & mask;
        }
        keys[i] = key;
        values[i] = value;
        size++;
    }

    public int size() {
        return size;
    }

    /** Direct slot access for iteration: slot in [0, capacity()). */
    public int capacity() {
        return values.length;
    }

    @SuppressWarnings("unchecked")
    public V valueAt(int slot) {
        return (V) values[slot];
    }

    public long keyAt(int slot) {
        return keys[slot];
    }

    private int index(long key) {
        int h = (int) (key ^ (key >>> 32));
        h = h * 0x9E3779B9;
        return h & mask;
    }

    private void grow() {
        long[] oldKeys = keys;
        Object[] oldValues = values;
        int cap = values.length * 2;
        keys = new long[cap];
        values = new Object[cap];
        mask = cap - 1;
        resizeAt = (int) (cap * 0.5);
        size = 0;
        for (int i = 0; i < oldValues.length; i++) {
            if (oldValues[i] != null) {
                insertRaw(oldKeys[i], (V) oldValues[i]);
            }
        }
    }
}

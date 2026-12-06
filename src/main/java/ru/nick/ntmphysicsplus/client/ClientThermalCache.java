package ru.nick.ntmphysicsplus.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-side cache of block temperatures for the scanner overlay. */
public final class ClientThermalCache {

    private static final Map<Long, Float> DATA = new ConcurrentHashMap<>();
    private static volatile int lastBatch = Integer.MIN_VALUE;

    private ClientThermalCache() {
    }

    /** Applies a sync batch; a new batch id replaces all previous data. */
    public static void applyBatch(int batchId, long[] packed, float[] temps) {
        if (batchId != lastBatch) {
            DATA.clear();
            lastBatch = batchId;
        }
        for (int i = 0; i < packed.length; i++) {
            DATA.put(packed[i], temps[i]);
        }
    }

    public static void clear() {
        DATA.clear();
        lastBatch = Integer.MIN_VALUE;
    }

    public static Map<Long, Float> entries() {
        return DATA;
    }

    /** Temperature of one block, or null when it is not synced yet. */
    public static Float temperatureAt(long packedPos) {
        return DATA.get(packedPos);
    }
}

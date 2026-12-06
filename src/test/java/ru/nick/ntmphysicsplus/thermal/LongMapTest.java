package ru.nick.ntmphysicsplus.thermal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Sparse storage basics: put/get/resize with arbitrary long keys. */
class LongMapTest {

    @Test
    void putGetResize() {
        LongMap<String> map = new LongMap<>(4);
        for (int i = 0; i < 1000; i++) {
            map.put(i * 7919L - 12345L, "v" + i);
        }
        assertEquals(1000, map.size());
        for (int i = 0; i < 1000; i++) {
            assertEquals("v" + i, map.get(i * 7919L - 12345L));
        }
        assertNull(map.get(42L));
        map.put(-1L, "minus");
        assertEquals("minus", map.get(-1L));
        assertEquals("minus", map.get(0xFFFFFFFFFFFFFFFFL)); // same bit pattern
    }
}

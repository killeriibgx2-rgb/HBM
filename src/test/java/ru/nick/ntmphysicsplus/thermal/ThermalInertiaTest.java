package ru.nick.ntmphysicsplus.thermal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Thermal inertia: a heated concrete room must NOT cool down instantly when
 * the fire dies — warm walls and floor give stored heat back to the air.
 * The decay is slow (hours), not a cliff.
 */
class ThermalInertiaTest {

    @Test
    void heatedConcreteRoomCoolsSlowly() {
        TestRooms.Room room = new TestRooms.Room(MaterialRegistry.CONCRETE);
        room.soilRing(1.5);
        room.charge(45.0, 40.0, 30.0); // well-heated state: air/skins/mass
        double peak = room.airAverage();

        double dt = 8.0;
        room.step(dt, 75);                               // 10 min
        double r10 = room.retention(peak);
        room.step(dt, 150);                              // +20 min → 30 min total
        double r30 = room.retention(peak);
        room.step(dt, 450);                              // +1 h total
        double r60 = room.retention(peak);
        room.step(dt, 1350);                             // +4 h total
        double r240 = room.retention(peak);

        assertTrue(r10 >= 0.75, "temperature must not collapse in the first 10 min: " + r10);
        assertTrue(r30 >= 0.70, "still warm after 30 min: " + r30);
        assertTrue(r240 >= 0.50, "thermal mass keeps the room warm for hours: " + r240);
        assertTrue(r10 > r30 && r30 > r60 && r60 > r240,
                "decay must be smooth and monotone: " + r10 + " " + r30 + " " + r60 + " " + r240);
    }
}

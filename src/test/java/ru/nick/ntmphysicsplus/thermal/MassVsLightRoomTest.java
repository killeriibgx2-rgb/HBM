package ru.nick.ntmphysicsplus.thermal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Massive vs light room: two identically heated rooms (concrete vs wool walls)
 * lose heat through the same ventilation path. The massive room is sustained by
 * heat given back from the walls; the light room (little stored energy) decays away.
 */
class MassVsLightRoomTest {

    @Test
    void concreteRoomOutlastsLightRoom() {
        TestRooms.Room concrete = new TestRooms.Room(MaterialRegistry.CONCRETE);
        TestRooms.Room wool = new TestRooms.Room(MaterialRegistry.WOOL);
        concrete.charge(45.0, 40.0, 30.0);
        wool.charge(45.0, 40.0, 30.0);
        concrete.vent(2.0); // identical air-cell ventilation, W/K per cell
        wool.vent(2.0);
        double peakC = concrete.airAverage();
        double peakW = wool.airAverage();

        double dt = 8.0;
        concrete.step(dt, 75);   // 10 min
        wool.step(dt, 75);
        double c10 = concrete.retention(peakC);
        double w10 = wool.retention(peakW);

        concrete.step(dt, 825);  // +110 min → 2 h total
        wool.step(dt, 825);
        double c120 = concrete.retention(peakC);
        double w120 = wool.retention(peakW);

        assertTrue(c120 >= 0.25, "concrete room sustained by wall give-back: " + c120);
        assertTrue(w120 <= 0.18, "light room must decay away: " + w120);
        assertTrue(c120 - w120 >= 0.15, "clear gap between massive and light rooms: " + (c120 - w120));
        assertTrue(w10 - w120 >= 0.15, "light room loses most of its heat within 2 h: " + (w10 - w120));
        assertTrue(c10 - c120 <= 0.10, "concrete room barely drops over the same window: " + (c10 - c120));
    }
}

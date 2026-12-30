package dev.exoverse.core;

import dev.exoverse.core.astro.*;
import dev.exoverse.core.flight.Ship;
import dev.exoverse.core.habitat.*;
import dev.exoverse.core.math.*;
import dev.exoverse.core.power.PowerGrid;
import dev.exoverse.core.survival.*;
import java.util.*;

/** Dependency-free test runner: exits non-zero on any failure. */
public final class CoreTests {
    private static int passed, failed;
    private static void check(String name, boolean ok, Object detail) {
        if (ok) passed++; else { failed++; System.out.println("FAIL " + name + " -> " + detail); }
    }
    private static void near(String name, double actual, double expected, double relTol) {
        check(name, Math.abs(actual - expected) <= Math.abs(expected) * relTol + 1e-9, actual + " != " + expected);
    }

    public static void main(String[] args) {
        orbits(); flight(); habitat(); survivalAndPower();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    static void orbits() {
        Body e = Body.EARTH;
        near("LEO speed", Orbits.circularVelocity(e, 400_000), 7673, 0.002);
        near("surface escape", Orbits.escapeVelocity(e, 0), 11186, 0.002);
        near("ISS period", Orbits.period(e.mu, e.radius + 400_000), 5544, 0.005);
        near("Moon g", Body.MOON.surfaceGravity(), 1.62, 0.01);
        near("Mars g", Body.MARS.surfaceGravity(), 3.72, 0.01);
        near("Venus pressure", Body.VENUS.pressureAt(0), 92e5, 0.001);
        near("Venus density", Body.VENUS.densityAt(0), 66, 0.03);
        var t = Orbits.hohmann(Body.SUN.mu, e.orbitRadius, Body.MARS.orbitRadius);
        near("Earth-Mars dv", t.totalDv(), 5594, 0.01);
        near("Earth-Mars days", t.seconds() / 86400, 259, 0.01);

        Random rng = new Random(1);
        for (int i = 0; i < 500; i++) {
            double r = e.radius + 2e5 + rng.nextDouble() * 4e7;
            double v = Math.sqrt(e.mu / r) * (0.3 + rng.nextDouble() * 1.7); // includes hyperbolic
            var s = new Orbits.State(new Vec3(r, 0, 0),
                    new Vec3(rng.nextDouble() - 0.5, rng.nextDouble() - 0.5, rng.nextDouble() - 0.5).normalized().scale(v));
            double dt = (rng.nextDouble() - 0.5) * 20_000;
            var p = Orbits.propagate(e.mu, s, dt);
            var back = Orbits.propagate(e.mu, p, -dt);
            double energy = s.velocity().dot(s.velocity()) / 2 - e.mu / r;
            double energy2 = p.velocity().dot(p.velocity()) / 2 - e.mu / p.position().length();
            // Skip near-radial paths that pass through the planet's centre (ill-conditioned).
            if (Orbits.periapsis(e.mu, s) < 1e6) continue;
            check("energy #" + i, Math.abs(energy2 - energy) < 1e-5 * e.mu / r, energy + " vs " + energy2);
            check("reversible #" + i, back.position().sub(s.position()).length() < 100,
                    back.position().sub(s.position()).length());
        }
    }

    static Ship testShip() {
        Ship s = new Ship();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) s.addPart(new Ship.Part(new Vec3(x, 0, z), 500));
        s.addTank(new Ship.Tank(new Vec3(0, 1, 0), 5000));
        return s;
    }

    static void flight() {
        Body m = Body.MOON;
        // Numerical integrator must agree with the analytic orbit.
        Ship s = testShip();
        s.position = new Vec3(m.radius + 100_000, 0, 0);
        s.velocity = new Vec3(0, 0, Orbits.circularVelocity(m, 100_000));
        var start = new Orbits.State(s.position, s.velocity);
        s.step(m, 600);
        var exact = Orbits.propagate(m.mu, start, 600);
        check("integrator vs analytic", s.position.sub(exact.position()).length() < 1,
                s.position.sub(exact.position()).length());

        // Tsiolkovsky: burn all fuel with negligible gravity.
        Body far = Body.MOON;
        Ship r = testShip();
        r.position = new Vec3(1e12, 0, 0);
        var main = new Ship.Thruster(new Vec3(0, -1, 0), new Vec3(0, 1, 0), 100_000, 320);
        r.addThruster(main);
        main.setThrottle(1);
        double m0 = r.mass();
        r.step(far, 400);
        near("rocket equation", r.velocity.y(), 320 * Ship.G0 * Math.log(m0 / (m0 - 5000)), 0.002);
        check("tanks empty", r.fuel() < 1e-6, r.fuel());

        // An off-centre thruster spins the ship.
        Ship o = testShip();
        o.position = new Vec3(1e12, 0, 0);
        var side = new Ship.Thruster(new Vec3(1, 0, 0), new Vec3(0, 0, 1), 1000, 280);
        o.addThruster(side);
        side.setThrottle(1);
        o.step(far, 2);
        check("torque yaws ship", o.angularVelocity().y() < -0.01, o.angularVelocity());
        side.setThrottle(0);
        Vec3 before = o.angularMomentum();
        o.step(far, 30);
        check("angular momentum conserved", o.angularMomentum().sub(before).length() < 1e-9, o.angularMomentum());

        // Atmosphere drags and heats.
        Ship a = testShip();
        a.position = new Vec3(Body.EARTH.radius + 40_000, 0, 0);
        a.velocity = new Vec3(0, 0, 3000);
        var tel = a.step(Body.EARTH, 1);
        check("drag slows", a.velocity.length() < 3000, a.velocity.length());
        check("heating", tel.heatFlux() > 0 && tel.dynamicPressure() > 0, tel);
    }

    static void habitat() {
        GasVolume vac = GasVolume.outdoors("vacuum", 0, 3, 0, 0, 0);
        GasVolume a = GasVolume.room("a", 50).fill(101_325, 0.21, 0.79, 0);
        GasVolume b = GasVolume.room("b", 150);
        double n = a.totalMoles();
        for (int i = 0; i < 200; i++) GasVolume.flow(a, b, 1, 0.05);
        near("moles conserved", a.totalMoles() + b.totalMoles(), n, 1e-9);
        near("pressure equalised", a.pressure(), b.pressure(), 0.001);
        GasVolume.flow(a, vac, 1, 1000);
        check("vented", a.pressure() < 1 && !a.breathable(), a.pressure());

        GasVolume hab = GasVolume.room("hab", 200).fill(101_325, 0.21, 0.79, 0);
        GasVolume chamber = GasVolume.room("lock", 8).fill(101_325, 0.21, 0.79, 0);
        double total = hab.totalMoles() + chamber.totalMoles();
        Airlock lock = new Airlock(hab, chamber, vac);
        check("outer locked", !lock.openOuter(), lock.state());
        check("cycle out", lock.cycleOut() && !lock.openInner(), lock.state());
        for (int i = 0; i < 2000; i++) lock.tick(0.05);
        check("reached vacuum", lock.state() == Airlock.State.VACUUM, lock.state());
        check("gas recovered", hab.totalMoles() > total * 0.99, hab.totalMoles() / total);
        check("outer opens, inner stays locked", lock.openOuter() && !lock.openInner(), lock.state());
        check("no cycle with outer open", !lock.cycleIn(), lock.state());
        lock.closeOuter();
        check("cycle in", lock.cycleIn(), lock.state());
        for (int i = 0; i < 2000; i++) lock.tick(0.05);
        check("repressurised", lock.state() == Airlock.State.PRESSURIZED && lock.openInner(), chamber.pressure());

        // 3x3x3 interior inside a shell from -1..3
        Set<String> solid = new HashSet<>();
        for (int x = -1; x <= 3; x++) for (int y = -1; y <= 3; y++) for (int z = -1; z <= 3; z++)
            if (x < 0 || y < 0 || z < 0 || x > 2 || y > 2 || z > 2) solid.add(x + "," + y + "," + z);
        RoomScanner.Grid g = new RoomScanner.Grid() {
            public boolean seals(int x, int y, int z, RoomScanner.Face f) { return solid.contains(x + "," + y + "," + z); }
            public boolean exists(int x, int y, int z) { return true; }
        };
        var res = RoomScanner.scan(g, 1, 1, 1, 1000);
        check("sealed cube", res.sealed() && res.volume() == 27, res);
        solid.remove("3,1,1");
        check("breach detected", !RoomScanner.scan(g, 1, 1, 1, 1000).sealed(), "sealed");
    }

    static void survivalAndPower() {
        Radiation r = new Radiation();
        r.expose(Radiation.Environment.MOON_SURFACE, 0, 1, 86400, 1);
        near("lunar daily dose", r.lifetimeSv(), 1.368e-3, 0.001);
        Radiation s = new Radiation();
        s.expose(Radiation.Environment.MOON_SURFACE, 60, 1, 86400, 1);
        near("shielding quarters dose", s.lifetimeSv(), r.lifetimeSv() / 4, 1e-9);
        r.expose(Radiation.Environment.DEEP_SPACE, 0, 1000, 36_000, 1);
        check("storm sickness", r.condition() != Radiation.Condition.HEALTHY, r.acuteSv());

        SpaceSuit suit = new SpaceSuit(SpaceSuit.Type.EVA);
        near("suit endurance", suit.oxygenSecondsLeft(), 5 * 3600, 1e-9);
        check("EVA suit fails on Venus", !suit.protects(9.2e6, 737), "protected");
        check("hardsuit survives Venus", new SpaceSuit(SpaceSuit.Type.VENUS_HARDSUIT).protects(9.2e6, 737), "no");

        PowerGrid grid = new PowerGrid(10_000, 1000);
        var life = new PowerGrid.Load("life support", 500, 0);
        var lab = new PowerGrid.Load("lab", 800, 5);
        grid.add(lab); grid.add(life);
        grid.tick(600, 1);
        check("sheds lab first", life.powered() && !lab.powered(), "");
        PowerGrid charged = new PowerGrid(10_000, 1000);
        charged.add(life);
        for (int i = 0; i < 1000; i++) charged.tick(600, 1);
        check("battery full", charged.stored() == 10_000, charged.stored());
        charged.add(lab);
        charged.tick(600, 1);
        check("battery covers peak", lab.powered() && charged.stored() == 9_300, charged.stored());
        int switches = 0; boolean last = lab.powered();
        for (int i = 0; i < 200; i++) {
            charged.tick(600, 0.05);
            if (lab.powered() != last) { switches++; last = lab.powered(); }
        }
        check("no load chatter", switches <= 1, switches);
        near("Mars solar", PowerGrid.solarWatts(1, 1, 1.524, 1, 1), 586, 0.01);
    }
}

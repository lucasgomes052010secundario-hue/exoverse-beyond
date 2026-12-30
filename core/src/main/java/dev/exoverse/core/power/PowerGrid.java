package dev.exoverse.core.power;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Priority-based load shedding with battery storage. Units: watts and joules. */
public final class PowerGrid {
    public static final class Load {
        public final String name; public final double watts; public final int priority;
        private boolean powered;
        public Load(String name, double watts, int priority) { this.name = name; this.watts = watts; this.priority = priority; }
        public boolean powered() { return powered; }
    }
    private final List<Load> loads = new ArrayList<>();
    public final double capacity, maxDischarge;
    private double stored;

    public PowerGrid(double capacityJoules, double maxDischargeWatts) {
        capacity = capacityJoules; maxDischarge = maxDischargeWatts;
    }
    /** Lower priority numbers are served first. */
    public void add(Load l) { loads.add(l); loads.sort(Comparator.comparingInt(x -> x.priority)); }
    public double stored() { return stored; }

    /** A shed load restarts only once the battery could carry its shortfall this long. */
    public static final double RESTART_RESERVE_SECONDS = 10;

    public void tick(double generationWatts, double dt) {
        double available = generationWatts + Math.min(maxDischarge, stored / dt);
        double used = 0;
        for (Load l : loads) {
            double wanted = used + l.watts;
            double reserve = Math.min(capacity,
                    Math.max(0, wanted - generationWatts) * RESTART_RESERVE_SECONDS);
            l.powered = wanted <= available + 1e-9 && (l.powered || stored >= reserve);
            if (l.powered) used = wanted;
        }
        stored = Math.max(0, Math.min(capacity, stored + (generationWatts - used) * dt));
    }

    /** Solar output falls with the square of distance; transmission is 0..1 (dust storms lower it). */
    public static double solarWatts(double areaM2, double efficiency, double distanceAu,
                                    double incidenceCos, double transmission) {
        return 1361 / (distanceAu * distanceAu) * areaM2 * efficiency * Math.max(0, incidenceCos) * transmission;
    }
}

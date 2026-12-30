package dev.exoverse.core.habitat;

/** Ideal-gas mixture in a room, or an infinite reservoir (outdoors / vacuum). */
public final class GasVolume {
    public static final double R = 8.314462618;
    public enum Gas { O2, N2, CO2 }

    public final String name;
    public final double volume;       // m^3
    public final boolean reservoir;
    public double temperature = 293;  // K
    final double[] moles = new double[Gas.values().length];

    private GasVolume(String name, double volume, boolean reservoir) {
        if (volume <= 0) throw new IllegalArgumentException("volume must be positive");
        this.name = name; this.volume = volume; this.reservoir = reservoir;
    }
    public static GasVolume room(String name, double volume) { return new GasVolume(name, volume, false); }
    public static GasVolume outdoors(String name, double pressure, double temperature,
                                     double o2, double n2, double co2) {
        GasVolume g = new GasVolume(name, 1e12, true);
        g.temperature = temperature;
        double n = pressure * g.volume / (R * temperature);
        g.moles[0] = n * o2; g.moles[1] = n * n2; g.moles[2] = n * co2;
        return g;
    }
    public GasVolume fill(double pressure, double o2, double n2, double co2) {
        double n = pressure * volume / (R * temperature);
        moles[0] = n * o2; moles[1] = n * n2; moles[2] = n * co2;
        return this;
    }
    public double totalMoles() { return moles[0] + moles[1] + moles[2]; }
    public double moles(Gas g) { return moles[g.ordinal()]; }
    public double pressure() { return totalMoles() * R * temperature / volume; }
    public double partialPressure(Gas g) { return moles(g) * R * temperature / volume; }
    public void add(Gas g, double n) {
        if (!reservoir) moles[g.ordinal()] = Math.max(0, moles[g.ordinal()] + n);
    }
    /** Removes up to n moles and returns the amount actually removed. */
    public double remove(Gas g, double n) {
        double taken = Math.min(n, moles[g.ordinal()]);
        if (!reservoir) moles[g.ordinal()] -= taken;
        return taken;
    }
    /** Moves up to n moles of this mixture, preserving composition. */
    double transferTo(GasVolume dest, double n) {
        double total = totalMoles();
        if (total <= 0 || n <= 0) return 0;
        n = Math.min(n, total);
        double mixedT = dest.reservoir ? dest.temperature
                : (dest.totalMoles() * dest.temperature + n * temperature) / (dest.totalMoles() + n);
        for (int i = 0; i < moles.length; i++) {
            double part = n * moles[i] / total;
            if (!reservoir) moles[i] -= part;
            if (!dest.reservoir) dest.moles[i] += part;
        }
        dest.temperature = mixedT;
        return n;
    }

    /** Breathable: ppO2 16-50 kPa, ppCO2 under 2 kPa, total over 30 kPa, 273-323 K. */
    public boolean breathable() {
        double o2 = partialPressure(Gas.O2);
        return o2 >= 16_000 && o2 <= 50_000 && partialPressure(Gas.CO2) < 2_000
                && pressure() > 30_000 && temperature > 273 && temperature < 323;
    }

    /**
     * Flow through an opening. Exponential relaxation toward equal pressure, so it is stable for
     * any timestep and never overshoots.
     */
    public static void flow(GasVolume a, GasVolume b, double area, double dt) {
        if (a.reservoir && b.reservoir || area <= 0) return;
        GasVolume hi = a.pressure() >= b.pressure() ? a : b, lo = hi == a ? b : a;
        double invHi = hi.reservoir ? 0 : 1 / hi.volume, invLo = lo.reservoir ? 0 : 1 / lo.volume;
        double fraction = 1 - Math.exp(-150 * area * (invHi + invLo) * dt);
        double dp = hi.pressure() - lo.pressure();
        double toEqual = dp / (R * (hi.temperature * invHi + lo.temperature * invLo));
        hi.transferTo(lo, toEqual * fraction);
    }
}

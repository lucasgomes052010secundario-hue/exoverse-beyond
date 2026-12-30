package dev.exoverse.core.survival;

/** Suit consumables and environmental limits. */
public final class SpaceSuit {
    public enum Type {
        EVA(5, 120, 393, 110_000, 5), REINFORCED(5, 100, 420, 200_000, 20), VENUS_HARDSUIT(100, 200, 750, 10_000_000, 20);
        public final double shielding, minTemperature, maxTemperature, maxPressure, o2CapacityHours;
        Type(double shielding, double minT, double maxT, double maxP, double hours) {
            this.shielding = shielding; minTemperature = minT; maxTemperature = maxT;
            maxPressure = maxP; o2CapacityHours = hours;
        }
    }
    public static final double O2_KG_PER_HOUR = 0.035; // ~0.84 kg per person per day

    public final Type type;
    private double oxygenKg;
    private double integrity = 1;

    public SpaceSuit(Type type) {
        this.type = type;
        oxygenKg = type.o2CapacityHours * O2_KG_PER_HOUR;
    }
    public void damage(double amount) { integrity = Math.max(0, integrity - amount); }
    public double integrity() { return integrity; }
    public double oxygenFraction() { return oxygenKg / (type.o2CapacityHours * O2_KG_PER_HOUR); }
    /** A damaged suit leaks: at zero integrity it loses gas ten times faster than breathing. */
    public double oxygenSecondsLeft() { return oxygenKg / drainPerSecond(); }
    private double drainPerSecond() { return O2_KG_PER_HOUR / 3600 * (1 + 10 * (1 - integrity)); }
    public void tick(double seconds) { oxygenKg = Math.max(0, oxygenKg - drainPerSecond() * seconds); }
    public boolean protects(double pressure, double temperature) {
        return integrity > 0 && oxygenKg > 0 && pressure <= type.maxPressure
                && temperature >= type.minTemperature && temperature <= type.maxTemperature;
    }
}

package dev.exoverse.core.survival;

/** Dose tracking. Rates are approximate measured values in microsievert per hour. */
public final class Radiation {
    public enum Environment {
        EARTH_SURFACE(0.3), LOW_EARTH_ORBIT(25), MARS_SURFACE(28), MOON_SURFACE(57), DEEP_SPACE(75);
        public final double microSvPerHour;
        Environment(double r) { microSvPerHour = r; }
    }
    public enum Condition { HEALTHY, MILD_SICKNESS, SEVERE_SICKNESS, LETHAL }

    private double lifetimeSv, acuteSv;

    /**
     * @param shielding areal density in g/cm^2; each 30 g/cm^2 halves the dose (simplified)
     * @param stormFactor 1 = quiet Sun
     * @param timeScale gameplay multiplier on exposure time
     */
    public void expose(Environment env, double shielding, double stormFactor, double seconds, double timeScale) {
        double sv = env.microSvPerHour * 1e-6 * stormFactor * Math.pow(0.5, shielding / 30)
                * seconds * timeScale / 3600;
        lifetimeSv += sv;
        acuteSv += sv;
    }
    /** The body repairs acute damage; lifetime dose never decreases. */
    public void recover(double seconds, double halfLifeSeconds) {
        acuteSv *= Math.pow(0.5, seconds / halfLifeSeconds);
    }
    public double lifetimeSv() { return lifetimeSv; }
    public double acuteSv() { return acuteSv; }
    public Condition condition() {
        if (acuteSv >= 6) return Condition.LETHAL;
        if (acuteSv >= 2) return Condition.SEVERE_SICKNESS;
        if (acuteSv >= 0.7) return Condition.MILD_SICKNESS;
        return Condition.HEALTHY;
    }
}

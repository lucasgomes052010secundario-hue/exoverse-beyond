package dev.exoverse.core.astro;

import dev.exoverse.core.math.Vec3;

/** Two-body mechanics. */
public final class Orbits {
    private Orbits() {}

    public record State(Vec3 position, Vec3 velocity) {}

    public static double circularVelocity(Body b, double altitude) { return Math.sqrt(b.mu / (b.radius + altitude)); }
    public static double escapeVelocity(Body b, double altitude) { return Math.sqrt(2 * b.mu / (b.radius + altitude)); }
    public static double period(double mu, double semiMajorAxis) {
        return 2 * Math.PI * Math.sqrt(semiMajorAxis * semiMajorAxis * semiMajorAxis / mu);
    }
    public static double eccentricity(double mu, State s) {
        Vec3 r = s.position(), v = s.velocity();
        return r.scale(v.dot(v) - mu / r.length()).sub(v.scale(r.dot(v))).scale(1 / mu).length();
    }
    /** Negative for hyperbolic trajectories. */
    public static double semiMajorAxis(double mu, State s) {
        double v = s.velocity().length();
        return 1 / (2 / s.position().length() - v * v / mu);
    }
    public static double periapsis(double mu, State s) {
        double h = s.position().cross(s.velocity()).length();
        return h * h / mu / (1 + eccentricity(mu, s));
    }

    /** Impulsive delta-v of a Hohmann transfer between circular coplanar orbits. */
    public record Transfer(double departureDv, double arrivalDv, double seconds) {
        public double totalDv() { return departureDv + arrivalDv; }
    }
    public static Transfer hohmann(double mu, double r1, double r2) {
        double a = (r1 + r2) / 2;
        double dv1 = Math.abs(Math.sqrt(mu * (2 / r1 - 1 / a)) - Math.sqrt(mu / r1));
        double dv2 = Math.abs(Math.sqrt(mu / r2) - Math.sqrt(mu * (2 / r2 - 1 / a)));
        return new Transfer(dv1, dv2, period(mu, a) / 2);
    }

    /**
     * Analytic propagation with universal variables (elliptic, parabolic and hyperbolic).
     * Time warp therefore costs the same as one tick and does not drift.
     */
    public static State propagate(double mu, State s, double dt) {
        Vec3 r0 = s.position(), v0 = s.velocity();
        double r0n = r0.length(), sqrtMu = Math.sqrt(mu);
        double vr = r0.dot(v0) / r0n;
        double alpha = 2 / r0n - v0.dot(v0) / mu;
        if (alpha > 0) dt = Math.IEEEremainder(dt, period(mu, 1 / alpha));
        if (dt == 0) return s;

        // Time is strictly increasing in chi, so bracket the root and use safeguarded Newton.
        double sign = Math.signum(dt), lo = 0, hi = sign;
        while (sign * (timeOf(hi, r0n, vr, alpha, sqrtMu) - dt) < 0) { lo = hi; hi *= 2; }
        double a = Math.min(lo, hi), b = Math.max(lo, hi), chi = (a + b) / 2;
        for (int i = 0; i < 200; i++) {
            double f = timeOf(chi, r0n, vr, alpha, sqrtMu) - dt;
            if (f > 0) b = chi; else a = chi;
            double z = alpha * chi * chi;
            double slope = (r0n * vr / sqrtMu * chi * (1 - z * stumpffS(z))
                    + (1 - alpha * r0n) * chi * chi * stumpffC(z) + r0n) / sqrtMu;
            double next = chi - f / slope;
            if (!(next > a && next < b)) next = (a + b) / 2;
            if (Math.abs(next - chi) <= 1e-13 * Math.max(1, Math.abs(chi))) { chi = next; break; }
            chi = next;
        }
        double z = alpha * chi * chi, c = stumpffC(z), sf = stumpffS(z);
        double f = 1 - chi * chi / r0n * c;
        double g = dt - chi * chi * chi / sqrtMu * sf;
        Vec3 r = r0.scale(f).add(v0.scale(g));
        double rn = r.length();
        double fd = sqrtMu / (rn * r0n) * chi * (z * sf - 1);
        double gd = 1 - chi * chi / rn * c;
        return new State(r, r0.scale(fd).add(v0.scale(gd)));
    }

    private static double timeOf(double chi, double r0, double vr, double alpha, double sqrtMu) {
        double z = alpha * chi * chi;
        double t = (r0 * vr / sqrtMu * chi * chi * stumpffC(z)
                + (1 - alpha * r0) * chi * chi * chi * stumpffS(z) + r0 * chi) / sqrtMu;
        return Double.isNaN(t) ? Math.signum(chi) * Double.POSITIVE_INFINITY : t;
    }
    static double stumpffC(double z) {
        if (z > 1e-6) return (1 - Math.cos(Math.sqrt(z))) / z;
        if (z < -1e-6) return (Math.cosh(Math.sqrt(-z)) - 1) / -z;
        return 0.5 - z / 24;
    }
    static double stumpffS(double z) {
        if (z > 1e-6) { double s = Math.sqrt(z); return (s - Math.sin(s)) / (s * s * s); }
        if (z < -1e-6) { double s = Math.sqrt(-z); return (Math.sinh(s) - s) / (s * s * s); }
        return 1.0 / 6 - z / 120;
    }
}

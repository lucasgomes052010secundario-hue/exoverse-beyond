package dev.exoverse.core.astro;

/**
 * Celestial body data (rounded NASA fact sheet values).
 * mu in m^3/s^2, radius in m, pressure in Pa, temperature in K (mean surface, or at 1 bar for giants),
 * scaleHeight in m, orbitRadius = semi-major axis around parent in m, rotation in s (negative = retrograde).
 */
public enum Body {
    SUN    ("Sun",     1.32712e20, 6.957e8,  0,     5772, 0,     null,        0,          2.19e6,   false),
    MERCURY("Mercury", 2.2032e13,  2.4397e6, 0,     440,  0,     SUN,         5.791e10,   5.067e6,  true),
    VENUS  ("Venus",   3.24859e14, 6.0518e6, 9.2e6, 737,  15900, SUN,         1.0821e11,  -2.0997e7, true),
    EARTH  ("Earth",   3.986004e14, 6.371e6, 101325, 288, 8500,  SUN,         1.496e11,   86164,    true),
    MOON   ("Moon",    4.9049e12,  1.7374e6, 0,     250,  0,     EARTH,       3.844e8,    2.3606e6, true),
    MARS   ("Mars",    4.2828e13,  3.3895e6, 610,   210,  11100, SUN,         2.2794e11,  88643,    true),
    JUPITER("Jupiter", 1.26687e17, 6.9911e7, 1.0e5, 165,  27000, SUN,         7.786e11,   35730,    false),
    SATURN ("Saturn",  3.7931e16,  5.8232e7, 1.0e5, 134,  59500, SUN,         1.4335e12,  38362,    false),
    URANUS ("Uranus",  5.7940e15,  2.5362e7, 1.0e5, 76,   27700, SUN,         2.8725e12,  -62064,   false),
    NEPTUNE("Neptune", 6.8365e15,  2.4622e7, 1.0e5, 72,   19700, SUN,         4.4951e12,  57996,    false);

    public final String displayName;
    public final double mu, radius, surfacePressure, surfaceTemperature, scaleHeight;
    public final Body parent;
    public final double orbitRadius, rotationPeriod;
    public final boolean hasSolidSurface;

    Body(String name, double mu, double radius, double pressure, double temperature, double scaleHeight,
         Body parent, double orbitRadius, double rotationPeriod, boolean solid) {
        this.displayName = name; this.mu = mu; this.radius = radius; this.surfacePressure = pressure;
        this.surfaceTemperature = temperature; this.scaleHeight = scaleHeight; this.parent = parent;
        this.orbitRadius = orbitRadius; this.rotationPeriod = rotationPeriod; this.hasSolidSurface = solid;
    }

    public double surfaceGravity() { return mu / (radius * radius); }
    /** Isothermal exponential atmosphere: a deliberate simplification. */
    public double pressureAt(double altitude) {
        return surfacePressure == 0 ? 0 : surfacePressure * Math.exp(-altitude / scaleHeight);
    }
    public double densityAt(double altitude) {
        double molarMass = switch (this) {
            case VENUS, MARS -> 0.04401;
            case EARTH -> 0.02897;
            case JUPITER, SATURN -> 0.0023;
            case URANUS, NEPTUNE -> 0.0027;
            default -> 0.029;
        };
        return pressureAt(altitude) * molarMass / (8.314462618 * surfaceTemperature);
    }
    public double sphereOfInfluence() {
        return parent == null ? Double.POSITIVE_INFINITY : orbitRadius * Math.pow(mu / parent.mu, 0.4);
    }
}

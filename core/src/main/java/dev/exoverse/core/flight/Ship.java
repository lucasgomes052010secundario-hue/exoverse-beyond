package dev.exoverse.core.flight;

import dev.exoverse.core.astro.Body;
import dev.exoverse.core.math.Quat;
import dev.exoverse.core.math.Vec3;
import java.util.ArrayList;
import java.util.List;

/**
 * Six degree-of-freedom rigid body built from block masses, tanks and thrusters.
 * World frame is body-centred inertial. The position is the centre of mass.
 */
public final class Ship {
    public static final double G0 = 9.80665;

    public record Part(Vec3 offset, double mass) {}
    public static final class Tank {
        final Vec3 offset; double fuel;
        public Tank(Vec3 offset, double fuel) { this.offset = offset; this.fuel = fuel; }
        public double fuel() { return fuel; }
    }
    /** direction is the direction of FORCE on the ship, in body coordinates. */
    public static final class Thruster {
        final Vec3 offset, direction; final double maxThrust, isp;
        private double throttle;
        public Thruster(Vec3 offset, Vec3 direction, double maxThrust, double isp) {
            this.offset = offset; this.direction = direction.normalized();
            this.maxThrust = maxThrust; this.isp = isp;
        }
        public void setThrottle(double t) { throttle = Math.max(0, Math.min(1, t)); }
    }

    private final List<Part> parts = new ArrayList<>();
    private final List<Tank> tanks = new ArrayList<>();
    private final List<Thruster> thrusters = new ArrayList<>();

    public Vec3 position = Vec3.ZERO;
    public Vec3 velocity = Vec3.ZERO;
    public Quat orientation = Quat.IDENTITY;
    private Vec3 angularMomentum = Vec3.ZERO; // world frame
    public double dragArea = 10, dragCoefficient = 1.0, noseRadius = 2;

    public void addPart(Part p) { parts.add(p); }
    public void addTank(Tank t) { tanks.add(t); }
    public void addThruster(Thruster t) { thrusters.add(t); }

    public double mass() {
        double m = 0;
        for (Part p : parts) m += p.mass();
        for (Tank t : tanks) m += t.fuel;
        return m;
    }
    public double fuel() { return tanks.stream().mapToDouble(t -> t.fuel).sum(); }

    /** Centre of mass relative to the construction origin, in body coordinates. */
    public Vec3 centerOfMass() {
        Vec3 sum = Vec3.ZERO;
        for (Part p : parts) sum = sum.add(p.offset().scale(p.mass()));
        for (Tank t : tanks) sum = sum.add(t.offset.scale(t.fuel));
        return sum.scale(1 / mass());
    }

    /** Inertia tensor about the centre of mass; each mass is treated as a uniform 1 m cube. */
    public double[][] inertia() {
        Vec3 com = centerOfMass();
        double[][] i = new double[3][3];
        for (Part p : parts) accumulate(i, p.offset().sub(com), p.mass());
        for (Tank t : tanks) accumulate(i, t.offset.sub(com), t.fuel);
        return i;
    }
    private static void accumulate(double[][] i, Vec3 r, double m) {
        double[] c = {r.x(), r.y(), r.z()};
        double r2 = r.dot(r);
        for (int a = 0; a < 3; a++)
            for (int b = 0; b < 3; b++)
                i[a][b] += m * ((a == b ? r2 + 1.0 / 6 : 0) - c[a] * c[b]);
    }

    /** Angular velocity in body coordinates. */
    public Vec3 angularVelocity() {
        return solve(inertia(), orientation.conjugate().rotate(angularMomentum));
    }
    public Vec3 angularMomentum() { return angularMomentum; }

    static Vec3 solve(double[][] m, Vec3 v) {
        Vec3 c0 = new Vec3(m[0][0], m[1][0], m[2][0]);
        Vec3 c1 = new Vec3(m[0][1], m[1][1], m[2][1]);
        Vec3 c2 = new Vec3(m[0][2], m[1][2], m[2][2]);
        double det = c0.dot(c1.cross(c2));
        return new Vec3(v.dot(c1.cross(c2)), c0.dot(v.cross(c2)), c0.dot(c1.cross(v))).scale(1 / det);
    }

    public record Telemetry(double altitude, double speed, double verticalSpeed, double acceleration,
                            double thrustToWeight, double dynamicPressure, double heatFlux) {}

    /** Advances the ship. Large steps are subdivided for stability. */
    public Telemetry step(Body body, double dt) {
        if (parts.isEmpty()) throw new IllegalStateException("ship has no structure");
        int n = Math.max(1, (int) Math.ceil(dt / 0.02));
        double h = dt / n;
        Vec3 proper = Vec3.ZERO;
        for (int k = 0; k < n; k++) {
            double mass = mass();
            Vec3 com = centerOfMass();
            Vec3 force = Vec3.ZERO, torque = Vec3.ZERO;
            double burned = 0;
            double available = fuel();
            for (Thruster t : thrusters) {
                if (t.throttle == 0 || available <= 0) continue;
                double thrust = t.maxThrust * t.throttle;
                double need = thrust / (t.isp * G0) * h;
                double used = Math.min(need, available);
                available -= used; burned += used;
                Vec3 f = t.direction.scale(thrust * used / need);
                force = force.add(f);
                torque = torque.add(t.offset.sub(com).cross(f));
            }
            double total = fuel();
            if (burned > 0) for (Tank t : tanks) t.fuel = Math.max(0, t.fuel - burned * t.fuel / total);

            Vec3 worldForce = orientation.rotate(force);
            double alt = position.length() - body.radius;
            double v = velocity.length();
            double drag = 0.5 * body.densityAt(Math.max(0, alt)) * v * v * dragCoefficient * dragArea;
            // Never let drag reverse the velocity within one substep.
            drag = Math.min(drag, mass * v / h);
            worldForce = worldForce.sub(velocity.normalized().scale(drag));
            proper = worldForce.scale(1 / mass);

            // Velocity Verlet for gravity plus current non-gravitational acceleration.
            Vec3 a0 = gravity(body, position).add(proper);
            position = position.add(velocity.scale(h)).add(a0.scale(h * h / 2));
            Vec3 a1 = gravity(body, position).add(proper);
            velocity = velocity.add(a0.add(a1).scale(h / 2));

            angularMomentum = angularMomentum.add(orientation.rotate(torque).scale(h));
            Vec3 w = angularVelocity();
            double wn = w.length();
            if (wn > 1e-12) orientation = orientation.mul(Quat.axisAngle(w, wn * h)).normalized();
        }
        double r = position.length(), alt = r - body.radius, v = velocity.length();
        double rho = body.densityAt(Math.max(0, alt));
        double maxThrust = thrusters.stream().mapToDouble(t -> t.maxThrust * t.throttle).sum();
        return new Telemetry(alt, v, velocity.dot(position.normalized()), proper.length(),
                maxThrust / (mass() * body.mu / (r * r)), 0.5 * rho * v * v,
                1.7415e-4 * Math.sqrt(rho / noseRadius) * v * v * v); // Sutton-Graves, W/m^2
    }

    private static Vec3 gravity(Body body, Vec3 p) {
        double r = p.length();
        return p.scale(-body.mu / (r * r * r));
    }
}

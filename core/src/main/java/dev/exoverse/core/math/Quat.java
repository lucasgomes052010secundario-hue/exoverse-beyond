package dev.exoverse.core.math;

/** Unit quaternion mapping body coordinates to world coordinates. */
public record Quat(double w, double x, double y, double z) {
    public static final Quat IDENTITY = new Quat(1, 0, 0, 0);

    public static Quat axisAngle(Vec3 axis, double radians) {
        Vec3 a = axis.normalized();
        double s = Math.sin(radians / 2);
        return new Quat(Math.cos(radians / 2), a.x() * s, a.y() * s, a.z() * s);
    }
    public Quat mul(Quat o) {
        return new Quat(
            w * o.w - x * o.x - y * o.y - z * o.z,
            w * o.x + x * o.w + y * o.z - z * o.y,
            w * o.y - x * o.z + y * o.w + z * o.x,
            w * o.z + x * o.y - y * o.x + z * o.w);
    }
    public Quat conjugate() { return new Quat(w, -x, -y, -z); }
    public Quat normalized() {
        double n = Math.sqrt(w * w + x * x + y * y + z * z);
        return new Quat(w / n, x / n, y / n, z / n);
    }
    public Vec3 rotate(Vec3 v) {
        Vec3 q = new Vec3(x, y, z);
        Vec3 t = q.cross(v).scale(2);
        return v.add(t.scale(w)).add(q.cross(t));
    }
}

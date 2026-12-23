package com.msp.math.quaternion;

/**
 * Immutable unit quaternion for 3D vector rotation, composition, and SLERP interpolation.
 */
public record Quaternion(double w, double x, double y, double z) {

    public static Quaternion identity() {
        return new Quaternion(1.0, 0.0, 0.0, 0.0);
    }

    public static Quaternion fromAxisAngle(double ax, double ay, double az, double angleRad) {
        double len = Math.sqrt(ax * ax + ay * ay + az * az);
        if (len == 0.0) {
            throw new IllegalArgumentException("Rotation axis must be non-zero");
        }
        double half = 0.5 * angleRad;
        double s = Math.sin(half) / len;
        return new Quaternion(Math.cos(half), ax * s, ay * s, az * s);
    }

    public double norm() {
        return Math.sqrt(w * w + x * x + y * y + z * z);
    }

    public Quaternion normalize() {
        double n = norm();
        if (n == 0.0) {
            throw new ArithmeticException("Cannot normalize zero quaternion");
        }
        return new Quaternion(w / n, x / n, y / n, z / n);
    }

    public Quaternion conjugate() {
        return new Quaternion(w, -x, -y, -z);
    }

    public Quaternion multiply(Quaternion q) {
        return new Quaternion(
                w * q.w - x * q.x - y * q.y - z * q.z,
                w * q.x + x * q.w + y * q.z - z * q.y,
                w * q.y - x * q.z + y * q.w + z * q.x,
                w * q.z + x * q.y - y * q.x + z * q.w
        );
    }

    public double[] rotateVector(double vx, double vy, double vz) {
        Quaternion unit = normalize();
        Quaternion v = new Quaternion(0.0, vx, vy, vz);
        Quaternion res = unit.multiply(v).multiply(unit.conjugate());
        return new double[]{res.x, res.y, res.z};
    }

    public static Quaternion slerp(Quaternion a, Quaternion b, double t) {
        Quaternion qa = a.normalize();
        Quaternion qb = b.normalize();
        double dot = qa.w * qb.w + qa.x * qb.x + qa.y * qb.y + qa.z * qb.z;
        if (dot < 0.0) {
            qb = new Quaternion(-qb.w, -qb.x, -qb.y, -qb.z);
            dot = -dot;
        }
        if (dot > 0.9995) {
            return new Quaternion(
                    qa.w + t * (qb.w - qa.w),
                    qa.x + t * (qb.x - qa.x),
                    qa.y + t * (qb.y - qa.y),
                    qa.z + t * (qb.z - qa.z)
            ).normalize();
        }
        double theta0 = Math.acos(Math.min(1.0, dot));
        double sinTheta0 = Math.sin(theta0);
        double w0 = Math.sin((1.0 - t) * theta0) / sinTheta0;
        double w1 = Math.sin(t * theta0) / sinTheta0;
        return new Quaternion(
                w0 * qa.w + w1 * qb.w,
                w0 * qa.x + w1 * qb.x,
                w0 * qa.y + w1 * qb.y,
                w0 * qa.z + w1 * qb.z
        ).normalize();
    }
}

package com.drwu.rotp_drwu.client;

import java.util.Random;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.vector.Vector3d;

/**
 * A horde of independently simulated gravel pieces.
 *
 * Each piece is a point mass pulled by a spring toward its "slot" (a point of the body shape that moves with the
 * anchor entity), plus drag, wind, a loose-grit sag, random kicks and a ground plane. How tightly the swarm holds
 * its shape ("coherence") depends on how fast the anchor moves: standing still it hovers as a shimmering humanoid,
 * moving fast it smears into a trailing stream.
 *
 * Modes: NORMAL (hold shape) - INFILTRATE (pieces stream into a target's head) - REFORM (snap tight, then the
 * real body reappears) - DISPERSE (fly apart and fade).
 */
public class DustSwarm {
    public static final int BODY = 0;      // humanoid cloud around a player
    public static final int INFESTED = 1;  // gravel fused through a possessed mob

    public static final int NORMAL = 0, INFILTRATE = 1, REFORM = 2, DISPERSE = 3;
    private static final int REFORM_TICKS = 12, DISPERSE_TICKS = 18;

    public final int kind;
    public final int anchorId;
    public final int n;
    public int mode = NORMAL;
    public int timer;
    public int targetId = -1;

    public final double[] x, y, z, px, py, pz, vx, vy, vz;
    public final float[] size, rotX, rotY, spinX, spinY, shade, lx, ly, lz;
    public final boolean[] beige;

    private final Random rand = new Random();
    private int infiltrateTicks;
    private long age;
    private double anchorSpeed;
    private double squash = 1.0; // 1 = full humanoid, 0.4 = tight ball (sneaking, squeezing through a gap)

    public DustSwarm(int kind, Entity anchor) {
        this.kind = kind;
        this.anchorId = anchor.getId();
        this.n = kind == BODY ? 240 : 140;
        x = new double[n]; y = new double[n]; z = new double[n];
        px = new double[n]; py = new double[n]; pz = new double[n];
        vx = new double[n]; vy = new double[n]; vz = new double[n];
        size = new float[n]; rotX = new float[n]; rotY = new float[n];
        spinX = new float[n]; spinY = new float[n]; shade = new float[n];
        lx = new float[n]; ly = new float[n]; lz = new float[n];
        beige = new boolean[n];

        double w = anchor.getBbWidth(), h = anchor.getBbHeight();
        double yaw = Math.toRadians(yawOf(anchor));
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        for (int i = 0; i < n; i++) {
            buildSlot(i, w, h);
            size[i] = 0.03F + rand.nextFloat() * 0.04F;
            rotX[i] = rand.nextFloat() * 360F;
            rotY[i] = rand.nextFloat() * 360F;
            spinX[i] = (rand.nextFloat() - 0.5F) * 12F;
            spinY[i] = (rand.nextFloat() - 0.5F) * 12F;
            shade[i] = 0.55F + rand.nextFloat() * 0.45F;
            beige[i] = rand.nextFloat() < 0.65F;

            // start at the slot and burst outward (the body breaking apart)
            double sx = anchor.getX() + lx[i] * cos - lz[i] * sin;
            double sy = anchor.getY() + ly[i];
            double sz = anchor.getZ() + lx[i] * sin + lz[i] * cos;
            x[i] = px[i] = sx; y[i] = py[i] = sy; z[i] = pz[i] = sz;
            double dx = sx - anchor.getX(), dy = sy - (anchor.getY() + h * 0.5), dz = sz - anchor.getZ();
            double len = Math.max(0.2, Math.sqrt(dx * dx + dy * dy + dz * dz));
            double burst = 0.08 + rand.nextDouble() * 0.2;
            vx[i] = dx / len * burst; vy[i] = dy / len * burst; vz[i] = dz / len * burst;
        }
    }

    private void buildSlot(int i, double w, double h) {
        float f = (i + 0.5F) / n;
        float r1 = rand.nextFloat(), r2 = rand.nextFloat(), r3 = rand.nextFloat();
        if (kind == BODY) {
            if (f < 0.14F) { lx[i] = (r1 - 0.5F) * 0.5F; ly[i] = 1.40F + r2 * 0.5F; lz[i] = (r3 - 0.5F) * 0.5F; }                 // head
            else if (f < 0.46F) { lx[i] = (r1 - 0.5F) * 0.5F; ly[i] = 0.70F + r2 * 0.7F; lz[i] = (r3 - 0.5F) * 0.25F; }          // torso
            else if (f < 0.60F) { lx[i] = 0.25F + r1 * 0.25F; ly[i] = 0.70F + r2 * 0.7F; lz[i] = (r3 - 0.5F) * 0.25F; }          // arm
            else if (f < 0.74F) { lx[i] = -(0.25F + r1 * 0.25F); ly[i] = 0.70F + r2 * 0.7F; lz[i] = (r3 - 0.5F) * 0.25F; }       // arm
            else if (f < 0.87F) { lx[i] = r1 * 0.25F; ly[i] = r2 * 0.7F; lz[i] = (r3 - 0.5F) * 0.25F; }                          // leg
            else { lx[i] = -r1 * 0.25F; ly[i] = r2 * 0.7F; lz[i] = (r3 - 0.5F) * 0.25F; }                                        // leg
        } else {
            // spread through (and just under the skin of) the mob's hitbox
            float px_ = (r1 - 0.5F) * (float) w, py_ = r2 * (float) h, pz_ = (r3 - 0.5F) * (float) w;
            if (rand.nextFloat() < 0.6F) {
                int axis = rand.nextInt(3);
                float sign = rand.nextBoolean() ? 1F : -1F;
                if (axis == 0) px_ = sign * (float) w * 0.5F;
                else if (axis == 1) py_ = sign > 0 ? (float) h : 0F;
                else pz_ = sign * (float) w * 0.5F;
            }
            lx[i] = px_; ly[i] = py_; lz[i] = pz_;
        }
    }

    private static double yawOf(Entity e) {
        return e instanceof LivingEntity ? ((LivingEntity) e).yBodyRot : e.yRot;
    }

    // ---------------------------------------------------------------- state changes

    public void beginInfiltrate(int target) {
        if (mode != INFILTRATE) {
            mode = INFILTRATE;
            infiltrateTicks = 0;
        }
        targetId = target;
    }

    public void endInfiltrate() {
        if (mode == INFILTRATE) mode = NORMAL;
    }

    public void startReform() {
        mode = REFORM;
        timer = REFORM_TICKS;
    }

    public void startDisperse() {
        mode = DISPERSE;
        timer = DISPERSE_TICKS;
        for (int i = 0; i < n; i++) {
            vx[i] += (rand.nextDouble() - 0.5) * 0.3;
            vy[i] += rand.nextDouble() * 0.2;
            vz[i] += (rand.nextDouble() - 0.5) * 0.3;
        }
    }

    public boolean finished() {
        return (mode == REFORM || mode == DISPERSE) && timer <= 0;
    }

    public float scale() {
        return mode == DISPERSE ? Math.max(0F, timer / (float) DISPERSE_TICKS) : 1F;
    }

    // ---------------------------------------------------------------- physics

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static double lerp(double t, double a, double b) {
        return a + (b - a) * t;
    }

    public void update(Entity anchor, Entity target) {
        age++;
        if (mode == REFORM || mode == DISPERSE) timer--;
        if (mode == INFILTRATE) infiltrateTicks++;

        double dx = anchor.getX() - anchor.xo, dy = anchor.getY() - anchor.yo, dz = anchor.getZ() - anchor.zo;
        double speed = Math.sqrt(dx * dx + dy * dy + dz * dz);
        anchorSpeed = anchorSpeed * 0.75 + speed * 0.25;

        double c = kind == INFESTED ? 0.65 : clamp(0.85 - anchorSpeed * 3.2, 0.2, 0.85);
        double kBase = lerp(c, 0.012, 0.15);
        double drag = lerp(c, 0.94, 0.86);
        if (mode == REFORM) { kBase = 0.30; drag = 0.60; c = 1.0; }
        else if (mode == DISPERSE) { kBase = 0.0; drag = 0.93; }

        double windX = Math.sin(age * 0.011), windZ = Math.cos(age * 0.014);
        double t = age * 0.1;
        double loose = 1.1 - c;

        int streaming = (mode == INFILTRATE && target != null) ? (int) (n * Math.min(1.0, infiltrateTicks / 20.0)) : 0;
        Vector3d head = target != null ? target.getEyePosition(1.0F) : null;

        double squashTarget = (kind == BODY && anchor.isCrouching()) ? 0.4 : 1.0;
        squash += (squashTarget - squash) * 0.2;

        double yaw = Math.toRadians(yawOf(anchor));
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        double ax0 = anchor.getX(), ay0 = anchor.getY(), az0 = anchor.getZ();
        double floor = ay0 - 0.02;

        for (int i = 0; i < n; i++) {
            px[i] = x[i]; py[i] = y[i]; pz[i] = z[i];

            double sx = ax0 + (lx[i] * cos - lz[i] * sin) * squash;
            double sy = ay0 + ly[i] * squash;
            double sz = az0 + (lx[i] * sin + lz[i] * cos) * squash;
            double tx = sx, ty = sy, tz = sz, kk = kBase;

            if (i < streaming && head != null) {
                // a river of gravel flowing from the body into the victim's head
                double p = (age * 0.05 + i * 0.6180339887) % 1.0;
                double e = p * p * (3 - 2 * p);
                double swirl = (1 - e) * 0.35;
                tx = sx + (head.x - sx) * e + Math.sin(t * 2 + i) * swirl;
                ty = sy + (head.y - sy) * e + Math.cos(t * 2.3 + i) * swirl * 0.6;
                tz = sz + (head.z - sz) * e + Math.sin(t * 1.7 + i * 1.3) * swirl;
                kk = 0.22;
            }

            double ph = i * 1.7;
            double ax = (tx - x[i]) * kk + Math.sin(t * 1.1 + ph) * 0.010 * loose + windX * 0.004 * loose;
            double ay = (ty - y[i]) * kk + Math.sin(t * 1.3 + ph * 1.3) * 0.007 * loose - 0.010 * (1 - c);
            double az = (tz - z[i]) * kk + Math.cos(t * 0.9 + ph * 0.8) * 0.010 * loose + windZ * 0.004 * loose;

            if (rand.nextFloat() < 0.012F) { // grit jumping about
                vx[i] += (rand.nextDouble() - 0.5) * 0.08;
                vy[i] += (rand.nextDouble() - 0.3) * 0.06;
                vz[i] += (rand.nextDouble() - 0.5) * 0.08;
            }

            vx[i] = vx[i] * drag + ax;
            vy[i] = vy[i] * drag + ay;
            vz[i] = vz[i] * drag + az;
            x[i] += vx[i]; y[i] += vy[i]; z[i] += vz[i];

            if (y[i] < floor) { // bounce off the ground and skid
                y[i] = floor;
                vy[i] *= -0.25;
                vx[i] *= 0.85;
                vz[i] *= 0.85;
            }
            rotX[i] += spinX[i];
            rotY[i] += spinY[i];
        }
    }
}

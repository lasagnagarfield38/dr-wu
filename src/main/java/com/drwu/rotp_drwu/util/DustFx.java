package com.drwu.rotp_drwu.util;

import net.minecraft.entity.Entity;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.particles.RedstoneParticleData;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.world.server.ServerWorld;

/** One-shot server-side particle/sound effects (the gravel swarm itself is drawn client-side). */
public final class DustFx {
    public static final RedstoneParticleData DUST = new RedstoneParticleData(0.80F, 0.72F, 0.57F, 1.4F);
    public static final RedstoneParticleData DUST_DARK = new RedstoneParticleData(0.52F, 0.44F, 0.33F, 1.1F);

    private DustFx() {}

    /** The body bursting into dust (or the dust snapping back into a body). */
    public static void burst(ServerWorld w, Entity e, boolean reforming) {
        double h = e.getBbHeight(), wd = e.getBbWidth();
        double x = e.getX(), y = e.getY() + h * 0.5, z = e.getZ();
        w.sendParticles(DUST, x, y, z, 40, wd * 0.8, h * 0.6, wd * 0.8, reforming ? 0.02 : 0.10);
        w.sendParticles(ParticleTypes.ASH, x, y, z, 30, wd, h * 0.7, wd, 0.05);
        w.sendParticles(ParticleTypes.POOF, x, y, z, 6, wd * 0.5, h * 0.4, wd * 0.5, 0.03);
        w.playSound(null, x, y, z, SoundEvents.GRAVEL_BREAK, SoundCategory.PLAYERS, 1.3F, reforming ? 1.1F : 0.6F);
    }

    /** The gravel-inhalation attack: a widening cone of grit in front of the user. */
    public static void cone(ServerWorld w, double ex, double ey, double ez, double lx, double ly, double lz, double range) {
        for (int i = 1; i <= 12; i++) {
            double t = i * range / 12.0, spread = 0.2 + i * 0.07;
            double px = ex + lx * t, py = ey + ly * t - 0.2, pz = ez + lz * t;
            w.sendParticles(DUST, px, py, pz, 12, spread, spread, spread, 0.03);
            w.sendParticles(ParticleTypes.ASH, px, py, pz, 5, spread, spread, spread, 0.05);
        }
        w.playSound(null, ex, ey, ez, SoundEvents.GRAVEL_BREAK, SoundCategory.PLAYERS, 1.0F, 0.8F);
    }
}

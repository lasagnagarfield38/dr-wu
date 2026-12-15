package com.drwu.rotp_drwu.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

import com.drwu.rotp_drwu.DrWuAddon;
import com.drwu.rotp_drwu.network.DrWuNetwork;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Matrix3f;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;

/** Owns every active gravel swarm on the client: ticks them and draws them. */
public final class SwarmManager {
    public static final Map<Integer, DustSwarm> SWARMS = new HashMap<>();
    private static final ResourceLocation TEX = new ResourceLocation(DrWuAddon.MOD_ID, "textures/entity/gravel_piece.png");

    private SwarmManager() {}

    private static int infestedKey(int mobId) {
        return -(mobId + 1);
    }

    /** Should this entity's normal model be hidden right now? */
    public static boolean hidesBody(int entityId) {
        if (ClientState.stateOf(entityId) != 0) return true;
        DustSwarm s = SWARMS.get(entityId);
        return s != null && s.mode == DustSwarm.REFORM && s.timer > 3;
    }

    public static void tick(Minecraft mc) {
        ClientWorld world = mc.level;
        if (world == null) {
            SWARMS.clear();
            return;
        }

        Set<Integer> wanted = new HashSet<>();
        for (Map.Entry<Integer, int[]> e : ClientState.STATES.entrySet()) {
            int id = e.getKey(), state = e.getValue()[0], target = e.getValue()[1];
            Entity ent = world.getEntity(id);
            if (ent == null) continue;

            if (state == DrWuNetwork.DUST || state == DrWuNetwork.INFILTRATE) {
                DustSwarm s = SWARMS.get(id);
                if (s == null || s.kind != DustSwarm.BODY) {
                    s = new DustSwarm(DustSwarm.BODY, ent);
                    SWARMS.put(id, s);
                }
                if (s.mode == DustSwarm.REFORM || s.mode == DustSwarm.DISPERSE) s.mode = DustSwarm.NORMAL;
                if (state == DrWuNetwork.INFILTRATE) s.beginInfiltrate(target); else s.endInfiltrate();
                wanted.add(id);
            } else if (state == DrWuNetwork.POSSESS) {
                SWARMS.remove(id); // the body swarm has gone inside
                Entity mob = world.getEntity(target);
                if (mob != null) {
                    int key = infestedKey(target);
                    DustSwarm s = SWARMS.get(key);
                    if (s == null) {
                        s = new DustSwarm(DustSwarm.INFESTED, mob);
                        SWARMS.put(key, s);
                    }
                    wanted.add(key);
                }
            }
        }

        Iterator<Map.Entry<Integer, DustSwarm>> it = SWARMS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, DustSwarm> entry = it.next();
            DustSwarm s = entry.getValue();
            Entity anchor = world.getEntity(s.anchorId);
            if (anchor == null) {
                it.remove();
                continue;
            }
            if (!wanted.contains(entry.getKey()) && s.mode != DustSwarm.REFORM && s.mode != DustSwarm.DISPERSE) {
                if (s.kind == DustSwarm.BODY) s.startReform(); else s.startDisperse();
            }
            Entity target = s.targetId >= 0 ? world.getEntity(s.targetId) : null;
            s.update(anchor, target);
            if (s.finished()) {
                it.remove();
            }
        }
    }

    // ---------------------------------------------------------------- rendering

    public static void render(MatrixStack ms, float partialTicks) {
        if (SWARMS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Vector3d cam = mc.gameRenderer.getMainCamera().getPosition();
        IRenderTypeBuffer.Impl buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.entityCutoutNoCull(TEX);
        IVertexBuilder vb = buffers.getBuffer(type);

        for (DustSwarm s : SWARMS.values()) {
            Entity anchor = mc.level.getEntity(s.anchorId);
            if (anchor == null) continue;
            int light = WorldRenderer.getLightColor(mc.level, new BlockPos(anchor.getX(), anchor.getY() + 1.0, anchor.getZ()));
            float scale = s.scale();

            for (int i = 0; i < s.n; i++) {
                double wx = s.px[i] + (s.x[i] - s.px[i]) * partialTicks;
                double wy = s.py[i] + (s.y[i] - s.py[i]) * partialTicks;
                double wz = s.pz[i] + (s.z[i] - s.pz[i]) * partialTicks;

                // don't draw grit inside the camera (first person)
                double cx = wx - cam.x, cy = wy - cam.y, cz = wz - cam.z;
                if (cx * cx + cy * cy + cz * cz < 0.45) continue;

                ms.pushPose();
                ms.translate(cx, cy, cz);
                ms.mulPose(Vector3f.YP.rotationDegrees(s.rotY[i]));
                ms.mulPose(Vector3f.XP.rotationDegrees(s.rotX[i]));
                float sh = s.shade[i];
                float r = s.beige[i] ? sh * 0.88F : sh * 0.70F;
                float g = s.beige[i] ? sh * 0.79F : sh * 0.70F;
                float b = s.beige[i] ? sh * 0.62F : sh * 0.72F;
                cube(vb, ms.last().pose(), ms.last().normal(), s.size[i] * scale, r, g, b, light);
                ms.popPose();
            }
        }
        buffers.endBatch(type);
    }

    private static void cube(IVertexBuilder vb, Matrix4f m, Matrix3f n, float s, float r, float g, float b, int light) {
        quad(vb, m, n, -s, -s, s, s, -s, s, s, s, s, -s, s, s, 0, 0, 1, r, g, b, light);       // +z
        quad(vb, m, n, s, -s, -s, -s, -s, -s, -s, s, -s, s, s, -s, 0, 0, -1, r, g, b, light);  // -z
        quad(vb, m, n, s, -s, s, s, -s, -s, s, s, -s, s, s, s, 1, 0, 0, r, g, b, light);       // +x
        quad(vb, m, n, -s, -s, -s, -s, -s, s, -s, s, s, -s, s, -s, -1, 0, 0, r, g, b, light);  // -x
        quad(vb, m, n, -s, s, s, s, s, s, s, s, -s, -s, s, -s, 0, 1, 0, r, g, b, light);       // +y
        quad(vb, m, n, -s, -s, -s, s, -s, -s, s, -s, s, -s, -s, s, 0, -1, 0, r, g, b, light);  // -y
    }

    private static void quad(IVertexBuilder vb, Matrix4f m, Matrix3f n,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4,
                             float nx, float ny, float nz, float r, float g, float b, int light) {
        vertex(vb, m, n, x1, y1, z1, 0, 1, nx, ny, nz, r, g, b, light);
        vertex(vb, m, n, x2, y2, z2, 1, 1, nx, ny, nz, r, g, b, light);
        vertex(vb, m, n, x3, y3, z3, 1, 0, nx, ny, nz, r, g, b, light);
        vertex(vb, m, n, x4, y4, z4, 0, 0, nx, ny, nz, r, g, b, light);
    }

    private static void vertex(IVertexBuilder vb, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, float r, float g, float b, int light) {
        vb.vertex(m, x, y, z).color(r, g, b, 1.0F).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
    }
}

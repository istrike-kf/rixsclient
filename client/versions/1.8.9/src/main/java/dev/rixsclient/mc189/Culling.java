package dev.rixsclient.mc189;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

/**
 * Entity Culling: não desenha entidades totalmente escondidas atrás de blocos opacos. Cada entidade
 * é testada de novo a cada poucos ticks, com um limite de testes por quadro, então o custo fica
 * baixo mesmo com muitas entidades.
 */
public final class Culling {
    private static final int RECHECK_TICKS = 4;
    private static final int MAX_CHECKS_PER_TICK = 48;
    private static final double ALWAYS_VISIBLE = 3.0;
    private static final Map<Integer, long[]> CACHE = new HashMap<>(); // {tickChecked, visible}
    private static long currentTick = -1;
    private static int checksThisTick;

    private Culling() {}

    /** Devolve true se a entidade deve ser escondida. */
    public static boolean hidden(Entity e, double camX, double camY, double camZ) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld world = mc.world;
        if (world == null || e == mc.player || e == mc.getCameraEntity()) {
            return false;
        }
        if (mc.options.perspective != 0) {
            return false;
        }
        Box box = e.getBoundingBox();
        double sizeSq =
                (box.maxX - box.minX) * (box.maxX - box.minX)
                        + (box.maxY - box.minY) * (box.maxY - box.minY);
        if (sizeSq > 36) {
            return false; // entidades enormes (dragão, wither): sempre desenha
        }
        Entity cam = mc.getCameraEntity();
        double eyeY = camY + (cam == null ? 1.62 : cam.getEyeHeight());
        double cx = (box.minX + box.maxX) / 2;
        double cy = (box.minY + box.maxY) / 2;
        double cz = (box.minZ + box.maxZ) / 2;
        double dx = cx - camX;
        double dy = cy - eyeY;
        double dz = cz - camZ;
        if (dx * dx + dy * dy + dz * dz < ALWAYS_VISIBLE * ALWAYS_VISIBLE) {
            return false;
        }
        long tick = world.getLastUpdateTime();
        if (tick != currentTick) {
            currentTick = tick;
            checksThisTick = 0;
            if (CACHE.size() > 4096) {
                CACHE.clear();
            }
        }
        long[] cached = CACHE.get(e.getEntityId());
        if (cached != null && tick - cached[0] < RECHECK_TICKS) {
            return cached[1] == 0;
        }
        if (checksThisTick >= MAX_CHECKS_PER_TICK) {
            return cached != null && cached[1] == 0;
        }
        checksThisTick++;
        boolean visible =
                clear(world, camX, eyeY, camZ, cx, cy, cz)
                        || clear(world, camX, eyeY, camZ, cx, box.maxY - 0.05, cz)
                        || clear(world, camX, eyeY, camZ, box.minX, cy, box.minZ)
                        || clear(world, camX, eyeY, camZ, box.maxX, cy, box.maxZ)
                        || clear(world, camX, eyeY, camZ, box.minX, cy, box.maxZ)
                        || clear(world, camX, eyeY, camZ, box.maxX, cy, box.minZ);
        CACHE.put(e.getEntityId(), new long[] {tick, visible ? 1 : 0});
        return !visible;
    }

    /** Linha livre de blocos opacos entre os dois pontos? (passos de meio bloco) */
    static boolean clear(
            ClientWorld w, double x0, double y0, double z0, double x1, double y1, double z1) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double dz = z1 - z0;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int steps = (int) Math.ceil(len / 0.5);
        int lastX = Integer.MIN_VALUE;
        int lastY = Integer.MIN_VALUE;
        int lastZ = Integer.MIN_VALUE;
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            int bx = floor(x0 + dx * t);
            int by = floor(y0 + dy * t);
            int bz = floor(z0 + dz * t);
            if (bx == lastX && by == lastY && bz == lastZ) {
                continue;
            }
            lastX = bx;
            lastY = by;
            lastZ = bz;
            Block b = w.getBlockState(new BlockPos(bx, by, bz)).getBlock();
            if (b.isFullBlock()) {
                return false;
            }
        }
        return true;
    }

    private static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }
}

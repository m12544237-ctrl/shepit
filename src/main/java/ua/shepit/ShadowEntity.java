package ua.shepit;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/** Чорний силует: стоїть, дивиться і зникає, коли його помітили. */
public class ShadowEntity extends PathfinderMob {
    public double vanishDistance = 14;
    private int seen;

    public ShadowEntity(EntityType<? extends ShadowEntity> type, Level level) {
        super(type, level);
        setNoAi(true);
        setSilent(true);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel)) return;
        Player p = level().getNearestPlayer(this, 128);
        if (p == null || tickCount > 1400 || distanceTo(p) < vanishDistance) {
            discard();
            return;
        }
        Util.face(this, p);
        if (Util.looksAt(p, this)) seen++;
        if (seen > 40) {
            discard();
            return;
        }

        // Поки не дивишся, інколи підходить ближче
        if (vanishDistance > 5 && tickCount % 100 == 0 && !Util.looksAt(p, this)
                && distanceTo(p) > vanishDistance + 7 && random.nextInt(2) == 0) {
            double x = getX() + (p.getX() - getX()) / distanceTo(p) * 5;
            double z = getZ() + (p.getZ() - getZ()) / distanceTo(p) * 5;
            int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
            if (Math.abs(y - getY()) < 6) teleportTo(x, y, z);
        }
    }

    @Override public boolean hurt(DamageSource s, float amount) { discard(); return false; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPushable() { return false; }
}

package ua.shepit;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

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
        if (p == null || tickCount > 900 || distanceTo(p) < vanishDistance) {
            discard();
            return;
        }
        Util.face(this, p);
        if (Util.looksAt(p, this)) seen++;
        if (seen > 25) discard();
    }

    @Override public boolean hurt(DamageSource s, float amount) { discard(); return false; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPushable() { return false; }
}

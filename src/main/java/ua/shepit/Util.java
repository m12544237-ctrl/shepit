package ua.shepit;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

final class Util {
    static boolean looksAt(LivingEntity viewer, LivingEntity target) {
        Vec3 to = target.getEyePosition().subtract(viewer.getEyePosition()).normalize();
        return viewer.getViewVector(1f).dot(to) > 0.97 && viewer.hasLineOfSight(target);
    }

    static void face(LivingEntity who, LivingEntity target) {
        double dx = target.getX() - who.getX(), dz = target.getZ() - who.getZ();
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
        who.setYRot(yaw);
        who.setYBodyRot(yaw);
        who.setYHeadRot(yaw);
    }
}

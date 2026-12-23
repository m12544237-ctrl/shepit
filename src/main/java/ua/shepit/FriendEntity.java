package ua.shepit;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Sashko_07: гравець, якому не варто довіряти. */
public class FriendEntity extends PathfinderMob {
    private int sneakDelay;

    public FriendEntity(EntityType<? extends FriendEntity> type, Level level) {
        super(type, level);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
        setPersistenceRequired();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        Story story = Story.get(level.getServer().overworld());
        if (!getUUID().equals(story.friend)) { discard(); return; }
        Player p = level.getNearestPlayer(this, 256);
        if (p == null) return;
        double d = distanceTo(p);
        boolean creepy = story.trustDay > 0;

        if (d > 40) {
            teleportTo(p.getX() - p.getLookAngle().x * 4, p.getY(), p.getZ() - p.getLookAngle().z * 4);
        } else if (creepy && level.isNight()) {
            // Уночі: рухається тільки тоді, коли ти не дивишся
            if (Util.looksAt(p, this) || d < 2.5) getNavigation().stop();
            else if (tickCount % 10 == 0) getNavigation().moveTo(p, 0.7);
            Util.face(this, p);
        } else if (d > 5) {
            if (tickCount % 10 == 0) getNavigation().moveTo(p, 1.0);
        } else {
            getNavigation().stop();
            getLookControl().setLookAt(p, 30, 30);
        }

        // Повторює твої присідання із запізненням
        if (creepy) {
            if (p.isCrouching()) sneakDelay = Math.min(sneakDelay + 1, 60);
            else sneakDelay = Math.max(sneakDelay - 1, 0);
            setPose(sneakDelay > 30 ? Pose.CROUCHING : Pose.STANDING);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || stack.isEmpty() || !(player instanceof ServerPlayer sp))
            return InteractionResult.PASS;
        ItemStack gift = stack.copyWithCount(1);
        setItemSlot(EquipmentSlot.MAINHAND, gift);
        if (!player.getAbilities().instabuild) stack.shrink(1);
        Story story = Story.get(sp.server.overworld());
        story.trust += 30;
        story.setDirty();
        Director.say(story.trustDay > 0 ? "я збережу. щоб пам'ятати тебе" : "о, дякую! ти нормальний", 30);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer sp) {
            Story story = Story.get(sp.server.overworld());
            story.trust -= 10;
            story.setDirty();
            Director.say(story.trustDay > 0 ? "мені не боляче. а тобі буде сумно" : "ей, ти чого?", 20);
        }
        return false;
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
}

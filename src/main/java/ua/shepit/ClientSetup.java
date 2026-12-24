package ua.shepit;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Shepit.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    static ResourceLocation texture(String name) {
        return new ResourceLocation(Shepit.ID, "textures/entity/" + name + ".png");
    }

    static class Human<T extends PathfinderMob> extends HumanoidMobRenderer<T, PlayerModel<T>> {
        private final ResourceLocation skin;

        Human(EntityRendererProvider.Context c, PlayerModel<T> model, String name) {
            super(c, model, 0.5f);
            skin = texture(name);
        }

        @Override
        public void render(T e, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
            model.crouching = e.isCrouching();
            super.render(e, yaw, partial, pose, buffer, light);
        }

        @Override
        public ResourceLocation getTextureLocation(T e) { return skin; }
    }

    /** Голова неприродно нахилена. */
    static class ShadowModel extends PlayerModel<ShadowEntity> {
        ShadowModel(ModelPart root) { super(root, false); }

        @Override
        public void setupAnim(ShadowEntity e, float swing, float amount, float age, float yaw, float pitch) {
            super.setupAnim(e, swing, amount, age, yaw, pitch);
            head.zRot = 0.4f;
        }
    }

    /** Високий, худий, з довгими руками і білими очима. */
    static class Shadow extends Human<ShadowEntity> {
        Shadow(EntityRendererProvider.Context c) {
            super(c, new ShadowModel(c.bakeLayer(ModelLayers.PLAYER)), "shadow");
            model.hat.visible = false;
            model.jacket.visible = false;
            model.leftSleeve.visible = false;
            model.rightSleeve.visible = false;
            model.leftPants.visible = false;
            model.rightPants.visible = false;
            model.leftArm.yScale = 1.45f;
            model.rightArm.yScale = 1.45f;
            addLayer(new EyesLayer<ShadowEntity, PlayerModel<ShadowEntity>>(this) {
                private final RenderType eyes = RenderType.eyes(texture("eyes"));

                @Override
                public RenderType renderType() { return eyes; }
            });
        }

        @Override
        protected void scale(ShadowEntity e, PoseStack pose, float partial) {
            pose.scale(0.85f, 1.3f, 0.85f);
        }
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Shepit.SHADOW.get(), Shadow::new);
        e.registerEntityRenderer(Shepit.FRIEND.get(), c -> new Human<FriendEntity>(c,
                new PlayerModel<FriendEntity>(c.bakeLayer(SLIM ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), SLIM), "friend"));
    }

    private static final boolean SLIM = false;
}

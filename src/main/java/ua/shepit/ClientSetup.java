package ua.shepit;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Shepit.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    static class Human<T extends PathfinderMob> extends HumanoidMobRenderer<T, PlayerModel<T>> {
        private final ResourceLocation skin;

        Human(EntityRendererProvider.Context c, String name, boolean slim) {
            super(c, new PlayerModel<>(c.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim), 0.5f);
            skin = new ResourceLocation(Shepit.ID, "textures/entity/" + name + ".png");
        }

        @Override
        public void render(T e, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
            model.crouching = e.isCrouching();
            super.render(e, yaw, partial, pose, buffer, light);
        }

        @Override
        public ResourceLocation getTextureLocation(T e) { return skin; }
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Shepit.SHADOW.get(), c -> new Human<>(c, "shadow", false));
        e.registerEntityRenderer(Shepit.FRIEND.get(), c -> new Human<>(c, "friend", false));
    }
}

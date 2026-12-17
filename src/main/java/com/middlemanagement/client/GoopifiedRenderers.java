package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.goopified.GoopifiedSpiderEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.client.renderer.entity.SpiderRenderer;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.layers.EnderEyesLayer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.SpiderEyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.EnderMan;

/**
 * Round 19: the goopified monsters. Each is the vanilla model with its own goop-coated texture (drawn in
 * tools/textures.py round19), and a faint blue light far back in the eyes in place of a spider's red or an enderman's purple.
 */
public final class GoopifiedRenderers {
    private GoopifiedRenderers() {}

    static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/" + name + ".png");
    }

    /** A glow-in-the-dark eyes layer from our own texture. */
    static <T extends Entity, M extends EntityModel<T>> EyesLayer<T, M> eyes(RenderLayerParent<T, M> parent, String name) {
        RenderType type = RenderType.eyes(texture(name));
        return new EyesLayer<>(parent) {
            @Override
            public RenderType renderType() {
                return type;
            }
        };
    }

    public static final class Zombie extends ZombieRenderer {
        private static final ResourceLocation TEXTURE = texture("goopified_zombie");

        public Zombie(EntityRendererProvider.Context ctx) {
            super(ctx);
            addLayer(eyes(this, "goopified_zombie_eyes"));
        }

        @Override
        public ResourceLocation getTextureLocation(net.minecraft.world.entity.monster.Zombie entity) {
            return TEXTURE;
        }
    }

    public static final class Skeleton extends SkeletonRenderer {
        private static final ResourceLocation TEXTURE = texture("goopified_skeleton");

        public Skeleton(EntityRendererProvider.Context ctx) {
            super(ctx);
            addLayer(eyes(this, "goopified_skeleton_eyes"));
        }

        @Override
        public ResourceLocation getTextureLocation(AbstractSkeleton entity) {
            return TEXTURE;
        }
    }

    public static final class Spider extends SpiderRenderer<GoopifiedSpiderEntity> {
        private static final ResourceLocation TEXTURE = texture("goopified_spider");

        public Spider(EntityRendererProvider.Context ctx) {
            super(ctx);
            layers.removeIf(l -> l instanceof SpiderEyesLayer);
            addLayer(eyes(this, "goopified_spider_eyes"));
        }

        @Override
        public ResourceLocation getTextureLocation(GoopifiedSpiderEntity entity) {
            return TEXTURE;
        }
    }

    public static final class Creeper extends CreeperRenderer {
        private static final ResourceLocation TEXTURE = texture("goopified_creeper");

        public Creeper(EntityRendererProvider.Context ctx) {
            super(ctx);
            addLayer(eyes(this, "goopified_creeper_eyes"));
        }

        @Override
        public ResourceLocation getTextureLocation(net.minecraft.world.entity.monster.Creeper entity) {
            return TEXTURE;
        }
    }

    public static final class Enderman extends EndermanRenderer {
        private static final ResourceLocation TEXTURE = texture("goopified_enderman");

        public Enderman(EntityRendererProvider.Context ctx) {
            super(ctx);
            layers.removeIf(l -> l instanceof EnderEyesLayer);
            addLayer(eyes(this, "goopified_enderman_eyes"));
        }

        @Override
        public ResourceLocation getTextureLocation(EnderMan entity) {
            return TEXTURE;
        }
    }

    /** Home's goop villagers: the vanilla villager model under a goop coat, with the same faint light in the eyes. */
    public static final class Villager extends net.minecraft.client.renderer.entity.MobRenderer<com.middlemanagement.places.GoopVillagerEntity,
            net.minecraft.client.model.VillagerModel<com.middlemanagement.places.GoopVillagerEntity>> {
        private static final ResourceLocation TEXTURE = texture("goop_villager");

        public Villager(EntityRendererProvider.Context ctx) {
            super(ctx, new net.minecraft.client.model.VillagerModel<>(ctx.bakeLayer(net.minecraft.client.model.geom.ModelLayers.VILLAGER)), 0.5F);
            addLayer(eyes(this, "goop_villager_eyes"));
        }

        @Override
        public ResourceLocation getTextureLocation(com.middlemanagement.places.GoopVillagerEntity entity) {
            return TEXTURE;
        }
    }
}

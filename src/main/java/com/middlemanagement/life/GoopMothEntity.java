package com.middlemanagement.life;

import com.middlemanagement.wildlife.GoopNestBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A Goop Moth: a pale, faintly glowing moth that comes out over goop grass at night and flutters round the nearest
 * bright light (block light 12 or more). Harmless, and gone by morning. Just there to make the lawn feel alive.
 */
public class GoopMothEntity extends AmbientCreature {
    public static final int LIGHT_RANGE = 12, MIN_LIGHT = 12;
    @Nullable
    private BlockPos light;
    @Nullable
    private Vec3 drift;

    public GoopMothEntity(EntityType<? extends GoopMothEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return AmbientCreature.createMobAttributes().add(Attributes.MAX_HEALTH, 2.0).add(Attributes.FLYING_SPEED, 0.4);
    }

    @Nullable
    public BlockPos light() {
        return light;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (!GoopNestBlock.night(level) && random.nextInt(200) == 0) {
            discard();
            return;
        }
        if (tickCount % 40 == 0 && (light == null || level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, light) < MIN_LIGHT)) {
            light = findLight(level);
        }
        Vec3 target;
        if (light != null) {
            // Circle the light, a block or two out, bobbing.
            double a = tickCount * 0.15 + getId();
            target = Vec3.atCenterOf(light).add(Math.cos(a) * 1.5, Math.sin(tickCount * 0.2) * 0.6, Math.sin(a) * 1.5);
        } else {
            if (drift == null || random.nextInt(60) == 0 || distanceToSqr(drift) < 2) {
                drift = position().add(random.nextGaussian() * 6, random.nextGaussian() * 2, random.nextGaussian() * 6);
            }
            target = drift;
        }
        Vec3 to = target.subtract(position());
        Vec3 v = getDeltaMovement().scale(0.8).add(to.normalize().scale(0.05));
        setDeltaMovement(v);
        setYRot((float) (Math.atan2(v.z, v.x) * 180 / Math.PI) - 90F);
    }

    /** The brightest spot within range, by sampling: a lamp, a torch, a lit window. */
    @Nullable
    private BlockPos findLight(ServerLevel level) {
        BlockPos best = null;
        int bestLight = MIN_LIGHT - 1;
        for (int i = 0; i < 48; i++) {
            BlockPos p = blockPosition().offset(random.nextInt(LIGHT_RANGE * 2 + 1) - LIGHT_RANGE,
                    random.nextInt(9) - 4, random.nextInt(LIGHT_RANGE * 2 + 1) - LIGHT_RANGE);
            int l = level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p);
            if (l > bestLight && level.getBlockState(p).isAir()) {
                best = p;
                bestLight = l;
            }
        }
        return best;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity) {
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state, BlockPos pos) {
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return true;
    }
}

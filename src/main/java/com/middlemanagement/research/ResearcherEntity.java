package com.middlemanagement.research;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Dr. Pike from Research &amp; Development. Stands in the branch cafeteria, can't be hurt or pushed around, and runs the
 * prototype program. Right-click to talk.
 */
public class ResearcherEntity extends PathfinderMob {
    @Nullable
    private BlockPos towerOrigin;
    @Nullable
    private BlockPos home;
    private float homeYaw;

    public ResearcherEntity(EntityType<? extends ResearcherEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setInvulnerable(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 6.0F));
    }

    public void assign(BlockPos towerOrigin, BlockPos home, float yaw) {
        this.towerOrigin = towerOrigin.immutable();
        this.home = home.immutable();
        this.homeYaw = yaw;
    }

    @Nullable
    public BlockPos home() {
        return home;
    }

    @Nullable
    public BlockPos towerOrigin() {
        return towerOrigin;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && home != null && tickCount % 40 == 0
                && distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > 1.0) {
            moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, homeYaw, 0);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp && !com.middlemanagement.desert.Lifeblood.handIn(sp, com.middlemanagement.desert.Lifeblood.PIKE)
                && !com.middlemanagement.security.AlloySolventItem.brew(sp, this)
                && !com.middlemanagement.union.UnionService.talk(sp, this)) ResearchService.open(sp, this);
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity) {}

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (towerOrigin != null) tag.put("tower", NbtUtils.writeBlockPos(towerOrigin));
        if (home != null) {
            tag.put("home", NbtUtils.writeBlockPos(home));
            tag.putFloat("homeYaw", homeYaw);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        towerOrigin = NbtUtils.readBlockPos(tag, "tower").orElse(null);
        home = NbtUtils.readBlockPos(tag, "home").orElse(null);
        homeYaw = tag.getFloat("homeYaw");
    }
}

package com.middlemanagement.places;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The Night Custodian: tall, faceless, still doing his rounds. He can't see; he listens. Walk normally within
 * {@link #HEARS} blocks and he comes for you; sneak and he has to be within {@link #HEARS_SNEAKING}. He gives up after
 * ten seconds of silence. Drops his keyring, which finds the nearest exit.
 */
public class NightCustodianEntity extends Monster {
    public static final double HEARS = 24, HEARS_SNEAKING = 5;
    public static final int GIVE_UP = 200;
    private int lastHeard;

    public NightCustodianEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 15;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 60.0)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.SCALE, 1.2);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.55, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    /** Whether {@code mob} can hear {@code player} from where it is. */
    public static boolean hears(Monster mob, Player player) {
        if (!player.isAlive() || player.isCreative() || player.isSpectator() || player.isInvisible()) return false;
        double r = player.isShiftKeyDown() ? HEARS_SNEAKING : HEARS;
        return mob.distanceToSqr(player) <= r * r;
    }

    @Nullable
    Player heard() {
        Player best = null;
        double bestD = Double.MAX_VALUE;
        for (Player p : level().players()) {
            if (!hears(this, p)) continue;
            double d = distanceToSqr(p);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % 10 != 0) return;
        Player p = heard();
        if (p != null) {
            setTarget(p);
            lastHeard = tickCount;
        } else if (getTarget() != null && tickCount - lastHeard > GIVE_UP) {
            setTarget(null);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.AMBIENT_CAVE.value();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 400;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        playSound(SoundEvents.IRON_GOLEM_STEP, 0.5F, 0.6F);
    }
}

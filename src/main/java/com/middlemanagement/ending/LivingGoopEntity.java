package com.middlemanagement.ending;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.union.Union;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;

/**
 * Living goop (round 15): the goop on the lawn getting up and moving about. A slime in every way that matters (it hops,
 * it splits when killed, the small ones are harmless) except whom it goes after: the goop has picked a side. It ignores
 * employees in good standing and hunts Union members and anyone the company never hired, and it only hurts those people
 * by touch too. Spawned on goop grass by {@link LivingGoopSpawner}.
 */
public class LivingGoopEntity extends Slime {
    public LivingGoopEntity(EntityType<? extends LivingGoopEntity> type, Level level) {
        super(type, level);
    }

    /** Who the goop goes after: Union members, and anyone who was never hired. */
    public static boolean hostileTo(Player player) {
        if (!(player instanceof ServerPlayer sp) || player.isCreative() || player.isSpectator()) return false;
        return hostileTo(CareerService.get(sp));
    }

    public static boolean hostileTo(CareerData data) {
        return !data.hired || Union.member(data);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // A slime goes after every player and iron golem; living goop only after the people above.
        for (WrappedGoal goal : new ArrayList<>(targetSelector.getAvailableGoals())) targetSelector.removeGoal(goal.getGoal());
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                p -> p instanceof Player player && hostileTo(player) && Math.abs(p.getY() - getY()) <= 4.0));
    }

    /** A slime hurts whoever bumps into it; the goop only hurts the people it's hostile to. */
    @Override
    public void playerTouch(Player player) {
        if (hostileTo(player)) super.playerTouch(player);
    }

    /** Like any slime it leaves on Peaceful, unless it's a display piece: no AI and set to persist. */
    @Override
    public void checkDespawn() {
        if (isNoAi() && isPersistenceRequired()) return;
        super.checkDespawn();
    }

    @Override
    protected ParticleOptions getParticleType() {
        return new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModItems.GOOP_BLOB.get()));
    }
}

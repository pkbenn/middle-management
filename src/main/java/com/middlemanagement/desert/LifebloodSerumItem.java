package com.middlemanagement.desert;

import com.middlemanagement.goopified.Goopified;
import com.middlemanagement.registry.ModEffects;
import com.middlemanagement.wildlife.Assimilated;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Dr. Pike's Lifeblood Serum. Drink it: an enchanted golden apple at 1.5x (Regeneration III, Absorption VI, Resistance
 * II, Fire Resistance), every harmful effect cleared, and 7.5 minutes of Lifeblood: goop can't hurt you, no harmful
 * effect or explosion can touch you, and your hits on goop land half again as hard. Or use it on a goopified mob or goop animal to
 * wash the goop out of it: it turns back into what it was.
 */
public class LifebloodSerumItem extends Item {
    /** An enchanted golden apple at 1.5x: every duration and level half again. Lifeblood itself lasts as long as the Resistance. */
    public static final int SECONDS = 450;

    public LifebloodSerumItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!level.isClientSide()) {
            List.copyOf(user.getActiveEffects()).stream().filter(e -> !e.getEffect().value().isBeneficial())
                    .forEach(e -> user.removeEffect(e.getEffect()));
            user.addEffect(new MobEffectInstance(ModEffects.LIFEBLOOD, SECONDS * 20, 0));
            // Enchanted golden apple: Regen II 20 s, Absorption IV 2 min, Resistance I 5 min, Fire Resistance 5 min.
            user.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 30 * 20, 2));
            user.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 180 * 20, 5));
            user.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, SECONDS * 20, 1));
            user.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, SECONDS * 20, 0));
            if (level instanceof ServerLevel server) {
                server.sendParticles(Lifeblood.PARTICLE, user.getX(), user.getY() + 1, user.getZ(), 30, 0.4, 0.6, 0.4, 0);
            }
        }
        return finish(stack, user);
    }

    private static ItemStack finish(ItemStack stack, LivingEntity user) {
        if (user instanceof Player p && p.getAbilities().instabuild) return stack;
        stack.shrink(1);
        if (stack.isEmpty()) return new ItemStack(Items.GLASS_BOTTLE);
        if (user instanceof Player p && !p.getInventory().add(new ItemStack(Items.GLASS_BOTTLE))) p.drop(new ItemStack(Items.GLASS_BOTTLE), false);
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 32;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Mob mob)) return InteractionResult.PASS;
        EntityType<? extends Mob> original = original(mob.getType());
        if (original == null) return InteractionResult.PASS;
        if (player.level() instanceof ServerLevel level) {
            Mob cured = mob.convertTo(original, true);
            if (cured != null) {
                level.sendParticles(ParticleTypes.HEART, cured.getX(), cured.getY() + 1, cured.getZ(), 6, 0.4, 0.4, 0.4, 0);
                level.sendParticles(Lifeblood.PARTICLE, cured.getX(), cured.getY() + 1, cured.getZ(), 24, 0.4, 0.6, 0.4, 0);
                level.playSound(null, cured.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.NEUTRAL, 1.0F, 1.2F);
                if (!player.getAbilities().instabuild) stack.shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide());
    }

    /** What a goop creature was before (husks and strays come back as zombies and skeletons). */
    @Nullable
    @SuppressWarnings("unchecked")
    static EntityType<? extends Mob> original(EntityType<?> goop) {
        for (EntityType<?> type : List.of(EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER, EntityType.CREEPER, EntityType.ENDERMAN,
                EntityType.COW, EntityType.PIG, EntityType.SHEEP, EntityType.CHICKEN)) {
            if (Goopified.goopVersion(type) == goop || Assimilated.goopVersion(type) == goop) return (EntityType<? extends Mob>) type;
        }
        return null;
    }
}

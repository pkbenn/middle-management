package com.middlemanagement.places;

import com.middlemanagement.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.InteractGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Home's last villagers. The goop got them like it got everything, but there was nothing left to fight over, so they
 * kept their routines: they wander their hamlet, ring the bell, mutter, and trade what they have left for goop.
 * They never fight back.
 */
public class GoopVillagerEntity extends AbstractVillager {
    public static final int MUTTERS = 13, MUTTER_RANGE = 6, MUTTER_EVERY = 400;
    public static final int BOND_PRICE = 24, RECORD_PRICE = 12, SLIP_PRICE = 8;

    private int mutterIn = 100;

    public GoopVillagerEntity(EntityType<? extends GoopVillagerEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.5);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.3));
        goalSelector.addGoal(9, new InteractGoal(this, Player.class, 3.0F, 1.0F));
        goalSelector.addGoal(10, new LookAtPlayerGoal(this, Mob.class, 8.0F));
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive() || isTrading() || isBaby()) return super.mobInteract(player, hand);
        if (!level().isClientSide && !getOffers().isEmpty()) {
            setTradingPlayer(player);
            openTradingScreen(player, getDisplayName(), 1);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    protected void updateTrades() {
        MerchantOffers offers = getOffers();
        int page = random.nextInt(HomeRecordItem.PAGES);
        offers.add(new MerchantOffer(new ItemCost(ModItems.COMPANY_GOOP.get(), RECORD_PRICE), HomeRecordItem.of(page), 2, 0, 0));
        offers.add(new MerchantOffer(new ItemCost(ModItems.COMPANY_GOOP.get(), BOND_PRICE), new ItemStack(Places.HOME_OFFICE_BOND.get()), 2, 0, 0));
        offers.add(new MerchantOffer(new ItemCost(ModItems.COMPANY_GOOP.get(), SLIP_PRICE), new ItemStack(Places.OVERTIME_SLIP.get(), 2), 4, 0, 0));
        offers.add(new MerchantOffer(new ItemCost(ModItems.COMPANY_GOOP.get(), 2), new ItemStack(Places.PALE_BULB.get(), 8), 8, 0, 0));
        offers.add(new MerchantOffer(new ItemCost(ModItems.COMPANY_GOOP.get(), 2), new ItemStack(Places.PALE_SEEDS.get(), 4), 4, 0, 0));
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {}

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel server)) return;
        if (server.getGameTime() % 24000 == 0) getOffers().forEach(MerchantOffer::resetUses);   // a new day, same stock
        if (--mutterIn > 0) return;
        mutterIn = MUTTER_EVERY + random.nextInt(MUTTER_EVERY);
        Player near = server.getNearestPlayer(this, MUTTER_RANGE);
        if (near instanceof ServerPlayer sp && !isTrading()) {
            sp.sendSystemMessage(Component.translatable("middlemanagement.goop_villager.says",
                    Component.translatable("middlemanagement.goop_villager.mutter." + random.nextInt(MUTTERS))).withStyle(ChatFormatting.GRAY));
            playSound(SoundEvents.VILLAGER_AMBIENT, 0.6F, 0.55F);
        }
    }

    /** Nothing here hunts them any more. */
    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public float getVoicePitch() {
        return 0.55F + random.nextFloat() * 0.1F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return isTrading() ? SoundEvents.VILLAGER_TRADE : SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SLIME_SQUISH;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SLIME_DEATH;
    }

    @Override
    protected SoundEvent getTradeUpdatedSound(boolean yes) {
        return yes ? SoundEvents.VILLAGER_YES : SoundEvents.VILLAGER_NO;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }
}

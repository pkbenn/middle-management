package com.middlemanagement.gear;

import com.middlemanagement.registry.ModDataComponents;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/**
 * Company Alloy Rifle: hold use to fire white lasers, three a second. Upgraded from a crossbow at a smithing table,
 * so it keeps the crossbow's enchantments, and it takes every bow and crossbow enchantment:
 * <ul>
 *   <li>Power counts at a quarter (Power V adds about 25%); Punch, Flame and Piercing work as usual;</li>
 *   <li>Multishot fires three lasers in a fan, the outer two at half damage;</li>
 *   <li>Quick Charge adds half a shot a second per level;</li>
 *   <li>Infinity: no goop needed.</li>
 * </ul>
 * It runs on a cell of {@value #CELL_SIZE} shots that comes full. When it's empty, the next press of use recharges it from
 * goop in your inventory (or right-click goop onto it in the inventory to top it off any time): a Goop Blob is {@value #SHOTS_PER_BLOB} shots, Company Goop {@value #SHOTS_PER_GOOP}, Enriched
 * Goop {@value #SHOTS_PER_ENRICHED}. One durability per shot.
 */
public class AlloyRifleItem extends ProjectileWeaponItem {
    /** Five full cells between repairs. */
    public static final int DURABILITY = 4000;
    public static final int CELL_SIZE = 800;
    public static final float DAMAGE = 3.0F;
    /** Blocks per tick. */
    public static final float SPEED = 4.0F;
    public static final int SHOTS_PER_BLOB = 8;
    public static final int SHOTS_PER_GOOP = 80;
    public static final int SHOTS_PER_ENRICHED = 400;
    public static final double SHOTS_PER_SECOND = 3.0;
    public static final double QUICK_CHARGE_BONUS = 0.5;
    public static final int ENCHANTABILITY = 18;
    public static final Predicate<ItemStack> AMMO = s -> shotsIn(s) > 0;

    /** Shots one item of goop puts in the cell, 0 for anything else. */
    public static int shotsIn(ItemStack s) {
        if (s.is(ModItems.ENRICHED_GOOP.get())) return SHOTS_PER_ENRICHED;
        if (s.is(ModItems.COMPANY_GOOP.get())) return SHOTS_PER_GOOP;
        if (s.is(ModItems.GOOP_BLOB.get())) return SHOTS_PER_BLOB;
        return 0;
    }

    public AlloyRifleItem(Properties properties) {
        super(properties);
    }

    @Override
    public Predicate<ItemStack> getAllSupportedProjectiles() {
        return AMMO;
    }

    @Override
    public int getDefaultProjectileRange() {
        return 24;
    }

    @Override
    protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float velocity, float inaccuracy,
                                   float angle, @Nullable LivingEntity target) {
        projectile.shootFromRotation(shooter, shooter.getXRot(), shooter.getYRot() + angle, 0.0F, velocity, inaccuracy);
    }

    @Override
    public int getEnchantmentValue() {
        return ENCHANTABILITY;
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(ModItems.COMPANY_ALLOY.get());
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public boolean useOnRelease(ItemStack stack) {
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!free(level, player, stack) && cell(stack) <= 0) {
            // Out of charge: this press recharges the cell from goop you're carrying instead of firing.
            if (!level.isClientSide()) {
                if (recharge(player, stack) > 0) {
                    level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE,
                            SoundSource.PLAYERS, 0.8F, 1.3F);
                    player.displayClientMessage(Component.translatable("middlemanagement.rifle.recharged", cell(stack), CELL_SIZE)
                            .withStyle(ChatFormatting.AQUA), true);
                } else {
                    player.displayClientMessage(Component.translatable("middlemanagement.rifle.no_goop").withStyle(ChatFormatting.RED), true);
                    return InteractionResultHolder.fail(stack);
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        if (!canFire(player, stack)) {
            if (!level.isClientSide()) {
                player.displayClientMessage(Component.translatable("middlemanagement.rifle.empty").withStyle(ChatFormatting.RED), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    /**
     * Fills the cell from goop in the player's inventory, biggest items first, never wasting a shot unless the only goop
     * left is bigger than the room (then one item tops it off). Returns the shots added.
     */
    public static int recharge(Player player, ItemStack stack) {
        int start = cell(stack), cell = start;
        for (int value : new int[] {SHOTS_PER_ENRICHED, SHOTS_PER_GOOP, SHOTS_PER_BLOB}) {
            for (ItemStack s : player.getInventory().items) {
                while (shotsIn(s) == value && !s.isEmpty() && CELL_SIZE - cell >= value) {
                    s.shrink(1);
                    cell += value;
                }
            }
        }
        if (cell < CELL_SIZE && cell == start) {
            for (int value : new int[] {SHOTS_PER_BLOB, SHOTS_PER_GOOP, SHOTS_PER_ENRICHED}) {
                for (ItemStack s : player.getInventory().items) {
                    if (shotsIn(s) == value && !s.isEmpty()) {
                        s.shrink(1);
                        cell = CELL_SIZE;
                        break;
                    }
                }
                if (cell == CELL_SIZE) break;
            }
        }
        stack.set(ModDataComponents.RIFLE_CELL.get(), cell);
        return cell - start;
    }

    /** Top off any time: right-click goop onto the rifle in your inventory, like filling a bundle. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action, Player player,
                                            SlotAccess access) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;
        int value = shotsIn(other);
        if (value <= 0) return false;
        int cell = cell(stack), room = CELL_SIZE - cell;
        if (room <= 0) return true;
        int n = Math.min(other.getCount(), room >= value ? room / value : 1);
        other.shrink(n);
        stack.set(ModDataComponents.RIFLE_CELL.get(), Math.min(CELL_SIZE, cell + n * value));
        player.playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.6F, 1.4F);
        return true;
    }

    @Override
    public void onUseTick(Level level, LivingEntity shooter, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server)) return;
        int elapsed = getUseDuration(stack, shooter) - remaining;
        double rate = shotsPerSecond(level, stack);
        if (elapsed == 0 || Math.floor(elapsed * rate / 20.0) != Math.floor((elapsed - 1) * rate / 20.0)) {
            fire(server, shooter, stack);
        }
    }

    /** One trigger pull: one laser, or a fan of them with Multishot. Public so tests can fire without holding use. */
    public static boolean fire(ServerLevel level, LivingEntity shooter, ItemStack stack) {
        if (!takeAmmo(level, shooter, stack)) {
            shooter.stopUsingItem();
            if (shooter instanceof Player player) {
                player.displayClientMessage(Component.translatable("middlemanagement.rifle.empty").withStyle(ChatFormatting.RED), true);
            }
            return false;
        }
        if (shooter instanceof Player player && !free(level, shooter, stack)) {
            int left = cell(stack);
            player.displayClientMessage(Component.translatable("middlemanagement.rifle.left", left, CELL_SIZE)
                    .withStyle(left <= CELL_SIZE / 10 ? ChatFormatting.GOLD : ChatFormatting.GRAY), true);
        }
        int count = Math.max(1, EnchantmentHelper.processProjectileCount(level, stack, shooter, 1));
        for (int i = 0; i < count; i++) {
            float angle = count == 1 ? 0.0F : -10.0F + 20.0F * i / (count - 1);
            boolean side = count > 1 && Math.abs(angle) > 0.01F;
            LaserBolt laser = LaserBolt.fired(level, shooter, stack, side ? 0.5F : 1.0F);
            laser.shootFromRotation(shooter, shooter.getXRot(), shooter.getYRot() + angle, 0.0F, SPEED, 0.4F);
            level.addFreshEntity(laser);
        }
        if (stack.isDamageableItem()) {
            stack.hurtAndBreak(1, shooter, shooter.getUsedItemHand() == InteractionHand.OFF_HAND
                    ? net.minecraft.world.entity.EquipmentSlot.OFFHAND : net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        }
        level.playSound(null, shooter.getX(), shooter.getEyeY(), shooter.getZ(), ModSounds.LASER_SHOT.get(), SoundSource.PLAYERS,
                0.5F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        if (shooter instanceof Player player) player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        return true;
    }

    public static int cell(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.RIFLE_CELL.get(), 0);
    }

    private static boolean free(Level level, LivingEntity shooter, ItemStack stack) {
        return (shooter instanceof Player p && p.getAbilities().instabuild) || level(level, stack, Enchantments.INFINITY) > 0;
    }

    public static boolean canFire(Player player, ItemStack stack) {
        return free(player.level(), player, stack) || cell(stack) > 0;
    }

    /** Takes one shot from the cell (free with Infinity or in creative). */
    static boolean takeAmmo(Level level, LivingEntity shooter, ItemStack stack) {
        if (free(level, shooter, stack)) return true;
        int cell = cell(stack);
        if (cell <= 0) return false;
        stack.set(ModDataComponents.RIFLE_CELL.get(), cell - 1);
        return true;
    }

    public static double shotsPerSecond(Level level, ItemStack stack) {
        return SHOTS_PER_SECOND + QUICK_CHARGE_BONUS * level(level, stack, Enchantments.QUICK_CHARGE);
    }

    private static int level(Level level, ItemStack stack, ResourceKey<Enchantment> key) {
        return level.registryAccess().lookup(Registries.ENCHANTMENT)
                .flatMap(r -> r.get(key))
                .map(h -> EnchantmentHelper.getItemEnchantmentLevel(h, stack))
                .orElse(0);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("middlemanagement.rifle.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("middlemanagement.rifle.cell", cell(stack), CELL_SIZE).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("middlemanagement.rifle.recharge", SHOTS_PER_GOOP, SHOTS_PER_ENRICHED).withStyle(ChatFormatting.DARK_GRAY));
    }
}

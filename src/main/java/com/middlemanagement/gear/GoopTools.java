package com.middlemanagement.gear;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModDamageTypes;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Goop-Forged tools: a tier above netherite, made by forging netherite tools with Company Alloy and Enriched Goop.
 * <ul>
 *   <li>Pickaxe and shovel dig 3 x 3 (sneak for one block); the pickaxe also shakes goop out of ores.</li>
 *   <li>The axe fells a whole tree, up to {@link #TREE_LIMIT} logs (sneak for one log).</li>
 *   <li>The sword dissolves: each hit eats {@link #CORRODE} durability off every armor piece and adds 2 + 40% of the
 *       hit again as goop damage that ignores armor and protection, so armor that can't break still doesn't help.</li>
 * </ul>
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class GoopTools {
    public static final Tier TIER = new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 3031, 10.0F, 5.0F, 20,
            () -> Ingredient.of(ModItems.COMPANY_ALLOY.get()));
    public static final int TREE_LIMIT = 96;
    public static final int CORRODE = 4;
    public static final float ORE_GOOP = 0.25F, ORE_ENRICHED = 0.05F;

    /** Set while a tool is breaking the extra blocks, so they don't start digging 3 x 3 themselves. */
    private static final ThreadLocal<Boolean> BUSY = ThreadLocal.withInitial(() -> false);

    private GoopTools() {}

    @SubscribeEvent
    static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        ItemStack tool = player.getMainHandItem();
        BlockPos pos = event.getPos();
        BlockState state = event.getState();
        // Not with Silk Touch: the ore would come back as a block, and placing and re-mining it would print goop.
        if (tool.is(GearItems.GOOP_PICKAXE.get()) && !silk(level, tool)) oreGoop(level, pos, state);
        if (BUSY.get() || player.isShiftKeyDown()) return;
        if (tool.is(GearItems.GOOP_PICKAXE.get()) || tool.is(GearItems.GOOP_SHOVEL.get())) {
            breakAll(player, area(player, pos, state, tool));
        } else if (tool.is(GearItems.GOOP_AXE.get()) && state.is(BlockTags.LOGS) && natural(level, pos)) {
            breakAll(player, tree(level, pos));
        }
    }

    static boolean silk(ServerLevel level, ItemStack tool) {
        return level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolder(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH)
                .map(h -> net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(h, tool) > 0).orElse(false);
    }

    static void oreGoop(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(Tags.Blocks.ORES)) return;
        float r = level.random.nextFloat();
        if (r < ORE_ENRICHED) Block.popResource(level, pos, new ItemStack(ModItems.ENRICHED_GOOP.get()));
        else if (r < ORE_GOOP) Block.popResource(level, pos, new ItemStack(ModItems.COMPANY_GOOP.get()));
    }

    /** The other 8 blocks of the 3 x 3 square facing the player, that this tool would mine anyway. */
    public static List<BlockPos> area(ServerPlayer player, BlockPos pos, BlockState state, ItemStack tool) {
        HitResult hit = player.pick(player.blockInteractionRange(), 1.0F, false);
        Direction face = hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK ? b.getDirection()
                : Direction.orderedByNearest(player)[0];
        float hardness = state.getDestroySpeed(player.level(), pos);
        List<BlockPos> out = new ArrayList<>();
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                if (a == 0 && b == 0) continue;
                BlockPos p = switch (face.getAxis()) {
                    case X -> pos.offset(0, a, b);
                    case Y -> pos.offset(a, 0, b);
                    case Z -> pos.offset(a, b, 0);
                };
                BlockState s = player.level().getBlockState(p);
                float h = s.getDestroySpeed(player.level(), p);
                // Nothing unbreakable, nothing much harder than what you aimed at, nothing this tool can't harvest.
                if (s.isAir() || h < 0 || h > hardness + 3.0F || !tool.isCorrectToolForDrops(s)) continue;
                out.add(p);
            }
        }
        return out;
    }

    /** A real tree: the logs reach natural (non player-placed) leaves. Stops the axe felling a log cabin's walls. */
    public static boolean natural(ServerLevel level, BlockPos start) {
        List<BlockPos> logs = new ArrayList<>(tree(level, start));
        logs.add(start);
        for (BlockPos log : logs) {
            for (BlockPos n : BlockPos.betweenClosed(log.offset(-1, -1, -1), log.offset(1, 1, 1))) {
                BlockState s = level.getBlockState(n);
                if (s.is(BlockTags.LEAVES) && !(s.hasProperty(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)
                        && s.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT))) return true;
            }
        }
        return false;
    }

    /** Every log touching this one (diagonals too), up to {@link #TREE_LIMIT}. */
    public static List<BlockPos> tree(ServerLevel level, BlockPos start) {
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>(List.of(start));
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(List.of(start));
        while (!queue.isEmpty() && out.size() < TREE_LIMIT) {
            BlockPos at = queue.poll();
            for (BlockPos n : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (out.size() >= TREE_LIMIT) break;
                BlockPos p = n.immutable();
                if (!seen.add(p) || !level.getBlockState(p).is(BlockTags.LOGS)) continue;
                out.add(p);
                queue.add(p);
            }
        }
        return out;
    }

    private static void breakAll(ServerPlayer player, List<BlockPos> blocks) {
        BUSY.set(true);
        try {
            for (BlockPos p : blocks) {
                if (player.getMainHandItem().isEmpty()) break;   // the tool broke
                player.gameMode.destroyBlock(p);
            }
        } finally {
            BUSY.set(false);
        }
    }

    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof LivingEntity attacker) || source.getDirectEntity() != attacker) return;
        if (!source.is(DamageTypes.PLAYER_ATTACK) && !source.is(DamageTypes.MOB_ATTACK)) return;
        if (!attacker.getMainHandItem().is(GearItems.GOOP_SWORD.get())) return;
        dissolve(attacker, event.getEntity(), event.getOriginalDamage());
    }

    /** The sword's effect on {@code target} after a hit of {@code damage}. */
    public static void dissolve(LivingEntity attacker, LivingEntity target, float damage) {
        if (!target.isAlive()) return;
        for (EquipmentSlot slot : CompanyArmor.ARMOR_SLOTS) {
            ItemStack armor = target.getItemBySlot(slot);
            if (!armor.isEmpty() && armor.isDamageableItem()) armor.hurtAndBreak(CORRODE, target, slot);
        }
        target.invulnerableTime = 0;
        target.hurt(ModDamageTypes.goopRuin(target.level(), attacker, attacker), 2.0F + damage * 0.4F);
    }
}

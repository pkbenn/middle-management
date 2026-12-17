package com.middlemanagement.gear;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The Energy Siphon: a pocket vacuum for power. Hold use while pointing at someone (up to {@link #RANGE} blocks) to
 * pull the FE out of everything they carry and wear, Synergy charge included, or at a block to empty its battery.
 * Sneak-use on a block to pour what you've collected into it. Players are only drained where the server allows PvP.
 */
public class EnergySiphonItem extends Item {
    public static final int CAPACITY = 10_000_000;
    public static final int RANGE = 12;
    public static final int ENTITY_RATE = 50_000;
    public static final int BLOCK_RATE = 200_000;
    public static final int DUMP_RATE = 1_000_000;

    public EnergySiphonItem(Properties properties) {
        super(properties);
    }

    public static int stored(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("fe");
    }

    public static void setStored(ItemStack stack, int fe) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("fe", Mth.clamp(fe, 0, CAPACITY)));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !player.isShiftKeyDown()) return InteractionResult.PASS;
        if (ctx.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        ItemStack stack = ctx.getItemInHand();
        int moved = EnergyDrain.fillBlock(ctx.getLevel(), ctx.getClickedPos(), ctx.getClickedFace(), Math.min(stored(stack), DUMP_RATE));
        setStored(stack, stored(stack) - moved);
        player.displayClientMessage(Component.translatable("middlemanagement.siphon.dumped", String.format("%,d", moved),
                String.format("%,d", stored(stack))).withStyle(ChatFormatting.AQUA), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72_000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server) || !(user instanceof Player player)) return;
        int room = CAPACITY - stored(stack);
        if (room <= 0) {
            player.displayClientMessage(Component.translatable("middlemanagement.siphon.full").withStyle(ChatFormatting.YELLOW), true);
            player.stopUsingItem();
            return;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(RANGE));
        BlockHitResult block = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        Vec3 reach = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        AABB box = player.getBoundingBox().expandTowards(reach.subtract(eye)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, reach, box,
                e -> e instanceof LivingEntity && e != player && !e.isSpectator(), eye.distanceToSqr(reach));
        int got = 0;
        Vec3 from = null;
        if (hit != null && hit.getEntity() instanceof LivingEntity target) {
            if (target instanceof Player && !server.getServer().isPvpAllowed()) return;
            got = EnergyDrain.drainEntity(target, Math.min(room, ENTITY_RATE));
            from = target.position().add(0, target.getBbHeight() * 0.6, 0);
            if (got > 0 && target instanceof ServerPlayer victim && remaining % 20 == 0) {
                victim.displayClientMessage(Component.translatable("middlemanagement.siphon.victim", player.getDisplayName())
                        .withStyle(ChatFormatting.RED), true);
            }
        } else if (block.getType() == HitResult.Type.BLOCK) {
            got = EnergyDrain.drainBlock(level, block.getBlockPos(), Math.min(room, BLOCK_RATE));
            from = block.getLocation();
        }
        if (got <= 0) return;
        setStored(stack, stored(stack) + got);
        trail(server, from, player.getEyePosition().subtract(0, 0.3, 0));
        if (remaining % 10 == 0) {
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.6F, 1.8F);
        }
    }

    /** Siphon teal: the trail every victim can follow back to whoever holds the Siphon. */
    public static final net.minecraft.core.particles.DustParticleOptions TRAIL =
            new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.27F, 0.86F, 0.82F), 1.0F);

    /**
     * A solid line of particles from the drained thing back to the user, every half block, forced past the particle
     * setting for everyone within 64 blocks, so a victim can always trace it to its source (and put a wall in the way:
     * the beam needs a clear line).
     */
    static void trail(ServerLevel server, Vec3 from, Vec3 to) {
        int steps = Math.max(2, (int) Math.ceil(from.distanceTo(to) * 2));
        for (ServerPlayer watcher : server.players()) {
            if (watcher.distanceToSqr(to) > 64 * 64) continue;
            for (int i = 0; i <= steps; i++) {
                Vec3 p = from.lerp(to, i / (double) steps);
                server.sendParticles(watcher, TRAIL, true, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
            server.sendParticles(watcher, ParticleTypes.ELECTRIC_SPARK, true, to.x, to.y, to.z, 2, 0.15, 0.15, 0.15, 0);
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return stored(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * stored(stack) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x46DCD2;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("middlemanagement.siphon.stored", String.format("%,d", stored(stack)),
                String.format("%,d", CAPACITY)).withStyle(ChatFormatting.AQUA));
    }
}

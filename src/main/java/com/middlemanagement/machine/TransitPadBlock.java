package com.middlemanagement.machine;

import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.transit.PadService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Transit Pad. Right-click to pick a destination from every pad you can reach.
 * <ul>
 *   <li>Company pads (tower lobbies, village kiosks) and branch office pads: free trips.</li>
 *   <li>A pad you craft and place is public: anyone can use it, 1 Goop a trip from a Goop Canister next to it.</li>
 *   <li>Fit a Privacy Module (right-click with it) and the pad needs a code, then shows that code's private list.
 *   Sneak-right-click with an empty hand to take the module back out.</li>
 * </ul>
 * See {@link PadService} for the rules.
 */
public class TransitPadBlock extends Block {
    /** Where the lobby pad sits, relative to the tower origin. */
    public static final BlockPos LOBBY_PAD = new BlockPos(23, 1, 36);
    /** A Privacy Module is fitted (different top texture). */
    public static final BooleanProperty PRIVATE = BooleanProperty.create("private");
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 3, 16);

    public TransitPadBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PRIVATE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PRIVATE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel server && placer instanceof ServerPlayer player) {
            String label = stack.has(DataComponents.CUSTOM_NAME)
                    ? stack.getHoverName().getString()
                    : Component.translatable("middlemanagement.territory.pad_label", pos.getX(), pos.getZ()).getString();
            // A pad someone placed is public: listed for everyone, 1 Goop a trip.
            TerritoryData.get(server.getServer()).addPad(new TerritoryData.Pad(player.getUUID(), label, server.dimension(),
                    pos.immutable(), false, null));
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server) {
            TerritoryData territory = TerritoryData.get(server.getServer());
            TerritoryData.Pad pad = territory.padAt(server.dimension(), pos);
            if (pad != null && pad.isPrivate()) Block.popResource(level, pos, new ItemStack(ModItems.PRIVACY_MODULE.get()));
            territory.removePad(server.dimension(), pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.PRIVACY_MODULE.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer sp && level instanceof ServerLevel server) {
            TerritoryData territory = TerritoryData.get(server.getServer());
            TerritoryData.Pad pad = territory.padAt(server.dimension(), pos);
            if (pad == null || pad.free() || !sp.getUUID().equals(pad.owner())) {
                sp.displayClientMessage(Component.translatable("middlemanagement.transit.module_not_yours").withStyle(ChatFormatting.RED), true);
            } else if (pad.isPrivate()) {
                sp.displayClientMessage(Component.translatable("middlemanagement.transit.module_already").withStyle(ChatFormatting.GRAY), true);
            } else {
                territory.replacePad(pad, pad.withCode(""));
                level.setBlock(pos, state.setValue(PRIVATE, true), 3);
                if (!sp.isCreative()) stack.shrink(1);
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 1.3F);
                sp.displayClientMessage(Component.translatable("middlemanagement.transit.module_fitted").withStyle(ChatFormatting.AQUA), true);
                PadService.open(sp, pos);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && level instanceof ServerLevel server) {
            TerritoryData territory = TerritoryData.get(server.getServer());
            TerritoryData.Pad pad = territory.padAt(server.dimension(), pos);
            if (sp.isSecondaryUseActive() && pad != null && pad.isPrivate() && sp.getUUID().equals(pad.owner())) {
                territory.replacePad(pad, pad.withCode(null));
                level.setBlock(pos, state.setValue(PRIVATE, false), 3);
                if (!sp.getInventory().add(new ItemStack(ModItems.PRIVACY_MODULE.get()))) {
                    sp.drop(new ItemStack(ModItems.PRIVACY_MODULE.get()), false);
                }
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 1.3F);
                sp.displayClientMessage(Component.translatable("middlemanagement.transit.module_removed").withStyle(ChatFormatting.GRAY), true);
            } else {
                PadService.open(sp, pos);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}

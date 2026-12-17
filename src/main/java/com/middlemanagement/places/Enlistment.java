package com.middlemanagement.places;

import com.middlemanagement.registry.ModEntities;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import com.middlemanagement.MiddleManagement;

/**
 * The interview at a Recruitment Hall's terminal: three questions, three answers each, picked by clicking in chat.
 * Eager answers get you signed up and sent to the front (with a signing bonus); unsure ones get you a record of how
 * it went for the last people; refusals get your file forwarded to the recruiters. Once per hall per player.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Enlistment {
    public static final int QUESTIONS = 3, ANSWERS = 3, EAGER = 5, RELUCTANT = 1, REACH = 8, BONUS_BONDS = 2, RECRUITERS = 3;
    public static final int HALL_PAGE = 8;
    private static final String DONE = "middlemanagement_enlisted";
    private static final Map<UUID, Interview> OPEN = new HashMap<>();

    private record Interview(BlockPos terminal, int step, int score) {}

    private Enlistment() {}

    @SubscribeEvent
    static void commands(RegisterCommandsEvent event) {
        // Clicked from chat; anyone may run it, it only answers an interview they're sitting in.
        event.getDispatcher().register(Commands.literal("mm_enlist").then(Commands.argument("answer", IntegerArgumentType.integer(0, ANSWERS - 1))
                .executes(c -> {
                    if (c.getSource().getEntity() instanceof ServerPlayer sp) answer(sp, IntegerArgumentType.getInteger(c, "answer"));
                    return 1;
                })));
    }

    public static boolean done(ServerPlayer player, BlockPos terminal) {
        ListTag list = player.getPersistentData().getList(DONE, Tag.TAG_LONG);
        for (Tag t : list) if (((LongTag) t).getAsLong() == terminal.asLong()) return true;
        return false;
    }

    public static void start(ServerPlayer player, BlockPos terminal) {
        if (done(player, terminal)) {
            player.sendSystemMessage(Component.translatable("middlemanagement.enlist.already").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            return;
        }
        OPEN.put(player.getUUID(), new Interview(terminal.immutable(), 0, 0));
        player.serverLevel().playSound(null, terminal, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6F, 0.6F);
        player.sendSystemMessage(Component.translatable("middlemanagement.enlist.welcome").withStyle(ChatFormatting.GREEN));
        ask(player, 0);
    }

    private static void ask(ServerPlayer player, int q) {
        player.sendSystemMessage(Component.translatable("middlemanagement.enlist.q" + q).withStyle(ChatFormatting.GREEN));
        MutableComponent row = Component.empty();
        for (int a = 0; a < ANSWERS; a++) {
            int answer = a;
            row.append(Component.literal("  [").append(Component.translatable("middlemanagement.enlist.q" + q + ".a" + a)).append("]")
                    .withStyle(s -> s.withColor(ChatFormatting.DARK_GREEN)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/mm_enlist " + answer))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("middlemanagement.enlist.pick")))));
        }
        player.sendSystemMessage(row);
    }

    /** Answer 0 is the eager one, 2 the refusal. */
    public static void answer(ServerPlayer player, int answer) {
        Interview iv = OPEN.get(player.getUUID());
        if (iv == null || !player.blockPosition().closerThan(iv.terminal(), REACH)
                || !(player.level().getBlockState(iv.terminal()).getBlock() instanceof EnlistmentTerminalBlock)) {
            OPEN.remove(player.getUUID());
            return;
        }
        Interview next = new Interview(iv.terminal(), iv.step() + 1, iv.score() + (ANSWERS - 1 - answer));
        if (next.step() < QUESTIONS) {
            OPEN.put(player.getUUID(), next);
            ask(player, next.step());
            return;
        }
        OPEN.remove(player.getUUID());
        ListTag list = player.getPersistentData().getList(DONE, Tag.TAG_LONG);
        list.add(LongTag.valueOf(iv.terminal().asLong()));
        player.getPersistentData().put(DONE, list);
        verdict(player, next.score());
    }

    private static void verdict(ServerPlayer player, int score) {
        ServerLevel level = player.serverLevel();
        if (score >= EAGER) {
            player.sendSystemMessage(Component.translatable("middlemanagement.enlist.accepted").withStyle(ChatFormatting.GREEN));
            give(player, new ItemStack(Places.HOME_OFFICE_BOND.get(), BONUS_BONDS));
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1200, 1));
            if (level.dimension() == Places.HOME) {
                int z = player.getBlockZ(), x = (int) Math.floor(HomeLandmarks.frontX(level.getSeed(), z)) - 5;
                level.getChunk(x >> 4, z >> 4);
                BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                player.teleportTo(level, x + 0.5, at.getY(), z + 0.5, -90, 0);   // facing east, over the parapet
                level.playSound(null, at, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.AMBIENT, 0.5F, 0.5F);
            }
        } else if (score > RELUCTANT) {
            player.sendSystemMessage(Component.translatable("middlemanagement.enlist.deferred").withStyle(ChatFormatting.GREEN));
            give(player, HomeRecordItem.of(HALL_PAGE));
        } else {
            player.sendSystemMessage(Component.translatable("middlemanagement.enlist.forwarded").withStyle(ChatFormatting.DARK_GREEN));
            for (int i = 0; i < RECRUITERS; i++) {
                Mob m = ModEntities.GOOPIFIED_ZOMBIE.get().create(level);
                if (m == null) continue;
                double a = i * Math.PI * 2 / RECRUITERS;
                m.moveTo(player.getX() + Math.cos(a) * 3, player.getY(), player.getZ() + Math.sin(a) * 3, 0, 0);
                m.addTag(PlacesLife.HOME_TAG);
                m.setCustomName(Component.translatable("middlemanagement.enlist.recruiter"));
                m.setTarget(player);
                level.addFreshEntity(m);
            }
        }
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }
}

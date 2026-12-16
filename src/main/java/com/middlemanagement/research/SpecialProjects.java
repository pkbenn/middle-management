package com.middlemanagement.research;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.company.Benefits;
import com.middlemanagement.gear.Badge;
import com.middlemanagement.gear.GearItems;
import com.middlemanagement.gear.Module;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * Special Projects: one-time bonuses for remarkable things done out in the world. Boss kills count for every employee
 * within 64 blocks; the rest follow the matching advancement (and are caught up at login and on hire, so feats done
 * before you joined still count). Credits are paid at your pay grade (Level 4's at the least) and wait in your account
 * if your shop isn't open yet.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class SpecialProjects {
    public static final String DONE = "projects";
    public static final int BOSS_RANGE = 64;

    /**
     * @param kill        a creature whose death completes it, or null
     * @param advancement an advancement that completes it, or null
     * @param taskPays    credits paid, in task pays at your level
     * @param items       items handed over
     */
    public record Project(String id, @Nullable EntityType<?> kill, @Nullable String advancement, int taskPays,
                          List<Supplier<? extends Item>> items, boolean lifePolicy) {}

    public static final List<Project> PROJECTS = List.of(
            new Project("dragon", EntityType.ENDER_DRAGON, "minecraft:end/kill_dragon", 4, List.of(module(Module.UPWARD_MOBILITY)), false),
            new Project("wither", EntityType.WITHER, null, 4, List.of(badge(Badge.HAZMAT_BADGE)), false),
            new Project("warden", EntityType.WARDEN, null, 3, List.of(badge(Badge.NOISE_CANCELLING_HEADPHONES), module(Module.RISK_ASSESSMENT)), false),
            new Project("elder_guardian", EntityType.ELDER_GUARDIAN, null, 2, List.of(module(Module.REBREATHER)), false),
            new Project("hero", null, "minecraft:adventure/hero_of_the_village", 2, List.of(badge(Badge.COMMUNITY_LIAISON_PIN)), false),
            new Project("vault", null, "minecraft:adventure/revaulting", 2, List.of(module(Module.CAREER_LADDER)), false),
            new Project("elytra", null, "minecraft:end/elytra", 1, List.of(badge(Badge.FREQUENT_FLYER_CARD)), false),
            new Project("monsters", null, "minecraft:adventure/kill_all_mobs", 3, List.of(module(Module.LIABILITY_SHIELD)), false),
            new Project("netherite", null, "minecraft:nether/netherite_armor", 2, List.of(ModItems.TENURE_GOOP), false),
            new Project("beacon", null, "minecraft:nether/create_full_beacon", 3, List.of(), false),
            new Project("totem", null, "minecraft:adventure/totem_of_undying", 0, List.of(), true),
            new Project("bastion", null, "minecraft:nether/find_bastion", 1, List.of(), false),
            new Project("exile", null, "minecraft:adventure/voluntary_exile", 1, List.of(), false),
            new Project("sculk", null, "minecraft:adventure/kill_mob_near_sculk_catalyst", 1, List.of(), false),
            new Project("levitate", null, "minecraft:end/levitate", 1, List.of(), false),
            // Round 22: radiation poisoning (Mekanism's advancement); listed only when that mod is installed.
            new Project("exposure", null, "mekanism:radiation_poisoning", 3, List.of(badge(Badge.DOSIMETER_BADGE)), false),
            // 0.8.1: the Elder Worm (every fighter is given the advancement when it dies, so the whole team counts).
            new Project("elder_worm", null, "middlemanagement:elder_worm", 5, List.of(), false));

    /** The projects this pack can complete: an advancement from a mod that isn't installed is left off the desk. */
    public static List<Project> available() {
        return PROJECTS.stream().filter(p -> p.advancement() == null
                || net.neoforged.fml.ModList.get().isLoaded(ResourceLocation.parse(p.advancement()).getNamespace())).toList();
    }

    private SpecialProjects() {}

    private static Supplier<Item> badge(Badge b) {
        return () -> GearItems.badge(b);
    }

    private static Supplier<Item> module(Module m) {
        return () -> GearItems.module(m);
    }

    public static boolean done(CareerData d, String id) {
        ListTag list = d.extras.getList(DONE, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) if (list.getString(i).equals(id)) return true;
        return false;
    }

    public static int doneCount(CareerData d) {
        return d.extras.getList(DONE, Tag.TAG_STRING).size();
    }

    /** Credits a project pays at {@code level}. */
    public static long credits(Project p, int level) {
        return p.taskPays() * CareerLevels.taskPay(Math.max(level, CareerLevels.CREDITS_LEVEL));
    }

    /** Files the project for {@code player} and pays out, once. Returns true if it was new. */
    public static boolean complete(ServerPlayer player, Project p) {
        CareerData d = CareerService.get(player);
        if (!d.hired || done(d, p.id())) return false;
        ListTag list = d.extras.getList(DONE, Tag.TAG_STRING);
        list.add(StringTag.valueOf(p.id()));
        d.extras.put(DONE, list);
        long credits = credits(p, d.level);
        d.credits += Math.round(credits * com.middlemanagement.OfficeConfig.creditMultiplier());
        for (Supplier<? extends Item> item : p.items()) ItemMatch.give(player, new ItemStack(item.get()), 1);
        boolean policy = false;
        if (p.lifePolicy()) {
            if (Benefits.policies(d) < Benefits.MAX_POLICIES) {
                Benefits.setPolicies(d, Benefits.policies(d) + 1);
                policy = true;
            } else {
                d.credits += 2 * CareerLevels.taskPay(Math.max(d.level, CareerLevels.CREDITS_LEVEL));
            }
        }
        player.sendSystemMessage(Component.translatable("middlemanagement.project.filed",
                Component.translatable("middlemanagement.project." + p.id())).withStyle(ChatFormatting.LIGHT_PURPLE));
        player.sendSystemMessage(Component.translatable("middlemanagement.project." + p.id() + ".note").withStyle(ChatFormatting.GRAY));
        if (policy) player.sendSystemMessage(Component.translatable("middlemanagement.project.policy").withStyle(ChatFormatting.GRAY));
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.6F, 1.2F);
        CareerService.sync(player);
        return true;
    }

    @Nullable
    public static Project byId(String id) {
        for (Project p : PROJECTS) if (p.id().equals(id)) return p;
        return null;
    }

    // ---------------------------------------------------------------- triggers

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        for (Project p : PROJECTS) {
            if (p.kill() == null || victim.getType() != p.kill()) continue;
            for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, victim.getBoundingBox().inflate(BOSS_RANGE))) {
                complete(player, p);
            }
            if (event.getSource().getEntity() instanceof ServerPlayer killer) complete(killer, p);
        }
    }

    @SubscribeEvent
    static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        String id = event.getAdvancement().id().toString();
        for (Project p : PROJECTS) {
            if (id.equals(p.advancement())) complete(player, p);
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) catchUp(player);
    }

    /** Files every project whose advancement the player already has. */
    public static void catchUp(ServerPlayer player) {
        if (!CareerService.get(player).hired) return;
        for (Project p : PROJECTS) {
            if (p.advancement() == null) continue;
            AdvancementHolder adv = player.server.getAdvancements().get(ResourceLocation.parse(p.advancement()));
            if (adv != null && player.getAdvancements().getOrStartProgress(adv).isDone()) complete(player, p);
        }
    }
}

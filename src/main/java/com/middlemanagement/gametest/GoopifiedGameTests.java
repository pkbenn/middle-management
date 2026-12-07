package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.goop.GoopBlock;
import com.middlemanagement.goopified.Goopified;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModDamageTypes;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Round 19: goopified monsters (the person's design: goop grass yes, goop blocks never; Herobrine raises them). */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class GoopifiedGameTests {
    private GoopifiedGameTests() {}

    private static <T extends Mob> T place(GameTestHelper helper, EntityType<T> type, BlockPos rel) {
        T mob = type.create(helper.getLevel());
        BlockPos at = helper.absolutePos(rel);
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        mob.setNoAi(true);
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    /**
     * Monsters that die on goop grass can rise; on a goop block (a mob farm), on stone, as a baby, with a name, or killed
     * by the goop block itself, never. Each kind has its goopified version; animals and other mobs don't.
     */
    @GameTest(template = "test_pad")
    public static void onlyGoopGrassRaisesThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.setBlock(helper.absolutePos(new BlockPos(1, 1, 1)), ModBlocks.GOOP_GRASS.get().defaultBlockState(), 3);
        level.setBlock(helper.absolutePos(new BlockPos(3, 1, 1)), ModBlocks.GOOP_BLOCK.get().defaultBlockState(), 3);
        DamageSource plain = level.damageSources().generic();
        DamageSource digested = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ModDamageTypes.DIGESTED));

        Zombie onGrass = place(helper, EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        Zombie onFarm = place(helper, EntityType.ZOMBIE, new BlockPos(3, 2, 1));
        Zombie onStone = place(helper, EntityType.ZOMBIE, new BlockPos(1, 2, 3));
        helper.assertTrue(Goopified.couldRise(onGrass, plain), "a zombie that dies on goop grass can rise");
        helper.assertFalse(Goopified.couldRise(onFarm, plain), "never on a goop block: farms stay farms");
        helper.assertFalse(Goopified.couldRise(onStone, plain), "not on plain ground");
        helper.assertFalse(Goopified.couldRise(onGrass, digested), "never when a goop block killed it");
        onGrass.setBaby(true);
        helper.assertFalse(Goopified.couldRise(onGrass, plain), "babies don't");
        onGrass.setBaby(false);
        onGrass.setCustomName(Component.literal("Steve"));
        helper.assertFalse(Goopified.couldRise(onGrass, plain), "named mobs don't");
        var cow = place(helper, EntityType.COW, new BlockPos(1, 2, 1));
        helper.assertFalse(Goopified.couldRise(cow, plain), "animals are the goop animals' business, not this");

        helper.assertTrue(Goopified.goopVersion(EntityType.ZOMBIE) == ModEntities.GOOPIFIED_ZOMBIE.get()
                && Goopified.goopVersion(EntityType.HUSK) == ModEntities.GOOPIFIED_ZOMBIE.get(), "zombies and husks");
        helper.assertTrue(Goopified.goopVersion(EntityType.SKELETON) == ModEntities.GOOPIFIED_SKELETON.get()
                && Goopified.goopVersion(EntityType.STRAY) == ModEntities.GOOPIFIED_SKELETON.get(), "skeletons and strays");
        helper.assertTrue(Goopified.goopVersion(EntityType.SPIDER) == ModEntities.GOOPIFIED_SPIDER.get(), "spiders");
        helper.assertTrue(Goopified.goopVersion(EntityType.CREEPER) == ModEntities.GOOPIFIED_CREEPER.get(), "creepers");
        helper.assertTrue(Goopified.goopVersion(EntityType.ENDERMAN) == ModEntities.GOOPIFIED_ENDERMAN.get(), "endermen");
        helper.assertTrue(Goopified.goopVersion(EntityType.WITCH) == null && Goopified.goopVersion(ModEntities.GOOPIFIED_ZOMBIE.get()) == null,
                "nothing else, and nothing rises twice");

        Mob risen = Goopified.rise(level, ModEntities.GOOPIFIED_SKELETON.get(), Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, 2))), 0);
        helper.assertTrue(risen != null && risen.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.BOW), "a goopified skeleton gets up with a bow");
        helper.assertFalse(Goopified.summoned(risen), "and it isn't one of Herobrine's");
        helper.assertFalse(TakeoverService.isPrey(risen), "goop grass doesn't bite its own");
        helper.assertTrue(TakeoverService.isPrey(onStone), "(it does bite ordinary zombies)");
        helper.assertFalse(GoopBlock.canDigest(risen), "and goop blocks don't digest them");
        for (Mob m : List.of(onGrass, onFarm, onStone, cow, risen)) m.discard();
        helper.succeed();
    }

    /** Neutral until hit: then that one and every goopified mob within 16 blocks go after the hitter. Herobrine's always do. */
    @GameTest(template = "test_pad")
    public static void theyLeaveYouAloneUntilHit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestPlayers.survivor(helper);
        try {
            BlockPos p = helper.absolutePos(new BlockPos(2, 2, 0));
            player.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
            List<Mob> mobs = new java.util.ArrayList<>();
            int x = 0;
            for (EntityType<? extends Mob> kind : Goopified.kinds()) mobs.add(place(helper, kind, new BlockPos(x++, 2, 3)));
            for (Mob m : mobs) helper.assertFalse(Goopified.wantsToFight(m, player), m.getType().getDescriptionId() + " leaves a player alone");
            Mob first = mobs.get(0);
            first.setTarget(player);
            Goopified.dropStaleTarget(first);
            helper.assertTrue(first.getTarget() == null, "and drops a player it has no quarrel with");

            first.hurt(level.damageSources().playerAttack(player), 1.0F);
            for (Mob m : mobs) helper.assertTrue(Goopified.wantsToFight(m, player), m.getType().getDescriptionId() + " joins in once one is hit");

            Mob herobrines = Goopified.summon(level, ModEntities.GOOPIFIED_SPIDER.get(), p.getX() + 0.5, p.getY(), p.getZ() + 3.5, player);
            helper.assertTrue(herobrines != null && Goopified.summoned(herobrines) && herobrines.isPersistenceRequired(), "Herobrine's are tagged and kept");
            helper.assertTrue(herobrines.getTarget() == player, "and go straight for the player");
            ServerPlayer creative = TestPlayers.mock(helper);
            helper.assertFalse(Goopified.wantsToFight(herobrines, creative), "never a creative player");
            level.getServer().getPlayerList().remove(creative);
            mobs.forEach(Mob::discard);
            herobrines.discard();
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /** A goopified creeper's blast spares every block and the villagers, and Herobrine raises creepers and endermen only in phase two. */
    @GameTest(template = "test_pad")
    public static void goopifiedCreepersBreakNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos[] planks = {new BlockPos(1, 2, 2), new BlockPos(3, 2, 2), new BlockPos(2, 2, 1), new BlockPos(2, 3, 3)};
        for (BlockPos b : planks) level.setBlock(helper.absolutePos(b), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        Mob creeper = place(helper, ModEntities.GOOPIFIED_CREEPER.get(), new BlockPos(2, 2, 2));
        Villager villager = place(helper, EntityType.VILLAGER, new BlockPos(2, 2, 3));
        float villagerHp = villager.getHealth();
        level.explode(creeper, creeper.getX(), creeper.getY(), creeper.getZ(), 3.0F, Level.ExplosionInteraction.MOB);
        for (BlockPos b : planks) helper.assertBlockPresent(Blocks.OAK_PLANKS, b);
        helper.assertBlockPresent(Blocks.STONE, new BlockPos(2, 1, 2));
        helper.assertTrue(villager.getHealth() == villagerHp, "the villager next to it is unhurt");
        creeper.discard();
        villager.discard();

        RandomSource random = RandomSource.create(19);
        Set<EntityType<?>> early = new HashSet<>(), late = new HashSet<>();
        for (int i = 0; i < 400; i++) {
            early.add(Goopified.pickForFight(random, false));
            late.add(Goopified.pickForFight(random, true));
        }
        helper.assertTrue(early.equals(Set.of(ModEntities.GOOPIFIED_ZOMBIE.get(), ModEntities.GOOPIFIED_SKELETON.get(), ModEntities.GOOPIFIED_SPIDER.get())),
                "first phase: zombies, skeletons and spiders");
        helper.assertTrue(late.size() == 5, "second phase: all five");
        helper.succeed();
    }
}

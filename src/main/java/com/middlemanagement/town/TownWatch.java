package com.middlemanagement.town;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.npc.GuardService;
import com.middlemanagement.outreach.VillageService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.List;

/**
 * Round 21 (the person): every village a player has found keeps a watch of its own, guards just as strong as the
 * company's in a villager's kit (two, three when the village is Thriving, four when it's Grand). When the company
 * takes the village over, every guard there changes into the company's suit. And every villager and guard has a name.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class TownWatch {
    private TownWatch() {}

    public static final String NAME_KEY = "middlemanagement_name";

    /** How many watch guards a village keeps at this prosperity. */
    public static int wanted(int prosperity) {
        int tier = TownService.tier(prosperity);
        return 2 + (tier >= 2 ? 1 : 0) + (tier >= 3 ? 1 : 0);
    }

    /** Called from the village upkeep while a player is near. */
    static void upkeep(ServerLevel level, TownData.Town town) {
        List<GuardEntity> guards = GuardService.postGuards(level, town.bell, VillageService.GUARD_RADIUS);
        if (town.isPartner(level.getServer())) {
            for (GuardEntity g : guards) if (g.isWatch()) enlist(g);
            return;
        }
        if (!OfficeConfig.villageWatch()) return;
        if (guards.size() < wanted(town.prosperity)) spawn(level, town);
    }

    /** The company took the village over: the watch guard puts on the suit. */
    public static void enlist(GuardEntity g) {
        g.setWatch(false);
        label(g);
    }

    public static GuardEntity spawn(ServerLevel level, TownData.Town town) {
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                town.bell.offset(level.random.nextInt(9) - 4, 0, level.random.nextInt(9) - 4));
        GuardEntity g = GuardService.spawnPostGuard(level, at, town.bell, VillageService.GUARD_RADIUS, null);
        if (g != null) {
            g.setWatch(true);
            label(g);
        }
        return g;
    }

    // ------------------------------------------------------------------ names

    static final String[] NAMES = {
            "Maren", "Tomas", "Ilse", "Bram", "Odette", "Pell", "Rowan", "Greta", "Anselm", "Wren", "Hilde", "Cass",
            "Edda", "Jory", "Liesl", "Matthias", "Nell", "Osric", "Petra", "Quill", "Rosalind", "Sten", "Tilda", "Ulric",
            "Vesna", "Wendel", "Yara", "Zeno", "Agathe", "Birgit", "Corin", "Dagny", "Elmo", "Fenna", "Gideon", "Hesper",
            "Ivo", "Juniper", "Kasimir", "Lotte", "Mads", "Norah", "Oswin", "Pippa", "Rafe", "Saskia", "Tobin",
            "Una", "Viggo", "Willa", "Alaric", "Bettina", "Cedric", "Dorothea", "Emeric", "Frieda", "Gunnar", "Hollis",
            "Ingrid", "Jasper", "Klara", "Leander", "Marit", "Niels", "Ottilie", "Perrin", "Rhoswen", "Sigrid", "Tamsin",
            "Urban", "Vida", "Waltraud", "Aldous", "Brigid", "Caspar", "Delphine", "Egon", "Flora", "Godric", "Helka",
            "Isolde", "Joachim", "Kestrel", "Linnea", "Mortimer", "Nils", "Orla", "Piet", "Runa", "Silas", "Theda",
            "Ugo", "Verena", "Wilmer", "Ada", "Barnaby", "Clemence", "Dietrich", "Elske", "Florin", "Gisela", "Hamish"};

    /** A name from the villager's own id, so it's always the same name. */
    public static String nameFor(Entity e) {
        return NAMES[Math.floorMod(e.getUUID().hashCode(), NAMES.length)];
    }

    /** Guards wear their rank in front of the name: Sentry for the watch, Officer for the company. */
    public static void label(GuardEntity g) {
        String name = g.getPersistentData().getString(NAME_KEY);
        if (name.isEmpty()) {
            name = nameFor(g);
            g.getPersistentData().putString(NAME_KEY, name);
        }
        g.setCustomName(Component.translatable(g.isWatch() ? "middlemanagement.watch.named" : "middlemanagement.guard.named", name));
    }

    public static void name(GuardEntity g) {
        label(g);
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !OfficeConfig.villagerNames()) return;
        Entity e = event.getEntity();
        if (e.hasCustomName()) return;
        if (e instanceof Villager v) {
            if (TownService.isContractor(v)) return;
            v.setCustomName(Component.literal(nameFor(v)));
        } else if (e instanceof GuardEntity g) {
            label(g);
        }
    }
}

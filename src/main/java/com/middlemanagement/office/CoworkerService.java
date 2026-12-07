package com.middlemanagement.office;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerLayout;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Coworkers (round 18): every tower has a staff roster of named people who keep office hours at unclaimed desks on
 * floor 1, eat lunch in the cafeteria, and remember the players they've talked to. A Staff Directory by reception
 * lists them.
 *
 * <p>As the goop spreads they stop coming in: one once it starts landscaping, two or three more once it's spreading,
 * and all but two when the takeover begins. Never while anyone is watching: the next morning there's goop residue by
 * the chair and a mug left on the partition. After the stalemate about half of them come back.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class CoworkerService {
    /** Day ticks (0 is 6 AM): in at 8:30, lunch from noon to one, out at five. */
    public static final int ARRIVE = 2500;
    public static final int LUNCH_START = 6000;
    public static final int LUNCH_END = 7000;
    public static final int LEAVE = 11000;
    /** Coworkers only come in while a player is this close to the tower. */
    static final int NEAR = 96;
    /** Where coworkers badge in and out: just inside the security door, relative to the tower origin. */
    public static final BlockPos ENTRY = new BlockPos(20, 1, 27);
    /** Where the Staff Directory hangs: on the security glass beside reception, facing the lobby. */
    public static final BlockPos BOARD = new BlockPos(15, 2, 30);
    /** Skins in textures/entity/coworker_N.png (and coworker_N_returned.png). */
    public static final int SKINS = 8;
    public static final int TITLES = 12;

    // How many lines of each kind the lang file has (middlemanagement.coworker.KIND.N).
    static final int INTRO = 6, AGAIN = 10, MISSING = 6, RETURNED_TALK = 6, HIT = 4, GRUDGE = 3, GREET = 6,
            RETURNED_GREET = 4, LUNCH = 4, PACKAGE = 3, GIFT = 3;
    /** For how many days after someone stops coming in the others still bring it up. Then they stop mentioning it. */
    static final int MENTION_DAYS = 5;

    static final String[] FIRSTS = {
            "Gerald", "Patricia", "Howard", "Maureen", "Dennis", "Carol", "Leonard", "Judith", "Walter", "Nancy",
            "Clifford", "Rita", "Arthur", "Elaine", "Bernard", "Fran", "Milton", "Doris", "Roger", "Wanda", "Stuart",
            "Irene", "Lloyd", "Peggy"};
    static final String[] LASTS = {
            "Hollis", "Pruitt", "Kessler", "Abernathy", "Dunmore", "Whitcomb", "Lanning", "Fairbanks", "Ostrander",
            "Mayhew", "Pennock", "Caldwell", "Brandt", "Teague", "Voss", "Hatcher", "Quimby", "Ellery", "Rudd",
            "Sorensen"};

    private CoworkerService() {}

    /** A place to stand: the chair, which way to face (toward the desk or table), and the spot behind the chair where they stand. */
    public record Spot(BlockPos chair, float yaw, BlockPos approach) {}

    // ---------------------------------------------------------------- the clock

    public static long dayTime(ServerLevel level) {
        return Math.floorMod(level.getDayTime(), 24000L);
    }

    public static long day(ServerLevel level) {
        return Math.floorDiv(level.getDayTime(), 24000L);
    }

    public static boolean inHours(long t) {
        return t >= ARRIVE && t < LEAVE;
    }

    public static boolean lunch(long t) {
        return t >= LUNCH_START && t < LUNCH_END;
    }

    // ---------------------------------------------------------------- the roster

    /** This tower's roster, hiring it (and handing out desks) the first time anyone asks. */
    public static CoworkerData.Roster rosterFor(ServerLevel level, TowerData.Tower tower) {
        CoworkerData data = CoworkerData.get(level);
        CoworkerData.Roster r = data.at(tower.origin);
        if (r == null) {
            r = data.create(tower.origin);
            hire(r, OfficeConfig.coworkersPerTower());
        }
        if (assignDesks(tower, r)) data.setDirty();
        return r;
    }

    static void hire(CoworkerData.Roster r, int size) {
        RandomSource random = RandomSource.create(r.origin.asLong() * 31L + 18L);
        List<String> firsts = new ArrayList<>(List.of(FIRSTS));
        List<Integer> titles = new ArrayList<>();
        for (int i = 0; i < TITLES; i++) titles.add(i);
        shuffle(firsts, random);
        shuffle(titles, random);
        for (int i = 0; i < size; i++) {
            CoworkerData.Coworker c = new CoworkerData.Coworker(i);
            c.id = new java.util.UUID(random.nextLong(), random.nextLong());
            c.first = firsts.get(i % firsts.size());
            c.last = LASTS[random.nextInt(LASTS.length)];
            c.title = titles.get(i % titles.size());
            c.skin = i % SKINS;
            r.staff.add(c);
        }
    }

    private static <T> void shuffle(List<T> list, RandomSource random) {
        for (int i = list.size() - 1; i > 0; i--) Collections.swap(list, i, random.nextInt(i + 1));
    }

    /**
     * Gives anyone without a desk (or whose desk a player has since taken) a free one: floor 1 first, from the far end
     * so they stay out of the way of new hires, who are given desks from the near end. Returns whether anything moved.
     */
    static boolean assignDesks(TowerData.Tower tower, CoworkerData.Roster r) {
        Set<BlockPos> taken = new HashSet<>(tower.deskOwners.keySet());
        for (CoworkerData.Coworker c : r.staff) {
            if (c.desk != null && !tower.deskOwners.containsKey(c.desk)) taken.add(c.desk);
        }
        boolean changed = false;
        for (CoworkerData.Coworker c : r.staff) {
            if (c.desk != null && !tower.deskOwners.containsKey(c.desk)) continue;
            if (!c.in() && c.desk != null) continue;     // a gone coworker keeps their (empty) desk
            BlockPos free = null;
            for (int floor = 1; floor <= Math.max(1, Math.min(2, tower.builtFloors)) && free == null; floor++) {
                List<BlockPos> desks = TowerLayout.desks(floor);
                for (int i = desks.size() - 1; i >= 0; i--) {
                    BlockPos pos = tower.origin.offset(desks.get(i));
                    if (!taken.contains(pos)) {
                        free = pos;
                        break;
                    }
                }
            }
            if (free == null) continue;
            c.desk = free;
            taken.add(free);
            changed = true;
        }
        return changed;
    }

    /** Where someone works at a desk: standing in the aisle behind its chair, facing the computer. */
    public static Spot deskSpot(BlockPos desk) {
        BlockPos chair = TowerLayout.chairFor(desk);
        return new Spot(chair, 180.0F, chair.south());
    }

    /** A seat in the floor 1 cafeteria for roster slot {@code slot}: two tables, six seats a side each. */
    public static Spot lunchSpot(BlockPos origin, int slot) {
        int[] xs = {4, 5, 6, 10, 11, 12};
        int seat = Math.floorMod(slot, 24);
        int tz = seat < 12 ? 20 : 25;
        boolean northSide = (seat % 12) < 6;
        int x = xs[seat % 6];
        BlockPos chair = origin.offset(x, 1, northSide ? tz - 1 : tz + 1);
        return northSide ? new Spot(chair, 0.0F, chair.north()) : new Spot(chair, 180.0F, chair.south());
    }

    public static BlockPos entry(BlockPos origin) {
        return origin.offset(ENTRY);
    }

    /** Where this coworker should be right now, or null if they should be heading home. */
    @Nullable
    static Spot target(CoworkerEntity e) {
        if (!(e.level() instanceof ServerLevel level) || !OfficeConfig.coworkers()) return null;
        CoworkerData.Roster r = CoworkerData.get(level).at(e.tower());
        CoworkerData.Coworker c = r == null ? null : r.byId(e.getUUID());
        if (c == null || !c.in() || c.desk == null) return null;
        long t = dayTime(level);
        if (!inHours(t)) return null;
        return lunch(t) ? lunchSpot(r.origin, c.slot) : deskSpot(c.desk);
    }

    // ---------------------------------------------------------------- comings and goings

    /**
     * How many of a roster of {@code size} should have stopped coming in at a goop stage: none before it starts, one
     * once it's landscaping, three or four (it depends on the tower) once it's spreading, and all but two when the
     * takeover begins.
     */
    public static int wantedGone(int stage, int size, long seed) {
        int cap = Math.max(0, size - 2);
        return switch (stage) {
            case TakeoverService.LANDSCAPING -> Math.min(cap, 1);
            case TakeoverService.EXPANSION -> Math.min(cap, 3 + (int) (seed & 1L));
            case TakeoverService.TAKEOVER -> cap;
            default -> 0;
        };
    }

    /** At most one disappearance a day at a tower, two once the takeover has begun. */
    static int perDay(int stage) {
        return stage == TakeoverService.TAKEOVER ? 2 : 1;
    }

    /** Moves a tower's roster along with the goop: someone stops coming in, or after the stalemate, comes back. */
    static void progress(ServerLevel level, TowerData.Tower tower, CoworkerData.Roster r) {
        TakeoverData d = TakeoverData.get(level.getServer());
        if (OfficeConfig.takeoverEnabled() && d.stalemate && !r.returnsDone) {
            homecoming(level, r);
            return;
        }
        int stage = TakeoverService.stage(d);
        if (r.everGone() >= wantedGone(stage, r.staff.size(), r.origin.asLong())) return;
        long today = day(level);
        if (r.vanishDay == today && r.vanishedThatDay >= perDay(stage)) return;
        List<CoworkerData.Coworker> candidates = new ArrayList<>();
        for (CoworkerData.Coworker c : r.staff) {
            if (c.status != CoworkerData.ACTIVE || c.desk == null || live(level, c) != null) continue;
            if (level.getNearestPlayer(c.desk.getX() + 0.5, c.desk.getY(), c.desk.getZ() + 0.5, 12, false) != null) continue;
            candidates.add(c);
        }
        // Only someone who isn't in the building right now, and with nobody near their desk: nobody sees them go.
        if (candidates.isEmpty()) return;
        vanish(level, tower, r, candidates.get(level.random.nextInt(candidates.size())), today);
    }

    /** {@code c} stops coming in. Leaves a little goop by their chair and their mug on the partition. */
    public static void vanish(ServerLevel level, @Nullable TowerData.Tower tower, CoworkerData.Roster r, CoworkerData.Coworker c, long today) {
        c.status = CoworkerData.GONE;
        c.goneDay = today;
        if (r.vanishDay != today) {
            r.vanishDay = today;
            r.vanishedThatDay = 0;
        }
        r.vanishedThatDay++;
        CoworkerEntity e = live(level, c);
        if (e != null) e.discard();
        if (c.desk != null && level.isLoaded(c.desk)) {
            BlockPos residue = TowerLayout.chairFor(c.desk).west();
            if (level.getBlockState(residue).isAir() && level.getBlockState(residue.below()).isFaceSturdy(level, residue.below(), Direction.UP)) {
                level.setBlock(residue, ModBlocks.GOOP_RESIDUE.get().defaultBlockState(), Block.UPDATE_ALL);
            }
            BlockPos mug = c.desk.offset(-1, 1, 0);
            if (level.getBlockState(mug).isAir() && level.getBlockState(mug.below()).isFaceSturdy(level, mug.below(), Direction.UP)) {
                level.setBlock(mug, ModBlocks.COMPANY_MUG.get().defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        updateBoard(level, r);
        CoworkerData.get(level).setDirty();
    }

    /** After the stalemate, about half of those who stopped coming in turn up again. Returns how many. */
    public static int homecoming(ServerLevel level, CoworkerData.Roster r) {
        List<CoworkerData.Coworker> gone = new ArrayList<>();
        for (CoworkerData.Coworker c : r.staff) if (c.status == CoworkerData.GONE) gone.add(c);
        shuffle(gone, RandomSource.create(r.origin.asLong() ^ 0x5EEDL));
        int back = (gone.size() + 1) / 2;
        for (int i = 0; i < back; i++) {
            CoworkerData.Coworker c = gone.get(i);
            c.status = CoworkerData.RETURNED;
            if (c.desk != null && level.isLoaded(c.desk)) {
                BlockPos residue = TowerLayout.chairFor(c.desk).west();
                if (level.getBlockState(residue).is(ModBlocks.GOOP_RESIDUE.get())) level.removeBlock(residue, false);
            }
        }
        r.returnsDone = true;
        updateBoard(level, r);
        CoworkerData.get(level).setDirty();
        return back;
    }

    @Nullable
    public static CoworkerEntity live(ServerLevel level, CoworkerData.Coworker c) {
        return level.getEntity(c.id) instanceof CoworkerEntity e && e.isAlive() ? e : null;
    }

    /** Brings {@code c} in to work at {@code at}. Null if they're already here (or couldn't be). */
    @Nullable
    public static CoworkerEntity spawn(ServerLevel level, CoworkerData.Roster r, CoworkerData.Coworker c, BlockPos at) {
        if (live(level, c) != null) return null;
        CoworkerEntity e = ModEntities.COWORKER.get().create(level);
        if (e == null) return null;
        e.setUUID(c.id);
        e.setup(r.origin, c);
        e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180.0F, 0.0F);
        return level.addFreshEntity(e) ? e : null;
    }

    // ---------------------------------------------------------------- the tick

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 7 || !OfficeConfig.coworkers()) return;
        if (server instanceof net.minecraft.gametest.framework.GameTestServer) return;
        for (ServerLevel level : server.getAllLevels()) {
            List<TowerData.Tower> towers = TowerService.towers(level);
            if (towers.isEmpty()) continue;
            long t = dayTime(level);
            for (TowerData.Tower tower : towers) {
                BlockPos centre = tower.center();
                if (!level.isLoaded(centre)) continue;
                if (level.getNearestPlayer(centre.getX() + 0.5, centre.getY(), centre.getZ() + 0.5, NEAR, e -> true) == null) continue;
                CoworkerData.Roster r = rosterFor(level, tower);
                if (!r.boardPlaced) placeBoard(level, r);
                progress(level, tower, r);
                if (inHours(t) && t < LEAVE - 600) {
                    for (CoworkerData.Coworker c : r.staff) {
                        if (c.in() && c.desk != null && live(level, c) == null) spawn(level, r, c, entry(r.origin));
                    }
                }
                greet(level, r);
            }
        }
    }

    // ---------------------------------------------------------------- the Staff Directory

    static void placeBoard(ServerLevel level, CoworkerData.Roster r) {
        BlockPos pos = r.origin.offset(BOARD);
        if (!level.isLoaded(pos)) return;
        BlockState here = level.getBlockState(pos);
        if (here.isAir() && level.getBlockState(pos.north()).isFaceSturdy(level, pos.north(), Direction.SOUTH)) {
            level.setBlock(pos, ModBlocks.STAFF_DIRECTORY.get().defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH)
                    .setValue(StaffDirectoryBlock.STRUCK, Math.min(StaffDirectoryBlock.MAX_STRUCK, r.count(CoworkerData.GONE))), Block.UPDATE_ALL);
        }
        r.boardPlaced = true;
        CoworkerData.get(level).setDirty();
    }

    /** Crosses names off the board in the lobby (or puts them back). */
    static void updateBoard(ServerLevel level, CoworkerData.Roster r) {
        BlockPos pos = r.origin.offset(BOARD);
        if (!level.isLoaded(pos)) return;
        BlockState state = level.getBlockState(pos);
        if (!state.is(ModBlocks.STAFF_DIRECTORY.get())) return;
        int struck = Math.min(StaffDirectoryBlock.MAX_STRUCK, r.count(CoworkerData.GONE));
        if (state.getValue(StaffDirectoryBlock.STRUCK) != struck) {
            level.setBlock(pos, state.setValue(StaffDirectoryBlock.STRUCK, struck), Block.UPDATE_ALL);
        }
    }

    /** The directory as chat lines: everyone on the roster, with whoever has stopped coming in crossed out. */
    public static List<Component> directory(CoworkerData.Roster r) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("middlemanagement.directory.title").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        for (CoworkerData.Coworker c : r.staff) {
            MutableComponent name = Component.literal(c.fullName());
            MutableComponent title = Component.translatable("middlemanagement.coworker.title." + c.title);
            MutableComponent line = Component.translatable("middlemanagement.directory.entry", name, title);
            if (c.status == CoworkerData.GONE) {
                line.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.STRIKETHROUGH);
                if (c.goneDay >= 0) {
                    line = Component.empty().append(line).append(Component.literal(" ")).append(Component.translatable(
                            "middlemanagement.directory.gone_since", c.goneDay + 1).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                    line.setStyle(line.getStyle().withStrikethrough(true));
                }
            } else if (c.status == CoworkerData.RETURNED) {
                line.withStyle(ChatFormatting.WHITE).append(Component.literal(" "))
                        .append(Component.translatable("middlemanagement.directory.returned").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            } else {
                line.withStyle(ChatFormatting.GRAY);
            }
            lines.add(line);
        }
        if (r.count(CoworkerData.GONE) > 0) {
            lines.add(Component.translatable("middlemanagement.directory.footer").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
        return lines;
    }

    /** Someone reads the board at {@code pos}. */
    public static void readBoard(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        TowerData.Tower tower = TowerData.get(level).containing(pos);
        if (tower == null) tower = TowerService.nearestTower(level, pos, 64).orElse(null);
        if (tower == null) {
            player.sendSystemMessage(Component.translatable("middlemanagement.directory.none").withStyle(ChatFormatting.GRAY));
            return;
        }
        for (Component line : directory(rosterFor(level, tower))) player.sendSystemMessage(line);
    }

    // ---------------------------------------------------------------- talking

    static CoworkerData.Memory memory(CoworkerData.Coworker c, Player p) {
        return c.memory.computeIfAbsent(p.getUUID(), k -> new CoworkerData.Memory());
    }

    static void say(ServerPlayer player, CoworkerEntity e, Component line) {
        player.sendSystemMessage(Component.translatable("middlemanagement.employee.says", e.getDisplayName(), line));
    }

    /**
     * {@code player} talks to {@code e}. They introduce themselves the first time; after that they know your name,
     * notice promotions and absences, bring up whoever has stopped coming in, and hold a grudge if you hit them.
     * Returns the lang key of the line said (for the tests).
     */
    public static String talk(ServerPlayer player, CoworkerEntity e) {
        ServerLevel level = player.serverLevel();
        CoworkerData data = CoworkerData.get(level);
        CoworkerData.Roster r = data.at(e.tower());
        CoworkerData.Coworker c = r == null ? null : r.byId(e.getUUID());
        if (c == null) return "";
        CoworkerData.Memory m = memory(c, player);
        CareerData career = CareerService.get(player);
        RandomSource random = level.random;
        long today = day(level);
        String key;
        Object[] args;
        String name = player.getGameProfile().getName();
        if (m.met == 0) {
            key = "intro." + random.nextInt(INTRO);
            args = new Object[] {c.fullName(), Component.translatable("middlemanagement.coworker.title." + c.title), name};
        } else if (c.status == CoworkerData.RETURNED) {
            key = "returned." + random.nextInt(RETURNED_TALK);
            args = new Object[] {name};
        } else if (m.hits > 0 && random.nextInt(3) == 0) {
            key = "grudge." + random.nextInt(GRUDGE);
            args = new Object[] {name};
        } else if (m.lastLevel > 0 && career.level > m.lastLevel) {
            key = "promoted";
            args = new Object[] {name, career.level};
        } else if (!recentlyGone(r, today).isEmpty() && random.nextInt(5) < 2) {
            List<CoworkerData.Coworker> gone = recentlyGone(r, today);
            key = "missing." + random.nextInt(MISSING);
            args = new Object[] {gone.get(random.nextInt(gone.size())).first};
        } else if (m.lastDay >= 0 && today - m.lastDay >= 3) {
            key = "long_time";
            args = new Object[] {name};
        } else if (lunch(dayTime(level))) {
            key = "lunch." + random.nextInt(LUNCH);
            args = new Object[] {name};
        } else {
            key = "again." + random.nextInt(AGAIN);
            args = new Object[] {name};
        }
        m.met++;
        m.lastDay = today;
        m.lastLevel = career.level;
        m.greetedDay = today;
        data.setDirty();
        say(player, e, Component.translatable("middlemanagement.coworker." + key, args));
        return "middlemanagement.coworker." + key;
    }

    /** Who stopped coming in recently enough that people still bring it up (never once the takeover has begun). */
    static List<CoworkerData.Coworker> recentlyGone(CoworkerData.Roster r, long today) {
        List<CoworkerData.Coworker> out = new ArrayList<>();
        for (CoworkerData.Coworker o : r.staff) {
            if (o.status == CoworkerData.GONE && today - o.goneDay <= MENTION_DAYS) out.add(o);
        }
        if (out.size() > 2) out.clear();          // by the takeover they've learned not to
        return out;
    }

    /** Someone brings a coworker some goop. They're touched, and they remember. */
    static void gift(ServerPlayer player, CoworkerEntity e, net.minecraft.world.item.ItemStack stack) {
        ServerLevel level = player.serverLevel();
        CoworkerData data = CoworkerData.get(level);
        CoworkerData.Roster r = data.at(e.tower());
        CoworkerData.Coworker c = r == null ? null : r.byId(e.getUUID());
        if (c == null) return;
        if (!player.getAbilities().instabuild) stack.shrink(1);
        CoworkerData.Memory m = memory(c, player);
        m.gifts++;
        m.met = Math.max(1, m.met);
        data.setDirty();
        say(player, e, Component.translatable("middlemanagement.coworker.gift." + level.random.nextInt(GIFT), player.getGameProfile().getName()));
    }

    /** Someone hit a coworker. It doesn't hurt them, but they remember it. */
    static void hit(ServerPlayer player, CoworkerEntity e) {
        ServerLevel level = player.serverLevel();
        CoworkerData data = CoworkerData.get(level);
        CoworkerData.Roster r = data.at(e.tower());
        CoworkerData.Coworker c = r == null ? null : r.byId(e.getUUID());
        if (c == null) return;
        memory(c, player).hits++;
        data.setDirty();
        if (e.chatReady()) say(player, e, Component.translatable("middlemanagement.coworker.hit." + level.random.nextInt(HIT)));
    }

    /** Coworkers say hello, by name, to people they know who walk past (once a day each). */
    static void greet(ServerLevel level, CoworkerData.Roster r) {
        long today = day(level);
        for (CoworkerData.Coworker c : r.staff) {
            CoworkerEntity e = live(level, c);
            if (e == null) continue;
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, e.getBoundingBox().inflate(4.0))) {
                CoworkerData.Memory m = c.memory.get(p.getUUID());
                if (m == null || m.met == 0 || m.greetedDay == today || p.isSpectator()) continue;
                m.greetedDay = today;
                CoworkerData.get(level).setDirty();
                String key = c.status == CoworkerData.RETURNED ? "returned_greet." + level.random.nextInt(RETURNED_GREET)
                        : "greet." + level.random.nextInt(GREET);
                say(p, e, Component.translatable("middlemanagement.coworker." + key, p.getGameProfile().getName()));
            }
        }
    }

    // ---------------------------------------------------------------- packages

    /** A coworker who's in today, for an interoffice package. */
    @Nullable
    static IncidentService.Recipient packageRecipient(ServerLevel level, TowerData.Tower tower, RandomSource random) {
        if (!OfficeConfig.coworkers()) return null;
        CoworkerData.Roster r = CoworkerData.get(level).at(tower.origin);
        if (r == null) return null;
        List<CoworkerData.Coworker> here = new ArrayList<>();
        for (CoworkerData.Coworker c : r.staff) if (c.in() && live(level, c) != null) here.add(c);
        if (here.isEmpty()) return null;
        CoworkerData.Coworker c = here.get(random.nextInt(here.size()));
        return new IncidentService.Recipient(c.id, c.fullName());
    }

    static void delivered(ServerPlayer from, CoworkerEntity e) {
        ServerLevel level = from.serverLevel();
        CoworkerData data = CoworkerData.get(level);
        CoworkerData.Roster r = data.at(e.tower());
        CoworkerData.Coworker c = r == null ? null : r.byId(e.getUUID());
        if (c == null) return;
        memory(c, from).packages++;
        data.setDirty();
        say(from, e, Component.translatable("middlemanagement.coworker.package." + level.random.nextInt(PACKAGE), from.getGameProfile().getName()));
    }

    // ---------------------------------------------------------------- admin

    /** Admin: the next coworker in at this tower stops coming in, right now. Returns who, or null. */
    @Nullable
    public static String forceVanish(ServerLevel level, TowerData.Tower tower) {
        CoworkerData.Roster r = rosterFor(level, tower);
        for (CoworkerData.Coworker c : r.staff) {
            if (c.status == CoworkerData.ACTIVE) {
                vanish(level, tower, r, c, day(level));
                return c.fullName();
            }
        }
        return null;
    }

    /** Admin: everyone back at work as if nothing happened (residue and mugs are left where they are). */
    public static int restore(ServerLevel level, TowerData.Tower tower) {
        CoworkerData.Roster r = rosterFor(level, tower);
        int n = 0;
        for (CoworkerData.Coworker c : r.staff) {
            if (c.status != CoworkerData.ACTIVE) n++;
            c.status = CoworkerData.ACTIVE;
            c.goneDay = -1;
        }
        r.returnsDone = false;
        r.vanishDay = -1;
        r.vanishedThatDay = 0;
        updateBoard(level, r);
        CoworkerData.get(level).setDirty();
        return n;
    }
}

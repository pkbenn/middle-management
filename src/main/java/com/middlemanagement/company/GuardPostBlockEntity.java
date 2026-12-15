package com.middlemanagement.company;

import com.middlemanagement.goop.GoopFuel;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.npc.GuardService;
import com.middlemanagement.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;
import java.util.UUID;

/**
 * Guard Post: up to 3 contracted company guards stand watch around it and defend whoever placed it. They never leave
 * and cost nothing to keep; the goop in the post's tank is their medicine. Guards don't heal on their own: every 5
 * seconds a hurt guard spends goop from the tank, {@link #HP_PER_GOOP} health per goop. A guard who falls is replaced
 * at a quarter health, at most one every {@link #REPLACE_TICKS}, so a post that's out of goop fields walking wounded.
 */
public class GuardPostBlockEntity extends BlockEntity implements GoopFuel.Tank {
    public static final int MAX_GUARDS = 3;
    public static final int TANK = 64;
    public static final int RADIUS = 24;

    private UUID owner;
    private String ownerName = "";
    private int contracts;
    private int goop;
    public static final int HP_PER_GOOP = 4;
    public static final int REPLACE_TICKS = 1200;
    /** Contracts hired but not yet sent out; these arrive at full health. */
    private int fresh;
    private long lastReplaced = -REPLACE_TICKS;
    public final GoopFuel.Input input = new GoopFuel.Input(this);

    public GuardPostBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GUARD_POST.get(), pos, state);
    }

    public void setOwner(Player player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        setChanged();
    }

    public boolean isOwner(Player player) {
        return owner != null && owner.equals(player.getUUID());
    }

    public String ownerName() {
        return ownerName;
    }

    public int contracts() {
        return contracts;
    }

    public int goop() {
        return goop;
    }

    public boolean addContract() {
        if (contracts >= MAX_GUARDS) return false;
        contracts++;
        fresh++;
        setChanged();
        return true;
    }

    @Override
    public int room() {
        return TANK - goop;
    }

    @Override
    public void add(int amount) {
        goop = Math.min(TANK, goop + amount);
        setChanged();
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel server) || server.getGameTime() % 100 != 0 || owner == null) return;
        List<GuardEntity> guards = GuardService.postGuards(server, worldPosition, RADIUS);
        for (GuardEntity guard : guards) heal(guard);
        long now = server.getGameTime();
        for (int i = guards.size(); i < contracts; i++) {
            boolean hire = fresh > 0;
            if (!hire && now - lastReplaced < REPLACE_TICKS) break;
            BlockPos at = server.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    worldPosition.offset(server.random.nextInt(5) - 2, 0, server.random.nextInt(5) - 2));
            GuardEntity guard = GuardService.spawnPostGuard(server, at, worldPosition, RADIUS, owner);
            if (hire) {
                fresh--;
            } else {
                lastReplaced = now;
                if (guard != null) {
                    guard.setHealth(Math.max(1, guard.getMaxHealth() / 4));
                    heal(guard);
                }
            }
            setChanged();
        }
        for (int i = contracts; i < guards.size(); i++) guards.get(i).discard();
    }

    /** Patches a hurt guard up with goop from the tank, as far as the tank goes. */
    public void heal(GuardEntity guard) {
        float missing = guard.getMaxHealth() - guard.getHealth();
        if (missing <= 0 || goop <= 0 || !guard.isAlive()) return;
        int spend = Math.min(goop, (int) Math.ceil(missing / HP_PER_GOOP));
        goop -= spend;
        guard.heal(spend * HP_PER_GOOP);
        if (level instanceof ServerLevel server) {
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, guard.getX(), guard.getY() + 1.2, guard.getZ(),
                    4, 0.3, 0.5, 0.3, 0);
        }
        setChanged();
    }

    /** Sends every guard of this post home (the post was removed). */
    public void dismiss() {
        if (level instanceof ServerLevel server) GuardService.postGuards(server, worldPosition, RADIUS).forEach(GuardEntity::discard);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) tag.putUUID("owner", owner);
        tag.putString("ownerName", ownerName);
        tag.putInt("contracts", contracts);
        tag.putInt("goop", goop);
        tag.putInt("fresh", fresh);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("ownerName");
        contracts = tag.getInt("contracts");
        goop = tag.getInt("goop");
        // Posts saved before guards stopped leaving have no "fresh": their guards were already sent out once.
        fresh = tag.getInt("fresh");
    }
}
